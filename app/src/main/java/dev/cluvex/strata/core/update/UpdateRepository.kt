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

    suspend fun history(mirror: String? = null): Result<List<UpdateRelease>> = withContext(Dispatchers.IO) {
        runCatching {
            val api = "https://api.github.com/repos/$REPO/releases?per_page=100"
            val candidates = buildList {
                if (!mirror.isNullOrBlank()) add(proxied(api, mirror))
                add(api)
            }.distinct()
            var last: Throwable? = null
            for (url in candidates) {
                try {
                    return@runCatching fetchReleases(url)
                } catch (e: Exception) {
                    last = e
                }
            }
            throw last ?: IOException("No update source")
        }
    }

    private fun fetchReleases(url: String): List<UpdateRelease> {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Strata/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val text = response.body?.string().orEmpty()
            return json.decodeFromString<List<GitHubRelease>>(text).map(::toRelease)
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
            return toRelease(payload)
        }
    }

    private fun toRelease(payload: GitHubRelease): UpdateRelease = UpdateRelease(
        tag = payload.tag_name,
        title = payload.name.ifBlank { payload.tag_name },
        notes = payload.body,
        publishedAt = payload.published_at,
        pageUrl = payload.html_url.ifBlank { releasesUrl },
        assets = payload.assets
            .filter { it.name.isNotBlank() && (it.url.isNotBlank() || it.browser_download_url.isNotBlank()) }
            .map { UpdateAsset(it.name, it.browser_download_url, it.url, it.size) },
    )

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
