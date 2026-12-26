package dev.cluvex.strata.core.api

import android.content.Context
import android.os.Bundle
import android.os.Environment
import android.util.Base64
import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.fs.FileOperations
import dev.cluvex.strata.core.fs.FsUtil
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.root.RootFileAccess
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.root.RootPaths
import dev.cluvex.strata.core.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

object ApiFileOps {

    const val VERSION = 1
    const val MAX_READ = 512 * 1024
    const val MAX_WRITE = 512 * 1024

    val METHODS = listOf(
        "ping", "list", "stat", "exists", "read", "write", "mkdir", "delete", "rename", "copy", "move",
    )

    suspend fun handle(context: Context, method: String, arg: String?, extras: Bundle?): Bundle =
        withContext(Dispatchers.IO) {
            val rootPath = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
            runCatching {
                when (method) {
                    "ping" -> ping()
                    "list" -> list(pathOf(arg, extras), rootPath, write = false)
                    "stat" -> stat(pathOf(arg, extras), rootPath)
                    "exists" -> exists(pathOf(arg, extras), rootPath)
                    "read" -> read(pathOf(arg, extras), rootPath, extras)
                    "write" -> write(pathOf(arg, extras), rootPath, extras)
                    "mkdir" -> mkdir(pathOf(arg, extras), rootPath)
                    "delete" -> delete(pathOf(arg, extras), rootPath)
                    "rename" -> rename(pathOf(arg, extras), extras?.getString("to"), rootPath)
                    "copy" -> copy(pathOf(arg, extras), extras?.getString("to"), rootPath)
                    "move" -> move(pathOf(arg, extras), extras?.getString("to"), rootPath)
                    else -> throw IllegalArgumentException("Unknown method: $method")
                }
            }.fold(
                onSuccess = { it },
                onFailure = { error ->
                    Bundle().apply {
                        putBoolean("ok", false)
                        putString("error", error.message ?: error.javaClass.simpleName)
                    }
                },
            )
        }

    private fun pathOf(arg: String?, extras: Bundle?): String {
        val raw = extras?.getString("path")?.takeIf { it.isNotBlank() } ?: arg?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("path is required")
        return normalize(raw)
    }

    fun normalize(raw: String): String {
        require(raw.startsWith("/") && '\u0000' !in raw) { "absolute path required" }
        val parts = raw.split('/').filter { it.isNotEmpty() && it != "." }
        val stack = ArrayDeque<String>()
        for (part in parts) {
            if (part == "..") {
                if (stack.isNotEmpty()) stack.removeLast()
            } else {
                stack.addLast(part)
            }
        }
        return "/" + stack.joinToString("/")
    }

    private suspend fun accessFor(path: String, rootPath: String, write: Boolean): FileAccess {
        val file = File(path)
        val restricted = RootPaths.needsRoot(file, rootPath, write) || !file.canRead() || (write && !file.canWrite())
        if (restricted) {
            RootManager.access()?.let { return it }
            if (ShizukuManager.isReady) ShizukuManager.access()?.let { return it }
        }
        return LocalFileAccess
    }

    private fun ok(result: String = ""): Bundle = Bundle().apply {
        putBoolean("ok", true)
        putString("result", result)
    }

    private fun ping(): Bundle {
        val json = JSONObject()
            .put("name", "Strata")
            .put("api", VERSION)
            .put("methods", JSONArray(METHODS))
            .put("root", RootManager.isGranted)
            .put("shizuku", ShizukuManager.isReady)
        return ok(json.toString())
    }

    private fun itemJson(item: FileItem): JSONObject = JSONObject()
        .put("name", item.name)
        .put("path", item.path)
        .put("directory", item.isDirectory)
        .put("size", item.size)
        .put("modified", item.lastModified)
        .put("readable", item.canRead)
        .put("writable", item.canWrite)
        .put("symlink", item.isSymlink)

    private suspend fun list(path: String, rootPath: String, write: Boolean): Bundle {
        val access = accessFor(path, rootPath, write)
        val file = access.file(path)
        val items: List<FileItem> = if (access is RootFileAccess) {
            access.list(path) ?: throw IOException("Cannot list $path")
        } else {
            file.listFiles()?.map { FileItem.of(it, access) } ?: throw IOException("Cannot list $path")
        }
        val array = JSONArray()
        items.forEach { array.put(itemJson(it)) }
        return ok(array.toString())
    }

    private suspend fun stat(path: String, rootPath: String): Bundle {
        val access = accessFor(path, rootPath, write = false)
        val file = access.file(path)
        if (!FsUtil.exists(file, access)) {
            return ok(JSONObject().put("exists", false).put("path", path).toString())
        }
        val item = FileItem.of(file, access)
        return ok(itemJson(item).put("exists", true).toString())
    }

    private suspend fun exists(path: String, rootPath: String): Bundle {
        val access = accessFor(path, rootPath, write = false)
        val exists = FsUtil.exists(access.file(path), access)
        return ok(JSONObject().put("exists", exists).put("path", path).toString())
    }

