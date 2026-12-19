package dev.cluvex.strata.core.checksum

import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.model.FileItem
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.CRC32

/**
 * Streaming checksums computed through [FileAccess] so files under restricted
 * directories (Android/data, Android/obb) hash correctly for root and Shizuku
 * users as well as for plain local files.
 *
 * Large files are read through the seekable channel into one direct buffer and
 * every digest consumes that buffer, so the bytes are copied once instead of
 * once per algorithm.
 */
object Checksums {

    private const val BUFFER = 1 shl 20

    enum class Algo(val label: String) {
        CRC32("CRC32"),
        MD5("MD5"),
        SHA1("SHA-1"),
        SHA256("SHA-256"),
    }

    data class Result(val crc32: String, val md5: String, val sha1: String, val sha256: String) {
        fun rows(): List<Pair<String, String>> = listOf(
            Algo.CRC32.label to crc32,
            Algo.MD5.label to md5,
            Algo.SHA1.label to sha1,
            Algo.SHA256.label to sha256,
        )
    }

    fun compute(item: FileItem): Result? = compute(item.path, item.access)

    fun compute(path: String, access: FileAccess): Result? = runCatching {
        val crc = CRC32()
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buffer = ByteBuffer.allocateDirect(BUFFER)
        access.openReadChannel(access.file(path)).use { channel ->
            while (true) {
                buffer.clear()
                val read = channel.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                buffer.flip()
                crc.update(buffer)
                buffer.rewind()
                md5.update(buffer)
                buffer.rewind()
                sha1.update(buffer)
                buffer.rewind()
                sha256.update(buffer)
            }
        }
        Result(
            crc32 = crc.value.toUInt().toString(16).padStart(8, '0'),
            md5 = md5.digest().toLowerHex(),
            sha1 = sha1.digest().toLowerHex(),
            sha256 = sha256.digest().toLowerHex(),
        )
    }.getOrNull()

    private fun ByteArray.toLowerHex(): String {
        val digits = "0123456789abcdef"
        val sb = StringBuilder(size * 2)
        for (b in this) {
            val v = b.toInt() and 0xFF
            sb.append(digits[v ushr 4]).append(digits[v and 0xF])
        }
        return sb.toString()
    }
}
