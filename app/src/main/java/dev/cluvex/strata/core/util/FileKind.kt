package dev.cluvex.strata.core.util

import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.rounded.Terminal

import androidx.annotation.StringRes
import dev.cluvex.strata.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.graphics.vector.ImageVector
import dev.cluvex.strata.core.model.FileItem

enum class FileKind {
    FOLDER, IMAGE, VIDEO, AUDIO, ARCHIVE, APK, DB, CODE, SHELL, PYTHON, TEXT, JSON, PDF, FONT, DOCUMENT, CHM, ENCRYPTED, BINARY, PLUGIN, SIGNING_KEY;

    val icon: ImageVector

        get() = when (this) {
            FOLDER -> Icons.Rounded.Folder
            IMAGE -> Icons.Rounded.Image
            VIDEO -> Icons.Rounded.Movie
            AUDIO -> Icons.Rounded.Audiotrack
            ARCHIVE -> Icons.Rounded.FolderZip
            APK -> Icons.Rounded.Android
            DB -> Icons.Rounded.Storage
            CODE -> Icons.Rounded.Code
            SHELL -> Icons.Rounded.Terminal
            PYTHON -> Icons.Rounded.Code
            TEXT -> Icons.Rounded.Description
            JSON -> Icons.Rounded.DataObject
            PDF -> Icons.Rounded.PictureAsPdf
            FONT -> Icons.Rounded.FontDownload
            DOCUMENT -> Icons.Rounded.Description
            CHM -> Icons.AutoMirrored.Rounded.MenuBook
            ENCRYPTED -> Icons.Rounded.Lock
            BINARY -> Icons.AutoMirrored.Rounded.InsertDriveFile
            PLUGIN -> Icons.Rounded.Extension
            SIGNING_KEY -> Icons.Rounded.Key
        }

    @get:StringRes
    val label: Int
        get() = when (this) {
            FOLDER -> R.string.common_folder
            IMAGE -> R.string.model_open_as_image
            VIDEO -> R.string.model_open_as_video
            AUDIO -> R.string.model_open_as_audio
            ARCHIVE -> R.string.files_kind_archive
            APK -> R.string.files_kind_apk
            DB -> R.string.files_kind_db
            CODE -> R.string.files_kind_code
            SHELL -> R.string.files_kind_code
            PYTHON -> R.string.files_kind_code
            TEXT -> R.string.model_open_as_text
            JSON -> R.string.files_kind_code
            PDF -> R.string.files_kind_pdf
            FONT -> R.string.files_kind_font
            DOCUMENT -> R.string.files_kind_document
            CHM -> R.string.files_kind_chm
            ENCRYPTED -> R.string.files_kind_encrypted
            BINARY -> R.string.common_file
            PLUGIN -> R.string.plugin_plugin
            SIGNING_KEY -> R.string.model_opener_signing_key
        }
}

val customFileIcons = mutableMapOf<String, ImageVector>(
    "url" to Icons.Rounded.Public,
)

object FileKinds {