    private suspend fun read(path: String, rootPath: String, extras: Bundle?): Bundle {
        val access = accessFor(path, rootPath, write = false)
        val file = access.file(path)
        if (!FsUtil.exists(file, access)) throw IOException("No such file: $path")
        val offset = runCatching { extras?.getLong("offset", 0L) ?: 0L }.getOrDefault(0L)
        val limit = runCatching { extras?.getLong("limit", MAX_READ.toLong()) ?: MAX_READ.toLong() }.getOrDefault(MAX_READ.toLong()).toInt()
        val size = FsUtil.sizeOf(file, access)
        val count = limit.coerceIn(1, MAX_READ)
        val bytes = access.openInput(file).use { input ->
            var skipped = 0L
            while (skipped < offset) {
                val step = input.skip(offset - skipped)
                if (step <= 0) break
                skipped += step
            }
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var remaining = count
            while (remaining > 0) {
                val n = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (n < 0) break
                out.write(buffer, 0, n)
                remaining -= n
            }
            out.toByteArray()
        }
        return Bundle().apply {
            putBoolean("ok", true)
            putString("result", Base64.encodeToString(bytes, Base64.NO_WRAP))
            putLong("size", size)
            putLong("offset", offset)
            putBoolean("truncated", offset + bytes.size < size)
        }
    }

    private suspend fun write(path: String, rootPath: String, extras: Bundle?): Bundle {
        val data = extras?.getString("data") ?: throw IllegalArgumentException("data is required")
        val encoding = extras?.getString("encoding") ?: "text"
        val bytes = if (encoding.equals("base64", ignoreCase = true)) {
            Base64.decode(data, Base64.DEFAULT)
        } else {
            data.toByteArray(Charsets.UTF_8)
        }
        if (bytes.size > MAX_WRITE) throw IllegalArgumentException("data exceeds $MAX_WRITE bytes")
        val access = accessFor(path, rootPath, write = true)
        val file = access.file(path)
        file.parentFile?.let { parent ->
            if (!FsUtil.exists(parent, access)) parent.mkdirs()
        }
        access.openOutput(file).use { it.write(bytes) }
        return ok(JSONObject().put("path", path).put("size", bytes.size).toString())
    }

    private suspend fun mkdir(path: String, rootPath: String): Bundle {
        val access = accessFor(path, rootPath, write = true)
        val file = access.file(path)
        if (FsUtil.exists(file, access)) throw IOException("Already exists: $path")
        val parent = file.parentFile ?: throw IOException("No parent for $path")
        if (!parent.exists()) parent.mkdirs()
        val result = FileOperations.mkdir(parent.path, file.name, access)
        result.getOrThrow()
        return ok(JSONObject().put("path", path).toString())
    }

    private suspend fun delete(path: String, rootPath: String): Bundle {
        val access = accessFor(path, rootPath, write = true)
        val file = access.file(path)
        if (!FsUtil.exists(file, access)) throw IOException("No such file: $path")
        if (!FsUtil.deleteRecursively(file, access)) throw IOException("Cannot delete $path")
        return ok(JSONObject().put("path", path).toString())
    }

    private suspend fun rename(from: String, toRaw: String?, rootPath: String): Bundle {
        val to = normalize(toRaw ?: throw IllegalArgumentException("to is required"))
        val fromAccess = accessFor(from, rootPath, write = true)
        val src = fromAccess.file(from)
        if (!FsUtil.exists(src, fromAccess)) throw IOException("No such file: $from")
        val toAccess = accessFor(to, rootPath, write = true)
        val dst = toAccess.file(to)
        if (!FsUtil.move(src, dst, fromAccess, toAccess)) throw IOException("Cannot rename $from to $to")
        return ok(JSONObject().put("path", to).toString())
    }

    private suspend fun copy(from: String, toRaw: String?, rootPath: String): Bundle {
        val to = normalize(toRaw ?: throw IllegalArgumentException("to is required"))
        val fromAccess = accessFor(from, rootPath, write = false)
        val src = fromAccess.file(from)
        if (!FsUtil.exists(src, fromAccess)) throw IOException("No such file: $from")
        val toAccess = accessFor(to, rootPath, write = true)
        val dst = toAccess.file(to)
        if (!FsUtil.copyTree(src, dst, fromAccess, overwrite = true, to = toAccess, keepTime = true)) {
            throw IOException("Cannot copy $from to $to")
        }
        return ok(JSONObject().put("path", to).toString())
    }

    private suspend fun move(from: String, toRaw: String?, rootPath: String): Bundle {
        val to = normalize(toRaw ?: throw IllegalArgumentException("to is required"))
        val fromAccess = accessFor(from, rootPath, write = true)
        val src = fromAccess.file(from)
        if (!FsUtil.exists(src, fromAccess)) throw IOException("No such file: $from")
        val toAccess = accessFor(to, rootPath, write = true)
        val dst = toAccess.file(to)
        if (!FsUtil.move(src, dst, fromAccess, toAccess)) throw IOException("Cannot move $from to $to")
        return ok(JSONObject().put("path", to).toString())
    }
}
