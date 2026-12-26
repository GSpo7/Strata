package dev.cluvex.strata.core.fs

import dev.cluvex.strata.core.model.FileItem
import java.io.File

object TopLevel {

    val NAMES = listOf(
        "acct", "apex", "bin", "bugreports", "cache", "config", "d", "data", "data_mirror", "debug_ramdisk", "dev",
        "etc", "init", "init.environ.rc", "linkerconfig", "lost+found", "metadata", "mnt", "odm", "odm_dlkm", "oem",
        "postinstall", "proc", "product", "sdcard", "second_stage_resources", "storage", "sys", "system",
        "system_dlkm", "system_ext", "vendor", "vendor_dlkm",
    )

    fun probe(root: File = File("/")): List<FileItem> = NAMES.mapNotNull { name ->
        val f = File(root, name)
        if (!f.exists() && !FsUtil.isSymlink(f)) return@mapNotNull null
        val item = FileItem.of(f)
        if (item.isDirectory || f.isFile || '.' in name) item else item.copy(isDirectory = true, size = 0)
    }

    fun virtualChildren(path: String, storageRoot: String, volumes: List<String> = emptyList()): List<String>? {
        val p = path.trimEnd('/').ifEmpty { "/" }
        return when (p) {
            "/storage" -> (listOf("emulated", "self") + volumes.mapNotNull { File(it).name.takeIf { name -> name.isNotEmpty() } }).distinct()
            "/storage/emulated" -> {
                val users = linkedSetOf<String>()
                val primary = storageRoot.trimEnd('/').removePrefix("/storage/emulated/").substringBefore('/')
                if (primary.isNotEmpty() && primary.all { it.isDigit() }) users += primary
                for (id in 0..9) {
                    if (File("/storage/emulated/$id").exists() || "$id" in users) users += id.toString()
                }
                users.toList()
            }
            "/storage/self" -> listOf("primary")
            else -> null
        }
    }

    fun probeVirtual(path: String, storageRoot: String, volumes: List<String> = emptyList()): List<FileItem>? {
        val names = virtualChildren(path, storageRoot, volumes) ?: return null
        val dir = File(path)
        return names.map { name ->
            val f = File(dir, name)
            FileItem(
                name = name,
                path = f.absolutePath,
                isDirectory = true,
                size = 0,
                lastModified = f.lastModified(),
                isHidden = false,
                canRead = true,
                canWrite = false,
                isSymlink = FsUtil.isSymlink(f),
            )
        }
    }

}
