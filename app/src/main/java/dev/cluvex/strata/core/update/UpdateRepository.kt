package dev.cluvex.strata.core.update

import dev.cluvex.strata.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class NoReleaseException : IOException()

data class UpdateAsset(
    val name: String,
    val url: String,
    val apiUrl: String,
    val size: Long,
)

data class UpdateRelease(
    val tag: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val pageUrl: String,
    val assets: List<UpdateAsset>,
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    val browser_download_url: String = "",
    val url: String = "",
    val size: Long = 0,
)

@Serializable
private data class GitHubRelease(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val published_at: String = "",
    val html_url: String = "",
    val assets: List<GitHubAsset> = emptyList(),
)

object UpdateRepository {

    const val REPO = "disbishxb/Strata"

    const val DEFAULT_MIRROR = "https://cdn.gh-proxy.org/"

    val releasesUrl: String get() = "https://github.com/$REPO/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    fun proxied(url: String, mirror: String?): String {
        val prefix = mirror?.trim().orEmpty()
        if (prefix.isEmpty()) return url
        return prefix.trimEnd('/') + "/" + url
    }

    fun normalizeMirror(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    suspend fun latest(mirror: String? = null): Result<UpdateRelease> = withContext(Dispatchers.IO) {
        runCatching {
            val api = "https://api.github.com/repos/$REPO/releases/latest"
            val candidates = buildList {
                if (!mirror.isNullOrBlank()) add(proxied(api, mirror))
                add(api)
            }.distinct()
            var last: Throwable? = null
            for (url in candidates) {
                try {
                    return@runCatching fetchRelease(url)
                } catch (e: NoReleaseException) {
                    throw e
                } catch (e: Exception) {
                    last = e
                }
            }
            throw last ?: IOException("No update source")
        }
    }

    private fun fetchRelease(url: String): UpdateRelease {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Strata/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) throw NoReleaseException()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val text = response.body?.string().orEmpty()
            val payload = json.decodeFromString<GitHubRelease>(text)
            return UpdateRelease(
                tag = payload.tag_name,
                title = payload.name.ifBlank { payload.tag_name },
                notes = payload.body,
                publishedAt = payload.published_at,
                pageUrl = payload.html_url.ifBlank { releasesUrl },
                assets = payload.assets
                    .filter { it.name.isNotBlank() && (it.url.isNotBlank() || it.browser_download_url.isNotBlank()) }
                    .map { UpdateAsset(it.name, it.browser_download_url, it.url, it.size) },
            )
        }
    }

    suspend fun download(
        asset: UpdateAsset,
        directory: File,
        mirror: String? = null,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val safeName = File(asset.name).name.ifBlank { "strata-update.apk" }
        val target = File(directory, safeName)
        val part = File(directory, "$safeName.part")
        val candidates = ArrayList<Pair<String, String>>()
        if (!mirror.isNullOrBlank()) {
            if (asset.url.isNotBlank()) candidates += proxied(asset.url, mirror) to "*/*"
            if (asset.url.isBlank() && asset.apiUrl.isNotBlank()) candidates += proxied(asset.apiUrl, mirror) to "application/octet-stream"
        }
        if (asset.apiUrl.isNotBlank()) candidates += asset.apiUrl to "application/octet-stream"
        if (asset.url.isNotBlank()) candidates += asset.url to "*/*"
        if (candidates.isEmpty()) throw IOException("No download source")
        var last: Throwable? = null
        for ((url, accept) in candidates.distinctBy { it.first }) {
            try {
                part.delete()
                downloadOnce(url, accept, part, asset, onProgress)
                if (asset.size > 0 && part.length() != asset.size) {
                    part.delete()
                    throw IOException("Size mismatch")
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                val header = target.inputStream().use { it.read() to it.read() }
                if (header.first != 'P'.code || header.second != 'K'.code) {
                    target.delete()
                    throw IOException("Not an APK")
                }
                return@withContext target
            } catch (e: Exception) {
                last = e
                part.delete()
            }
        }
        throw last ?: IOException("Download failed")
    }

    private fun downloadOnce(
        downloadUrl: String,
        accept: String,
        part: File,
        asset: UpdateAsset,
        onProgress: (Float) -> Unit,
    ) {
        val total = asset.size
        if (total >= PARALLEL_THRESHOLD) {
            try {
                downloadParallel(downloadUrl, accept, part, total, onProgress)
                return
            } catch (e: Throwable) {
                part.delete()
            }
        }
        val request = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", "Strata/${BuildConfig.VERSION_NAME}")
            .header("Accept", accept)
            .build()
        downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty body")
            val size = body.contentLength().takeIf { it > 0 } ?: asset.size
            body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var read = 0L
                    var lastPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        if (size > 0) {
                            val percent = (read * 100 / size).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun downloadParallel(
        downloadUrl: String,
        accept: String,
        part: File,
        total: Long,
        onProgress: (Float) -> Unit,
    ) {
        val raf = RandomAccessFile(part, "rw")
        val executor = Executors.newFixedThreadPool(PARALLEL_CONNECTIONS)
        val errors = ConcurrentLinkedQueue<Exception>()
        val done = AtomicLong(0)
        val lastPercent = AtomicInteger(-1)
        try {
            raf.setLength(total)
            val chunk = (total + PARALLEL_CONNECTIONS - 1) / PARALLEL_CONNECTIONS
            var started = 0
            for (index in 0 until PARALLEL_CONNECTIONS) {
                val start = index * chunk
                if (start >= total) break
                val end = minOf(total - 1, start + chunk - 1)
                started++
                executor.submit {
                    try {
                        val request = Request.Builder()
                            .url(downloadUrl)
                            .header("User-Agent", "Strata/${BuildConfig.VERSION_NAME}")
                            .header("Accept", accept)
                            .header("Range", "bytes=$start-$end")
                            .build()
                        downloadClient.newCall(request).execute().use { response ->
                            if (response.code != 206) throw IOException("Range not supported: HTTP ${response.code}")
                            val body = response.body ?: throw IOException("Empty body")
                            val range = response.header("Content-Range")
                            if (!range.isNullOrBlank() && !range.startsWith("bytes $start-")) {
                                throw IOException("Unexpected content range")
                            }
                            val buffer = ByteArray(256 * 1024)
                            var position = start
                            body.byteStream().use { input ->
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    synchronized(raf) {
                                        raf.seek(position)
                                        raf.write(buffer, 0, count)
                                    }
                                    position += count
                                    val read = done.addAndGet(count.toLong())
                                    val percent = (read * 100 / total).toInt()
                                    val previous = lastPercent.get()
                                    if (percent > previous && lastPercent.compareAndSet(previous, percent)) {
                                        onProgress(percent / 100f)
                                    }
                                }
                            }
                            if (position != end + 1) throw IOException("Short range")
                        }
                    } catch (e: Throwable) {
                        errors += if (e is Exception) e else IOException(e.message ?: e.javaClass.simpleName, e)
                    }
                }
            }
            executor.shutdown()
            if (!executor.awaitTermination(15, TimeUnit.MINUTES)) throw IOException("Download timeout")
            errors.poll()?.let { throw it }
            if (started == 0 || done.get() != total) throw IOException("Size mismatch")
        } finally {
            runCatching { executor.shutdownNow() }
            runCatching { raf.close() }
        }
    }

    private const val PARALLEL_CONNECTIONS = 32
    private const val PARALLEL_THRESHOLD = 4L * 1024 * 1024

    fun isNewer(tag: String, current: String): Boolean {
        val latest = parseVersion(tag) ?: return tag.isNotBlank() && tag.trimStart('v', 'V') != current
        val installed = parseVersion(current) ?: return true
        for (index in 0 until maxOf(latest.size, installed.size)) {
            val a = latest.getOrElse(index) { 0 }
            val b = installed.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    fun pickAsset(release: UpdateRelease, abis: List<String>): UpdateAsset? {
        val apks = release.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        for (abi in abis) {
            apks.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
        }
        val abiTokens = listOf("arm64", "armeabi", "x86", "universal")
        return apks.firstOrNull { apk -> abiTokens.none { apk.name.contains(it, ignoreCase = true) } }
            ?: apks.first()
    }

    private fun parseVersion(raw: String): List<Int>? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        if (cleaned.isBlank()) return null
        val parts = cleaned.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: return null
        }
        return parts.ifEmpty { null }
    }
}
