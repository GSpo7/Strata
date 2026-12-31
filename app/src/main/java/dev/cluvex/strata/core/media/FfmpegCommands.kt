package dev.cluvex.strata.core.media

import java.io.File

enum class FfmpegFormat(val ext: String, val hasVideo: Boolean, val hasAudio: Boolean) {
    KEEP("", true, true),
    MP4("mp4", true, true),
    MKV("mkv", true, true),
    MOV("mov", true, true),
    M4V("m4v", true, true),
    WEBM("webm", true, true),
    AVI("avi", true, true),
    FLV("flv", true, true),
    TS("ts", true, true),
    MP3("mp3", false, true),
    M4A("m4a", false, true),
    AAC("aac", false, true),
    WAV("wav", false, true),
    FLAC("flac", false, true),
    OGG("ogg", false, true),
    OPUS("opus", false, true),
    WMA("wma", false, true),
    AIFF("aiff", false, true),
    MKA("mka", false, true),
    GIF("gif", true, false),
    PNG("png", true, false),
    JPG("jpg", true, false),
    WEBP("webp", true, false),
    BMP("bmp", true, false),
    TIFF("tiff", true, false),
    SRT("srt", false, false),
    VTT("vtt", false, false),
    ;

    val isImage: Boolean
        get() = this == PNG || this == JPG || this == WEBP || this == BMP || this == TIFF

    val isSubtitle: Boolean
        get() = this == SRT || this == VTT
}

data class FfmpegRequest(
    val format: FfmpegFormat = FfmpegFormat.KEEP,
    val streamCopy: Boolean = false,
    val resolution: Int = 0,
    val quality: Int = 23,
    val speed: Float = 1f,
    val rotate: Int = 0,
    val hflip: Boolean = false,
    val vflip: Boolean = false,
    val crop: String = "",
    val fps: String = "",
    val extractAudio: Boolean = false,
    val mute: Boolean = false,
    val audioBitrate: String = "128k",
    val audioChannels: String = "",
    val volume: String = "",
    val start: String = "",
    val end: String = "",
    val duration: String = "",
    val frameTimestamp: String = "",
    val frameFps: String = "",
    val gifFps: Int = 10,
    val gifWidth: Int = 320,
    val merge: Boolean = false,
    val customArgs: String = "",
    val outputName: String = "",
    val audioOnlyInput: Boolean = false,
    val imageInput: Boolean = false,
)

object FfmpegCommands {

    private val audioExtensions = setOf(
        "mp3", "flac", "wav", "ogg", "oga", "opus", "m4a", "aac", "wma", "amr",
        "mid", "midi", "aiff", "aif", "alac", "ape", "mka",
    )

    private val imageExtensions = setOf(
        "png", "jpg", "jpeg", "webp", "bmp", "gif", "tif", "tiff", "heic", "avif",
    )

