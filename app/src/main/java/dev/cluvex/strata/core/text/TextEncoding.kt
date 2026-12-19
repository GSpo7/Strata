package dev.cluvex.strata.core.text

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import org.mozilla.universalchardet.UniversalDetector

enum class LineEnding(val chars: String, val label: String) {
    LF("\n", "LF"),
    CRLF("\r\n", "CRLF"),
    CR("\r", "CR"),
}

data class DecodedText(
    val text: String,
    val charset: Charset,
    val bom: Boolean,
    val lineEnding: LineEnding,
)

data class EncodingChoice(val label: String, val charset: Charset)

object TextEncoding {

    private val UTF_16LE: Charset = Charsets.UTF_16LE
    private val UTF_16BE: Charset = Charsets.UTF_16BE

    private val LEGACY_SCRIPT_EXTENSIONS = setOf("bat", "cmd", "reg", "inf", "vbs", "vbe", "wsf", "wsh")

    private val NAMES = listOf(
        "UTF-8", "UTF-16", "UTF-16LE", "UTF-16BE", "UTF-32", "UTF-32LE", "UTF-32BE", "ASCII",
        "GB2312", "GBK", "GB18030", "EUC-CN", "Big5", "Big5-HKSCS", "x-windows-950",
        "Shift_JIS", "SJIS", "EUC-JP", "ISO-2022-JP", "windows-31j",
        "EUC-KR", "x-windows-949", "ISO-2022-KR", "ISO-2022-CN",
        "KOI8-R", "KOI8-U", "IBM850", "IBM866", "Cp437",
        "windows-1250", "windows-1251", "windows-1252", "windows-1253", "windows-1254",
        "windows-1255", "windows-1256", "windows-1257", "windows-1258",
        "ISO-8859-1", "ISO-8859-2", "ISO-8859-3", "ISO-8859-4", "ISO-8859-5", "ISO-8859-6",
        "ISO-8859-7", "ISO-8859-8", "ISO-8859-9", "ISO-8859-10", "ISO-8859-11",
        "ISO-8859-13", "ISO-8859-14", "ISO-8859-15", "ISO-8859-16",
    )

    val choices: List<EncodingChoice> = NAMES.mapNotNull { name ->
        runCatching { Charset.forName(name) }.getOrNull()?.let { EncodingChoice(name, it) }
    }.distinctBy { it.label.lowercase() }

    fun prefersAscii(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT) in LEGACY_SCRIPT_EXTENSIONS

    fun labelOf(cs: Charset): String =
        choices.firstOrNull { it.charset == cs && it.label == cs.name() }?.label
            ?: choices.firstOrNull { it.charset == cs }?.label
            ?: cs.displayName()

    fun decode(bytes: ByteArray, charset: Charset? = null, preferAscii: Boolean = false): DecodedText {
        val (detected, bomLength) = if (charset != null) charset to bomLength(bytes, charset) else detect(bytes, preferAscii)
        val body = ByteBuffer.wrap(bytes, bomLength, bytes.size - bomLength)
        val text = detected.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
            .decode(body)
            .toString()
        return DecodedText(text, detected, bomLength > 0 && !preferAscii, lineEnding(text))
    }