    private val image = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif", "ico", "svg")
    private val video = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "flv", "ts", "m4v")
    private val audio = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "mid", "amr")
    private val archive = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "zstd", "lz4",
        "jar", "apks", "xapk", "apkm", "war", "mtz", "dshz", "gshz",
    )
    private val code = setOf(
        "kt", "kts", "java", "c", "cc", "cpp", "h", "hpp", "hxx", "cxx", "cs", "go", "rs", "swift",
        "rb", "js", "mjs", "cjs", "ts", "cts", "tsx", "jsx", "php", "lua", "dart", "bat", "cmd",
        "gradle", "groovy", "smali", "asm", "a", "jasm", "masm", "nasm", "lst", "mac", "mar",
        "sql", "ddl", "dml", "html", "htm", "xhtml", "css", "scss", "vue", "zig", "stgx",
        "glsl", "glsles", "hlsl", "frag", "vert", "geom", "comp", "tesc", "tese", "fx", "fxh",
        "dts", "dtsi", "kml", "plist", "ps1", "psd1", "psm1", "psh", "vb", "vbs",
        "tex", "latex", "sty", "abnf", "bf", "frm", "nix", "zon", "jsp", "es", "hsh", "dsh",
    )
    private val python = setOf("py", "pyi", "pyt", "pyw")
    private val shell = setOf(
        "sh", "bash", "zsh", "csh", "ksh", "fish", "ash", "rc", "gsh", "bashrc",
        "bash_profile", "bash_login", "bash_logout", "bash_aliases",
        "zshrc", "zshenv", "zprofile", "zlogin", "zlogout",
        "profile", "cshrc", "kshrc", "fishrc", "ebuild", "eclass",
        "bash_history", "zsh_history", "sh_history", "ash_history", "fish_history",
        "python_history", "mysql_history", "psql_history", "node_repl_history", "wgetrc",
    )
    private val text = setOf(
        "txt", "md", "xml", "yml", "yaml", "toml", "ini", "cfg", "conf",
        "properties", "prop", "log", "csv", "tsv", "mtl", "mts", "mtsx", "mtd", "diff", "patch",
        "url", "lrc", "rej", "mht", "mhtml",
    )
    private val font = setOf("ttf", "otf", "woff", "woff2", "ttc")
    private val keyFiles = setOf("jks", "keystore", "bks", "p12", "pfx", "pk8")
    private val document = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "rtf", "epub")

    fun getCustomIcon(ext: String): ImageVector? =
        customFileIcons[ext.lowercase()] ?: dev.cluvex.strata.core.text.StgxIcons.vectorOfExtension(ext.lowercase())

    fun of(item: FileItem): FileKind {

        if (item.isDirectory) return FileKind.FOLDER
        val ext = item.extension
        return when {
            item.name.endsWith(".apk.1", ignoreCase = true) -> FileKind.APK
            ext == "apk" -> FileKind.APK
            ext == "strp" -> FileKind.PLUGIN
            ext == "db" || ext == "sqlite" || ext == "sqlite3" || ext == "db3" -> FileKind.DB
            ext == "json" || ext == "json5" || ext == "jsonl" || ext == "hjson" -> FileKind.JSON
            ext == "pdf" -> FileKind.PDF
            ext == "senc" -> FileKind.ENCRYPTED
            ext in keyFiles || item.name.endsWith(".x509.pem", ignoreCase = true) -> FileKind.SIGNING_KEY
            ext in image -> FileKind.IMAGE
            ext in video -> FileKind.VIDEO
            ext in audio -> FileKind.AUDIO
            ext in archive || dev.cluvex.strata.core.plugin.PluginRuntime.isArchive(item.name) ||
                (ext.length == 3 && ext.all(Char::isDigit) &&
                    dev.cluvex.strata.core.archive.ArchiveVolumes.isVolume(item.name)) -> FileKind.ARCHIVE
            ext in python -> FileKind.PYTHON
            ext in shell -> FileKind.SHELL
            ext in code -> FileKind.CODE
            ext in text -> FileKind.TEXT
            ext in font -> FileKind.FONT
            ext == "chm" -> FileKind.CHM
            ext in document -> FileKind.DOCUMENT
            else -> FileKind.BINARY
        }
    }

    fun isImage(item: FileItem) = of(item) == FileKind.IMAGE
    fun isVideo(item: FileItem) = of(item) == FileKind.VIDEO
    fun isThumbnailable(item: FileItem) =
        isImage(item) || isVideo(item) || item.extension == "apk" || item.name.endsWith(".apk.1", ignoreCase = true)
    fun isTextEditable(item: FileItem): Boolean {
        val k = of(item)
        return k == FileKind.TEXT || k == FileKind.CODE || k == FileKind.SHELL || k == FileKind.PYTHON || k == FileKind.JSON
    }
    fun isArchive(item: FileItem) = of(item) == FileKind.ARCHIVE
}