    fun isAudioName(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in audioExtensions

    fun isImageName(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in imageExtensions

    fun outputExtension(request: FfmpegRequest, input: File): String {
        if (request.extractAudio && request.format == FfmpegFormat.KEEP) return "mp3"
        if (request.format == FfmpegFormat.KEEP) {
            return input.extension.ifEmpty { "mp4" }
        }
        return request.format.ext
    }

    fun imageSequence(request: FfmpegRequest): Boolean =
        request.format.isImage && !request.imageInput && request.frameTimestamp.isBlank() && !request.merge

    fun arguments(
        request: FfmpegRequest,
        inputs: List<File>,
        output: String,
        concatList: File?,
    ): List<String> {
        val input = inputs.first()
        val custom = request.customArgs.trim()
        if (custom.isNotEmpty()) {
            val tokens = tokenize(custom)
            val out = ArrayList<String>()
            if (tokens.none { it == "-y" }) out += "-y"
            val hasInput = tokens.any { it.contains("{input}") }
            if (!hasInput) out += listOf("-i", input.path)
            var hasOutput = false
            for (token in tokens) {
                when {
                    token.contains("{input}") -> out += token.replace("{input}", input.path)
                    token.contains("{output}") -> {
                        hasOutput = true
                        out += token.replace("{output}", output)
                    }
                    else -> out += token
                }
            }
            if (!hasOutput) out += output
            return out
        }

        val args = ArrayList<String>()
        args += "-y"
        if (request.merge && inputs.size > 1 && concatList != null) {
            args += listOf("-f", "concat", "-safe", "0", "-i", concatList.path)
            args += listOf("-c", "copy", output)
            return args
        }

        val format = request.format
        val frames = format.isImage
        val seek = if (frames && !request.imageInput && request.frameTimestamp.isNotBlank()) request.frameTimestamp.trim() else request.start.trim()
        if (seek.isNotEmpty()) args += listOf("-ss", seek)
        args += listOf("-i", input.path)
        if (request.end.isNotBlank()) args += listOf("-to", request.end.trim())
        if (request.duration.isNotBlank()) args += listOf("-t", request.duration.trim())

        val speed = request.speed.coerceIn(0.5f, 2f)
        val transformFilters = ArrayList<String>()
        request.crop.trim().takeIf { it.matches(Regex("^\\d+:\\d+:\\d+:\\d+$")) }?.let { transformFilters += "crop=$it" }
        when (request.rotate) {
            90 -> transformFilters += "transpose=1"
            180 -> transformFilters += "transpose=1,transpose=1"
            270 -> transformFilters += "transpose=2"
        }
        if (request.hflip) transformFilters += "hflip"
        if (request.vflip) transformFilters += "vflip"
        val videoFilters = ArrayList<String>()
        if (request.resolution > 0) videoFilters += "scale=-2:${request.resolution}"
        videoFilters += transformFilters
        request.fps.trim().takeIf { it.matches(Regex("^\\d+(\\.\\d+)?$")) && it.toDouble() > 0 }?.let { videoFilters += "fps=$it" }
        if (speed != 1f && !request.imageInput) videoFilters += "setpts=PTS/${"%.4f".format(speed)}"

        val audioFilters = ArrayList<String>()
        if (speed != 1f && !request.imageInput) audioFilters += "atempo=${"%.4f".format(speed)}"
        request.volume.trim().toFloatOrNull()?.let { if (it >= 0f) audioFilters += "volume=$it" }
        val channels = request.audioChannels.takeIf { it == "1" || it == "2" }

        if (frames) {
            val chain = ArrayList<String>()
            if (!request.imageInput && request.frameTimestamp.isBlank() && request.frameFps.isNotBlank()) {
                chain += "fps=${request.frameFps.trim()}"
            }
            chain += transformFilters
            chain += videoFilters.filterNot { it in transformFilters || it.startsWith("setpts=") }
            if (chain.isNotEmpty()) args += listOf("-vf", chain.joinToString(","))
            if (request.frameTimestamp.isNotBlank() || request.imageInput) args += listOf("-frames:v", "1")
            if (format == FfmpegFormat.JPG) args += listOf("-q:v", "2")
            args += output
            return args
        }

        if (format.isSubtitle) {
            args += listOf("-vn", "-an", "-map", "0:s:0?", "-c:s", if (format == FfmpegFormat.VTT) "webvtt" else "srt", output)
            return args
        }

        if (request.imageInput && format == FfmpegFormat.KEEP) {
            if (videoFilters.isNotEmpty()) args += listOf("-vf", videoFilters.joinToString(","))
            args += listOf("-frames:v", "1", output)
            return args
        }

        val audioOnly = request.extractAudio || request.audioOnlyInput || !format.hasVideo
        if (audioOnly) {
            args += "-vn"
            val codec = audioCodecFor(format, input)
            val copy = request.streamCopy || (format == FfmpegFormat.KEEP && audioFilters.isEmpty() && channels == null && !request.mute)
            if (copy) {
                args += listOf("-c:a", "copy")
            } else {
                if (codec != null) args += listOf("-c:a", codec)
                if (codec != null && !isLossless(codec)) {
                    val bitrate = request.audioBitrate.takeIf { it.isNotBlank() }
                    if (bitrate != null) args += listOf("-b:a", bitrate)
                }
            }
            if (audioFilters.isNotEmpty()) args += listOf("-af", audioFilters.joinToString(","))
            if (channels != null) args += listOf("-ac", channels)
            args += output
            return args
        }

        if (format == FfmpegFormat.GIF) {
            val chain = ArrayList<String>()
            chain += "fps=${request.gifFps.coerceIn(1, 60)}"
            chain += "scale=${request.gifWidth.coerceIn(64, 1920)}:-1:flags=lanczos"
            chain += transformFilters
            args += listOf("-vf", chain.joinToString(","))
            args += listOf("-loop", "0")
            args += output
            return args
        }

        if (request.mute) args += "-an"
        if (videoFilters.isNotEmpty()) args += listOf("-vf", videoFilters.joinToString(","))
        if (audioFilters.isNotEmpty() && !request.mute) args += listOf("-af", audioFilters.joinToString(","))

        val copyVideo = videoFilters.isEmpty() && (request.streamCopy || format == FfmpegFormat.KEEP)
        val copyAudio = (request.streamCopy || format == FfmpegFormat.KEEP) && audioFilters.isEmpty() && channels == null && !request.mute
        if (format == FfmpegFormat.KEEP && copyVideo && copyAudio) {
            args += listOf("-c", "copy", output)
            return args
        }
        if (copyVideo) {
            args += listOf("-c:v", "copy")
        } else {
            args += videoCodecArgs(format, request.quality)
        }
        if (!request.mute) {
            if (copyAudio) {
                args += listOf("-c:a", "copy")
            } else {
                val codec = audioCodecFor(format, input)
                if (codec != null) args += listOf("-c:a", codec)
                if (codec != null && !isLossless(codec)) {
                    val bitrate = request.audioBitrate.takeIf { it.isNotBlank() }
                    if (bitrate != null) args += listOf("-b:a", bitrate)
                }
                if (channels != null) args += listOf("-ac", channels)
            }
        }
        args += output
        return args
    }

    private fun videoCodecArgs(format: FfmpegFormat, quality: Int): List<String> = when (format) {
        FfmpegFormat.WEBM -> listOf("-c:v", "libvpx-vp9", "-b:v", "0", "-crf", quality.toString())
        FfmpegFormat.AVI -> listOf("-c:v", "mpeg4", "-q:v", "4")
        else -> listOf("-c:v", "libx264", "-preset", "medium", "-crf", quality.toString())
    }

    private fun audioCodecFor(format: FfmpegFormat, input: File): String? = when (format) {
        FfmpegFormat.KEEP -> codecForExtension(input.extension)
        FfmpegFormat.MP3 -> "libmp3lame"
        FfmpegFormat.M4A, FfmpegFormat.AAC -> "aac"
        FfmpegFormat.WAV -> "pcm_s16le"
        FfmpegFormat.FLAC -> "flac"
        FfmpegFormat.OGG -> if (input.extension.equals("opus", true)) "libopus" else "libvorbis"
        FfmpegFormat.OPUS -> "libopus"
        FfmpegFormat.WMA -> "wmav2"
        FfmpegFormat.AIFF -> "pcm_s16be"
        FfmpegFormat.MKA -> "aac"
        FfmpegFormat.WEBM -> "libopus"
        FfmpegFormat.AVI -> "libmp3lame"
        FfmpegFormat.MP4, FfmpegFormat.MKV, FfmpegFormat.MOV, FfmpegFormat.M4V,
        FfmpegFormat.TS, FfmpegFormat.FLV -> "aac"
        else -> null
    }

    private fun codecForExtension(extension: String): String? = when (extension.lowercase()) {
        "mp3" -> "libmp3lame"
        "m4a", "aac", "mp4", "m4v", "mov", "ts", "flv", "mkv", "3gp" -> "aac"
        "wav" -> "pcm_s16le"
        "flac" -> "flac"
        "ogg", "oga" -> "libvorbis"
        "opus" -> "libopus"
        "wma" -> "wmav2"
        "aiff", "aif" -> "pcm_s16be"
        "alac" -> "alac"
        "webm" -> "libopus"
        "avi" -> "libmp3lame"
        else -> null
    }

    private fun isLossless(codec: String): Boolean =
        codec.startsWith("pcm_") || codec == "flac" || codec == "alac"

    fun tokenize(text: String): List<String> {
        val out = ArrayList<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaped = false
        var started = false
        for (ch in text) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                    started = true
                }
                ch == '\\' && quote != '\'' -> escaped = true
                quote != null && ch == quote -> quote = null
                quote == null && (ch == '\'' || ch == '"') -> {
                    quote = ch
                    started = true
                }
                quote == null && ch.isWhitespace() -> {
                    if (started) {
                        out += current.toString()
                        current.clear()
                        started = false
                    }
                }
                else -> {
                    current.append(ch)
                    started = true
                }
            }
        }
        if (started) out += current.toString()
        return out
    }
}
