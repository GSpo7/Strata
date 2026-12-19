package dev.cluvex.strata.core.data

import android.util.Base64
import java.io.File

/**
 * Per-file password memory for archives and keystores, persisted in the app's
 * private directory. Entries are keyed by the file's path so a file inside a
 * restricted directory keeps a stable identity across sessions. Values are
 * base64-obfuscated, never plain text on disk.
 */
object PasswordStore {

    private const val FILE_NAME = "remembered_passwords"

    @Volatile
    private var storeFile: File? = null

    fun init(dir: File) {
        storeFile = File(dir, FILE_NAME)
    }

    fun remember(key: String, value: String) {
        val f = storeFile ?: return
        if (key.isEmpty() || value.isEmpty()) return
        runCatching {
            val prefix = encode(key) + "\t"
            val kept = readLines(f).filterNot { it.startsWith(prefix) }
            f.writeText((kept + (prefix + encode(value))).joinToString("\n"))
        }
    }

    fun get(key: String): String? {
        val f = storeFile ?: return null
        return runCatching {
            val prefix = encode(key) + "\t"
            readLines(f).firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix)?.let { decode(it) }
        }.getOrNull()
    }

    fun forget(key: String) {
        val f = storeFile ?: return
        runCatching {
            val prefix = encode(key) + "\t"
            f.writeText(readLines(f).filterNot { it.startsWith(prefix) }.joinToString("\n"))
        }
    }

    // Clears every remembered secret tied to one file: the archive/keystore
    // password and, for a keystore, its separate key-password entry.
    fun forgetForFile(path: String) {
        forget(path)
        forget(path + "::key")
    }

    private fun readLines(f: File): List<String> = if (f.isFile) f.readLines() else emptyList()

    private fun encode(s: String): String = Base64.encodeToString(s.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun decode(s: String): String = String(Base64.decode(s, Base64.NO_WRAP), Charsets.UTF_8)
}