    fun detect(bytes: ByteArray, preferAscii: Boolean = false): Pair<Charset, Int> {
        bomOf(bytes)?.let { return it }
        if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) {
            if (preferAscii && isAscii(bytes, 3)) return Charsets.US_ASCII to 3
            return Charsets.UTF_8 to 3
        }
        if (startsWith(bytes, 0xFF, 0xFE)) return UTF_16LE to 2
        if (startsWith(bytes, 0xFE, 0xFF)) return UTF_16BE to 2
        if (preferAscii && isAscii(bytes, 0)) return Charsets.US_ASCII to 0
        if (isValidUtf8(bytes)) return Charsets.UTF_8 to 0
        looksLikeWindows1252(bytes)?.let { return it to 0 }
        probeCharset(bytes)?.let { return it to 0 }
        return Charsets.ISO_8859_1 to 0
    }

    fun detectSample(bytes: ByteArray, complete: Boolean, preferAscii: Boolean = false): Pair<Charset, Int> {
        bomOf(bytes)?.let { return it }
        if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) {
            if (preferAscii && isAscii(bytes, 3)) return Charsets.US_ASCII to 3
            return Charsets.UTF_8 to 3
        }
        if (startsWith(bytes, 0xFF, 0xFE)) return UTF_16LE to 2
        if (startsWith(bytes, 0xFE, 0xFF)) return UTF_16BE to 2
        if (preferAscii && isAscii(bytes, 0)) return Charsets.US_ASCII to 0
        val utf8 = if (complete) isValidUtf8(bytes) else isValidUtf8Prefix(bytes)
        if (utf8) return Charsets.UTF_8 to 0
        looksLikeWindows1252(bytes)?.let { return it to 0 }
        if (complete) probeCharset(bytes)?.let { return it to 0 }
        return Charsets.ISO_8859_1 to 0
    }

    fun isValidUtf8Prefix(bytes: ByteArray): Boolean {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val out = java.nio.CharBuffer.allocate(8192)
        val input = ByteBuffer.wrap(bytes)
        while (true) {
            val r = decoder.decode(input, out, false)
            if (r.isError) return false
            if (r.isOverflow) { out.clear(); continue }
            return true
        }
    }

    fun isValidUtf8(bytes: ByteArray): Boolean = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
        true
    } catch (e: CharacterCodingException) {
        false
    }

    private fun bomOf(bytes: ByteArray): Pair<Charset, Int>? = when {
        startsWith(bytes, 0xFF, 0xFE, 0x00, 0x00) -> Charset.forName("UTF-32LE") to 4
        startsWith(bytes, 0x00, 0x00, 0xFE, 0xFF) -> Charset.forName("UTF-32BE") to 4
        else -> null
    }

    fun encode(text: String, charset: Charset, bom: Boolean): ByteArray {
        val body = text.toByteArray(charset)
        if (!bom) return body
        val mark = when (charset) {
            Charsets.UTF_8 -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
            UTF_16LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
            UTF_16BE -> byteArrayOf(0xFE.toByte(), 0xFF.toByte())
            Charset.forName("UTF-32LE") -> byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00, 0x00)
            Charset.forName("UTF-32BE") -> byteArrayOf(0x00, 0x00, 0xFE.toByte(), 0xFF.toByte())
            else -> return body
        }
        return mark + body
    }

    fun canEncode(text: String, charset: Charset): Boolean = charset.newEncoder().canEncode(text)

    fun lineEnding(text: String): LineEnding {
        var crlf = 0
        var lf = 0
        var cr = 0
        var i = 0
        while (i < text.length) {
            when (text[i]) {
                '\r' -> if (i + 1 < text.length && text[i + 1] == '\n') { crlf++; i++ } else cr++
                '\n' -> lf++
            }
            i++
        }
        return when {
            crlf >= lf && crlf >= cr && crlf > 0 -> LineEnding.CRLF
            cr > lf -> LineEnding.CR
            else -> LineEnding.LF
        }
    }

    fun convertLineEndings(text: String, ending: LineEnding): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when (c) {
                '\r' -> {
                    out.append(ending.chars)
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                }
                '\n' -> out.append(ending.chars)
                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    fun looksBinary(bytes: ByteArray): Boolean {
        if (startsWith(bytes, 0xFF, 0xFE) || startsWith(bytes, 0xFE, 0xFF)) return false
        val n = minOf(bytes.size, 8192)
        for (i in 0 until n) if (bytes[i] == 0.toByte()) return true
        return false
    }

    fun bomLength(bytes: ByteArray, charset: Charset): Int = when (charset) {
        Charsets.UTF_8 -> if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) 3 else 0
        UTF_16LE -> if (startsWith(bytes, 0xFF, 0xFE)) 2 else 0
        UTF_16BE -> if (startsWith(bytes, 0xFE, 0xFF)) 2 else 0
        else -> 0
    }

    private fun looksLikeWindows1252(bytes: ByteArray): Charset? {
        val n = minOf(bytes.size, 8192)
        var hits = 0
        var gbPairs = 0
        var i = 0
        while (i < n) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 0x80..0x9F) hits++
            if (b in 0x81..0xFE && i + 1 < n) {
                val b2 = bytes[i + 1].toInt() and 0xFF
                if (b2 in 0x40..0xFE && b2 != 0x7F) { gbPairs++; i++ }
            }
            i++
        }
        if (hits == 0) return null
        if (gbPairs > hits * 2) return null
        return runCatching { Charset.forName("windows-1252") }.getOrNull()
    }

    private fun probeCharset(bytes: ByteArray): Charset? {
        if (bytes.isEmpty()) return null
        if (bytes.size < 256) {
            canDecodeStrictly(bytes, Charset.forName("GB2312"))?.let { return it }
            return null
        }
        return runCatching {
            val d = UniversalDetector(null)
            d.handleData(bytes, 0, bytes.size)
            d.dataEnd()
            val name = d.detectedCharset ?: return null
            Charset.forName(name)
        }.getOrNull()
    }

    private fun canDecodeStrictly(bytes: ByteArray, charset: Charset): Charset? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
        charset
    } catch (_: CharacterCodingException) {
        null
    }

    private fun startsWith(bytes: ByteArray, vararg prefix: Int): Boolean =
        bytes.size >= prefix.size && prefix.indices.all { bytes[it] == prefix[it].toByte() }

    private fun isAscii(bytes: ByteArray, from: Int): Boolean {
        for (i in from until bytes.size) if (bytes[i].toInt() < 0) return false
        return true
    }
}
