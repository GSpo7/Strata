package dev.cluvex.strata.core.update

import dev.cluvex.strata.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

class UpdateDownloader(
    private val asset: UpdateAsset,
    private val directory: File,
    private val mirror: String?,
) {
    @Volatile
    private var cancelled = false

    @Volatile
    private var call: Call? = null

    fun cancel() {
        cancelled = true
        call?.cancel()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .build()

    private class RangeReset : IOException()

    suspend fun download(resume: Boolean, onProgress: (Float) -> Unit): File = withContext(kotlinx.coroutines.Dispatchers.IO) {
        directory.mkdirs()
        val safeName = File(asset.name).name.ifBlank { "strata-update.apk" }
        val target = File(directory, safeName)
        val part = File(directory, "$safeName.part")
        if (!resume) {
            target.delete()
            part.delete()
        } else {
            target.delete()
        }
        val candidates = ArrayList<Pair<String, String>>()
        if (!mirror.isNullOrBlank()) {
            if (asset.url.isNotBlank()) candidates += UpdateRepository.proxied(asset.url, mirror) to "*/*"
            if (asset.url.isBlank() && asset.apiUrl.isNotBlank()) candidates += UpdateRepository.proxied(asset.apiUrl, mirror) to "application/octet-stream"
        }
        if (asset.apiUrl.isNotBlank()) candidates += asset.apiUrl to "application/octet-stream"
        if (asset.url.isNotBlank()) candidates += asset.url to "*/*"
        if (candidates.isEmpty()) throw IOException("No download source")
        var last: Throwable? = null
        for ((url, accept) in candidates.distinctBy { it.first }) {
            if (cancelled) throw CancellationException("paused")
            try {
                attempt(url, accept, part, target, resume, onProgress)
                if (target.exists()) return@withContext target
            } catch (e: CancellationException) {
                throw e
            } catch (e: RangeReset) {
                if (cancelled) throw CancellationException("paused")
                part.delete()
                try {
                    attempt(url, accept, part, target, resume = false, onProgress = onProgress)
                    if (target.exists()) return@withContext target
                } catch (retry: CancellationException) {
                    throw retry
                } catch (retry: Exception) {
                    last = retry
                }
            } catch (e: Exception) {
                if (cancelled) throw CancellationException("paused")
                last = e
            }
        }
        throw last ?: IOException("Download failed")
    }

    private suspend fun attempt(
        url: String,
        accept: String,
        part: File,
        target: File,
        resume: Boolean,
        onProgress: (Float) -> Unit,
    ) {
        if (asset.size > 0 && part.length() > asset.size) part.delete()
        var start = if (resume) part.length().coerceAtLeast(0) else 0L
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "Strata/${BuildConfig.VERSION_NAME}")
            .header("Accept", accept)
            .header("Accept-Encoding", "identity")
        if (start > 0) requestBuilder.header("Range", "bytes=$start-")
        val request = requestBuilder.build()
        val newCall = client.newCall(request)
        call = newCall
        newCall.execute().use { response ->
            if (response.code == 416 && start > 0) throw RangeReset()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            var expectedTotal = asset.size
            if (response.code == 206) {
                if (start == 0L) throw RangeReset()
                val range = response.header("Content-Range")
                if (!range.isNullOrBlank()) {
                    if (!range.startsWith("bytes $start-")) throw RangeReset()
                    val total = range.substringAfterLast('/').toLongOrNull()
                    if (total != null && total > 0) expectedTotal = total
                }
            } else if (response.code == 200) {
                if (start > 0) {
                    start = 0L
                }
            } else {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty body")
            val size = body.contentLength().takeIf { it > 0 }?.let { if (start > 0) start + it else it } ?: expectedTotal
            if (size > 0) expectedTotal = size
            RandomAccessFile(part, "rw").use { raf ->
                if (start == 0L) raf.setLength(0) else raf.setLength(start)
                raf.seek(start)
                val buffer = ByteArray(256 * 1024)
                var read = 0L
                var lastPercent = -1
                body.byteStream().use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (cancelled) throw CancellationException("paused")
                        val count = input.read(buffer)
                        if (count < 0) break
                        raf.write(buffer, 0, count)
                        read += count
                        if (expectedTotal > 0) {
                            val total = start + read
                            val percent = (total * 100 / expectedTotal).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
        }
        call = null
        if (cancelled) throw CancellationException("paused")
        if (asset.size > 0 && part.length() != asset.size) throw IOException("Size mismatch")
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
        onProgress(1f)
    }
}
