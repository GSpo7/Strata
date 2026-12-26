package dev.cluvex.strata.core.root

import android.util.Base64
import android.util.Log
import dev.cluvex.strata.core.model.FileItem
import java.util.Locale

/**
 * Directory listing over a root shell. Used as a fallback when the libsu
 * remote file service is unavailable, so restricted folders can still be
 * browsed with root access.
 */
object RootShell {

    private const val TAG = "StrataNav"

    suspend fun list(path: String): List<FileItem>? {
        val quoted = quote(path)
        val script = buildString {
            append("cd -- ").append(quoted).append(" 2>/dev/null || exit 2\n")
            append("for f in * .[!.]* ..?*; do\n")
            append("  [ -e \"\$f\" ] || [ -L \"\$f\" ] || continue\n")
            append("  n=\$(printf '%s' \"\$f\" | base64 | tr -d '\\n')\n")
            append("  st=\$(stat -c '%F|%s|%Y' -- \"\$f\" 2>/dev/null) || continue\n")
            append("  printf '%s\\t%s\\n' \"\$n\" \"\$st\"\n")
            append("done\n")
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
            val tab = line.indexOf('\t')
            if (tab <= 0) continue
            val name = runCatching {
                String(Base64.decode(line.substring(0, tab), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull() ?: continue
            val parts = line.substring(tab + 1).split('|')
            if (parts.size < 3) continue
            val type = parts[0]
            val directory = type.equals("directory", ignoreCase = true)
            val symlink = type.contains("link", ignoreCase = true)
            val size = parts[1].toLongOrNull() ?: 0L
            val mtime = parts[2].toLongOrNull() ?: 0L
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
            )
        }
        Log.i(TAG, "RootShell listed path=$path items=${items.size}")
        return items
    }

    private fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
}
