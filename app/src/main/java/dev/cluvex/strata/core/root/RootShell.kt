package dev.cluvex.strata.core.root

import android.util.Log
import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.model.FileItem

/**
 * Directory listing over a root shell. Used as a fallback when the libsu
 * remote file service is unavailable, so restricted folders can still be
 * browsed with root access.
 */
object RootShell {

    private const val TAG = "StrataNav"

    suspend fun list(path: String, access: FileAccess? = null): List<FileItem>? {
        val quoted = quote(path)
        val script = buildString {
            append("cd -- ").append(quoted).append(" 2>/dev/null || exit 2\n")
            // One stat invocation covers the whole directory. Running a shell
            // loop with base64/stat per entry took tens of seconds on folders
            // such as /data/data with hundreds of children.
            append("stat -c '%n|%F|%s|%Y' -- * .[!.]* ..?* 2>/dev/null\n")
            append("exit 0\n")
        }
        val output = runCatching {
            val result = RootManager.exec(script)
            Log.i(TAG, "RootShell libsu path=$path code=${result.code} lines=${result.out.size}")
            if (!result.isSuccess) null else result.out.joinToString("\n")
        }.onFailure { Log.w(TAG, "RootShell libsu failed path=$path", it) }.getOrNull()
            ?: runCatching {
                val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
                val bytes = process.inputStream.use { it.readBytes() }
                val code = process.waitFor()
                Log.i(TAG, "RootShell su path=$path code=$code bytes=${bytes.size}")
                if (code != 0) null else String(bytes, Charsets.UTF_8)
            }.onFailure { Log.w(TAG, "RootShell su launch failed path=$path", it) }.getOrNull()
            ?: return null
        val items = ArrayList<FileItem>()
        for (line in output.lineSequence()) {
            if (line.isEmpty()) continue
            // The format is name|type|size|mtime; a file name may itself contain
            // '|', so the three trailing fields are parsed from the right.
            val mtimeSep = line.lastIndexOf('|')
            if (mtimeSep <= 0) continue
            val typeSep = line.lastIndexOf('|', mtimeSep - 1)
            if (typeSep <= 0) continue
            val sizeSep = line.lastIndexOf('|', typeSep - 1)
            if (sizeSep <= 0) continue
            val name = line.substring(0, sizeSep)
            if (name.isEmpty() || name == "." || name == "..") continue
            val type = line.substring(sizeSep + 1, typeSep)
            val directory = type.equals("directory", ignoreCase = true)
            val symlink = type.contains("link", ignoreCase = true)
            val size = line.substring(typeSep + 1, mtimeSep).toLongOrNull() ?: 0L
            val mtime = line.substring(mtimeSep + 1).toLongOrNull() ?: 0L
            items += FileItem(
                name = name,
                path = if (path == "/") "/$name" else "${path.trimEnd('/')}/$name",
                isDirectory = directory,
                size = if (directory) 0L else size,
                lastModified = mtime * 1000L,
                isHidden = name.startsWith('.'),
                canRead = true,
                canWrite = true,
                isSymlink = symlink,
                access = access ?: LocalFileAccess,
            )
        }
        Log.i(TAG, "RootShell listed path=$path items=${items.size}")
        return items
    }

    private fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
}
