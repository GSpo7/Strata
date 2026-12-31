package dev.cluvex.strata.core.media

import android.os.Build
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.MediaInformation
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback

/** Execution wrapper that keeps FFmpegKit class loading behind an ABI check. */
object FfmpegEngine {

    val supported: Boolean
        get() = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" || it == "x86_64" }

    private var current: FFmpegSession? = null

    fun execute(
        arguments: List<String>,
        onStatistics: (Double) -> Unit,
        onComplete: (Boolean, String) -> Unit,
    ): Boolean {
        if (!supported) {
            onComplete(false, "FFmpeg is not available for this CPU architecture")
            return false
        }
        current?.let { runCatching { it.cancel() } }
        val session = runCatching {
            FFmpegKit.executeWithArgumentsAsync(
                arguments.toTypedArray(),
                FFmpegSessionCompleteCallback { session ->
                    if (current === session) current = null
                    val ok = ReturnCode.isSuccess(session.returnCode)
                    val text = session.output?.takeIf { it.isNotBlank() } ?: session.failStackTrace.orEmpty()
                    onComplete(ok, text)
                },
                null,
                StatisticsCallback { stats -> if (stats != null) onStatistics(stats.time) },
            )
        }.onFailure {
            onComplete(false, it.message ?: it.javaClass.simpleName)
        }.getOrNull()
        current = session
        return session != null
    }

    fun cancelCurrent() {
        if (!supported) return
        runCatching { current?.cancel() }
    }

    fun probe(path: String): MediaInformation? {
        if (!supported) return null
        return runCatching {
            val session = FFprobeKit.getMediaInformation(path)
            if (!ReturnCode.isSuccess(session.returnCode)) null else session.mediaInformation
        }.getOrNull()
    }

    fun describe(info: MediaInformation): String = buildString {
        appendLine("format: ${info.format ?: "?"} (${info.longFormat ?: "?"})")
        info.duration?.let { appendLine("duration: $it s") }
        info.bitrate?.let { appendLine("bitrate: $it") }
        info.size?.let { appendLine("size: $it bytes") }
        info.tags?.let { tags -> if (tags.length() > 0) appendLine("tags: $tags") }
        info.streams?.forEachIndexed { index, stream ->
            append("stream #$index: ${stream.type ?: "?"} ${stream.codec ?: "?"}")
            stream.width?.let { append(" ${it}x${stream.height ?: 0}") }
            stream.sampleRate?.let { append(" rate=$it") }
            stream.channelLayout?.let { append(" channels=$it") }
            stream.averageFrameRate?.let { append(" fps=$it") }
            stream.bitrate?.let { append(" bitrate=$it") }
            appendLine()
        }
    }.trim()
}
