package dev.cluvex.strata.core.text

import android.util.Base64
import java.io.IOException

object Base64Tool {
    const val SUFFIX = ".base64"

    fun isBase64File(name: String): Boolean = name.endsWith(SUFFIX, ignoreCase = true)

    fun originalName(name: String): String? {
        if (!isBase64File(name)) return null
        return name.dropLast(SUFFIX.length).takeIf { it.isNotEmpty() }
    }

    fun encodedName(name: String): String = name + SUFFIX

    fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun decode(text: String): ByteArray {
        val clean = text.filterNot { it.isWhitespace() }
        if (clean.isEmpty()) throw IOException("Empty Base64")
        return try {
            Base64.decode(clean, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            throw IOException(e.message ?: "Invalid Base64", e)
        }
    }
}
