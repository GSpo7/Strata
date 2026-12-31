package dev.cluvex.strata.feature.archive

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.archive.ArchiveEntry
import dev.cluvex.strata.core.fs.Conflict
import dev.cluvex.strata.core.model.ConflictChoice
import dev.cluvex.strata.core.archive.ArchiveManager
import dev.cluvex.strata.core.archive.ArchiveReader
import dev.cluvex.strata.core.archive.ArchiveSelection
import dev.cluvex.strata.core.archive.ArchiveVolumes
import dev.cluvex.strata.core.archive.DshzArchive
import dev.cluvex.strata.core.archive.ArchiveTree
import dev.cluvex.strata.core.archive.PasswordRequiredException
import dev.cluvex.strata.core.archive.WrongPasswordException
import dev.cluvex.strata.core.archive.ZipEditor
import dev.cluvex.strata.core.build.BuildRun
import dev.cluvex.strata.core.data.PasswordStore
import dev.cluvex.strata.core.fs.FsUtil
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.i18n.trPlural
import dev.cluvex.strata.core.res.ArscDocument
import dev.cluvex.strata.core.res.AxmlCodec
import dev.cluvex.strata.core.res.AxmlEncodeException
import dev.cluvex.strata.core.res.BinaryResources
import dev.cluvex.strata.core.fs.OpProgress
import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.sound.UiSound
import dev.cluvex.strata.core.sound.UiSounds
import dev.cluvex.strata.core.task.TaskBoard
import dev.cluvex.strata.core.task.TaskState
import dev.cluvex.strata.core.task.taskState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

enum class EntryCodec { NONE, AXML }

data class OpenedEntry(
    val entry: String,
    val file: File,
    val stamp: Long,
    val length: Long,
    val codec: EntryCodec = EntryCodec.NONE,
) {
    val modified: Boolean get() = file.exists() && (file.lastModified() != stamp || file.length() != length)
}

data class EncodeError(val entry: String, val file: File, val message: String)
data class ExtractConflictPrompt(
    val paths: Set<String>,
    val destDir: String,
    val password: CharArray?,
    val conflicts: List<String>,
)

data class ArchiveUiState(
    val path: String = "",
    val originalPath: String? = null,
    val dir: String = "",
    val entries: List<ArchiveEntry> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val passwordNeeded: Boolean = false,
    val wrongPassword: Boolean = false,
    val selected: Set<String> = emptySet(),
    val modified: List<OpenedEntry> = emptyList(),
    val apkChanged: Boolean = false,
    val encodeError: EncodeError? = null,
    val task: TaskState? = null,
    val extractConflictPrompt: ExtractConflictPrompt? = null,
    val build: dev.cluvex.strata.core.build.BuildRun? = null,
    val message: String? = null,
    val totalEntries: Int = 0,
) {
    val name: String
        get() = ArchiveVolumes.baseName(File(originalPath ?: path).name) ?: File(originalPath ?: path).name
    val canRepair: Boolean
        get() = error != null && DshzArchive.isDshz(name)
    val canUpdate: Boolean get() = ArchiveReader.canUpdate(name)
    val isApk: Boolean get() = name.lowercase().endsWith(".apk")
    val atRoot: Boolean get() = dir.isEmpty()
}

class ArchiveViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(ArchiveUiState())
    val state: StateFlow<ArchiveUiState> = _state.asStateFlow()

    private var tree = ArchiveTree(emptyList())
    private var password: CharArray? = null
    private var stamp = 0L
    private val opened = LinkedHashMap<String, OpenedEntry>()

    private val cacheRoot: File get() = File(getApplication<Application>().cacheDir, "archive/" + digest(_state.value.path))

    fun repair() {
        val path = _state.value.path
        if (path.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { DshzArchive.repair(File(path)) }
                .onSuccess { reload(keepDir = false) }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "repair failed") }
                }
        }
    }

    fun open(path: String, originalPath: String? = null) {
        val file = File(path)
        if (_state.value.path == path && !_state.value.loading && _state.value.error == null) {
            if (file.lastModified() != stamp) reload(keepDir = true)
            checkModified()
            return
        }
        password?.fill('\u0000')
        password = PasswordStore.get(path)?.toCharArray()
        _state.value = ArchiveUiState(path = path, originalPath = originalPath)
        opened.clear()
        reload(keepDir = false)
    }

    private fun reload(keepDir: Boolean) {
        val path = _state.value.path
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val file = File(path)
            val result = runCatching { 
                withContext(Dispatchers.IO) { 
                    ArchiveReader.list(file, password, context = getApplication()) 
                } 
            }
            result.onSuccess { list ->
                tree = ArchiveTree(list)
                stamp = file.lastModified()
                val dir = _state.value.dir.takeIf { keepDir && tree.isDirectory(it) } ?: ""
                _state.update {
                    it.copy(
                        loading = false,
                        dir = dir,
                        entries = sorted(tree.list(dir)),
                        passwordNeeded = false,
                        wrongPassword = false,
                        selected = it.selected.filterTo(HashSet()) { s -> tree[s] != null },
                        totalEntries = tree.size,
                    )
                }
            }.onFailure { e ->
                when (e) {
                    is PasswordRequiredException -> {
                        val stored = if (password == null) PasswordStore.get(path)?.toCharArray() else null
                        if (stored != null) {
                            password = stored
                            reload(keepDir)
                        } else {
                            _state.update { it.copy(loading = false, passwordNeeded = true) }
                        }
                    }
                    is WrongPasswordException -> {
                        PasswordStore.forget(path)
                        password?.fill('\u0000')
                        password = null
                        _state.update { it.copy(loading = false, passwordNeeded = true, wrongPassword = true) }
                    }
                    else -> _state.update { it.copy(loading = false, error = e.message ?: e.javaClass.simpleName) }
                }
            }
        }
    }

    fun submitPassword(value: CharArray, remember: Boolean) {
        password?.fill('\u0000')
        password = value
        if (remember) PasswordStore.remember(_state.value.path, String(value))
        else PasswordStore.forget(_state.value.path)
        if (tree.size == 0 || _state.value.passwordNeeded) reload(keepDir = true)
    }

    fun forgetPassword() {
        PasswordStore.forget(_state.value.path)
        password?.fill('\u0000')
        password = null
    }

    fun enter(dir: String) {
        if (!tree.isDirectory(dir)) return
        val clean = ArchiveTree.normalize(dir)
        _state.update { it.copy(dir = clean, entries = sorted(tree.list(clean)), selected = emptySet()) }
    }

    fun up(): Boolean {
        val s = _state.value
        if (s.atRoot) return false
        enter(s.dir.substringBeforeLast('/', ""))
        return true
    }

    fun toggle(path: String) = _state.update {
        it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path)
    }

    fun selectAll() = _state.update { s -> s.copy(selected = s.entries.mapTo(HashSet()) { it.path }) }
    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    suspend fun materialize(entry: ArchiveEntry): File {
        opened[entry.path]?.file?.takeIf { it.isFile }?.let { return it }
        val path = _state.value.path
        val target = File(cacheRoot, entry.path)
        val file = File(path)

        val access = if (file.canRead()) LocalFileAccess else (RootManager.access() ?: LocalFileAccess)

        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            ArchiveManager.extract(path, cacheRoot.path, from = access, to = LocalFileAccess, password = password, selection = ArchiveSelection(setOf(entry.path)))
                .collect { }
        }
        if (!target.isFile) throw java.io.IOException(tr(R.string.archive_couldnt_extract, entry.name))
        val decoded = withContext(Dispatchers.IO) { decodeIfBinary(entry, target) }
        if (decoded != null) {
            val (file, codec) = decoded
            if (codec != null) opened[entry.path] = OpenedEntry(entry.path, file, file.lastModified(), file.length(), codec)
            return file
        }
        opened[entry.path] = OpenedEntry(entry.path, target, target.lastModified(), target.length())
        return target
    }

    private fun decodeIfBinary(entry: ArchiveEntry, target: File): Pair<File, EntryCodec?>? {
        val s = _state.value
        return runCatching {
            when {
                BinaryResources.isBinaryXml(target) -> {
                    val xml = if (s.isApk) BinaryResources.decodeXmlInApk(File(s.path), entry.path) else BinaryResources.decodeXml(target)
                    val copy = File(cacheRoot, entry.path + ".decoded.xml").apply { parentFile?.mkdirs(); writeText(xml) }
                    copy to (if (s.canUpdate) EntryCodec.AXML else null)
                }
                entry.name == ArscDocument.RESOURCES_ARSC -> {
                    val dump = BinaryResources.dumpResourcesFromArsc(target)
                    File(cacheRoot, entry.path + ".resources.txt").apply { parentFile?.mkdirs(); writeText(dump) } to null
                }
                else -> null
            }
        }.getOrNull()
    }

    fun checkModified() {
        val changed = opened.values.filter { it.modified }
        _state.update { it.copy(modified = changed) }
    }

    fun applyUpdates() {
        val s = _state.value
        val changes = s.modified
        if (changes.isEmpty()) return
        if (!s.canUpdate) {
            discardUpdates(deleteCopies = false)
            return
        }
        val archive = File(s.path)
        val encodes = changes.filter { it.codec == EntryCodec.AXML }.map { ArscDocument.encodeStep(it.entry) }
        val write = tr(R.string.build_step_write_into, archive.name)
        val count = BuildRun.number(changes.size)
        viewModelScope.launch {
            val result = dev.cluvex.strata.feature.build.runBuild(
                tr(if (s.isApk) R.string.archive_updating_apk else R.string.archive_updating),
                trPlural(R.plurals.archive_files_into, changes.size, count, archive.name),
                encodes + write,
                publish = { run -> _state.update { it.copy(build = run) } },
                summary = { _: Unit -> trPlural(R.plurals.archive_updated_files, changes.size, count) },
            ) { log ->
                withContext(Dispatchers.IO) {
                    val staged = File(cacheRoot, ".encoded").apply { FsUtil.deleteRecursively(this); mkdirs() }
                    try {
                        val contents = LinkedHashMap<String, File>()
                        for (change in changes) {
                            if (change.codec == EntryCodec.AXML) log.step(ArscDocument.encodeStep(change.entry))
                            val file = stage(change, archive, s.isApk, staged)
                            if (change.codec == EntryCodec.AXML) log.info(tr(R.string.archive_binary_xml, BuildRun.size(file.length())))
                            contents[change.entry] = file
                        }
                        log.step(write)
                        for ((entry, file) in contents) log.info("$entry · ${BuildRun.size(file.length())}")
                        ZipEditor.putAll(archive, contents)
                        log.info("${archive.name} · ${BuildRun.size(archive.length())}")
                    } finally {
                        FsUtil.deleteRecursively(staged)
                    }
                }
            }
            result.onSuccess {
                changes.forEach { opened[it.entry] = it.copy(stamp = it.file.lastModified(), length = it.file.length()) }
                _state.update { it.copy(modified = emptyList(), apkChanged = it.apkChanged || it.isApk) }
                reload(keepDir = true)
            }.onFailure { e ->
                if (e is EntryEncodeException) {
                    _state.update { it.copy(modified = emptyList(), encodeError = EncodeError(e.entry, e.file, e.message ?: tr(R.string.archive_invalid_xml))) }
                }
            }
        }
    }

    fun closeBuild() = _state.update { it.copy(build = null) }

    private class EntryEncodeException(val entry: String, val file: File, message: String) : java.io.IOException(message)

    private fun stage(change: OpenedEntry, archive: File, isApk: Boolean, staged: File): File = when (change.codec) {
        EntryCodec.NONE -> change.file
        EntryCodec.AXML -> {
            val text = change.file.readText()
            val bytes = try {
                if (isApk) AxmlCodec.encodeForApk(text, archive) else AxmlCodec.encodeStandalone(text)
            } catch (e: AxmlEncodeException) {
                throw EntryEncodeException(change.entry, change.file, e.message ?: tr(R.string.archive_invalid_xml))
            }
            File(staged, change.entry.replace('/', '_')).apply { writeBytes(bytes) }
        }
    }

    fun dismissEncodeError() = _state.update { it.copy(encodeError = null) }

    fun discardEdits(entry: String) {
        opened.remove(entry)?.file?.delete()
        _state.update { it.copy(encodeError = null) }
    }

    fun discardUpdates(deleteCopies: Boolean = true) {
        _state.value.modified.forEach {
            if (deleteCopies) {
                opened.remove(it.entry)
                it.file.delete()
            } else {
                opened[it.entry] = it.copy(stamp = it.file.lastModified(), length = it.file.length())
            }
        }
        _state.update { it.copy(modified = emptyList()) }
    }

    fun checkConflictsAndExtract(paths: Set<String>, destDir: String, passwordOverride: CharArray? = null, onDone: (String) -> Unit = {}) {
        val s = _state.value
        val pw = passwordOverride?.takeIf { it.isNotEmpty() } ?: password
        startTask(tr(R.string.archive_extracting), onError = { e ->
            _state.update { it.copy(message = tr(R.string.archive_extract_failed, e.message ?: e.javaClass.simpleName)) }
        }) { id ->
            val filesToExtract = withContext(Dispatchers.IO) {
                if (paths.isEmpty()) tree.files(s.dir) else tree.files(s.dir).filter { e ->
                    paths.any { p -> e.path == p || e.path.startsWith("$p/") }
                }
            }
            val dest = File(destDir)
            val conflicts = withContext(Dispatchers.IO) {
                filesToExtract.map { it.path }.filter { File(dest, it).exists() }
            }
            _state.update { if (it.task?.id == id) it.copy(task = null) else it }
            TaskBoard.finish(id, getApplication())
            if (conflicts.isNotEmpty()) {
                _state.update { it.copy(extractConflictPrompt = ExtractConflictPrompt(paths, destDir, pw, conflicts)) }
            } else {
                extract(paths, destDir, pw, Conflict.OVERWRITE, onDone)
            }
        }
    }

    fun confirmExtractConflict(conflict: Conflict, onDone: (String) -> Unit = {}) {
        val prompt = _state.value.extractConflictPrompt ?: return
        _state.update { it.copy(extractConflictPrompt = null) }
        extract(prompt.paths, prompt.destDir, prompt.password, conflict, onDone)
    }

    fun dismissExtractConflict() = _state.update { it.copy(extractConflictPrompt = null) }

    fun cancelCurrentTask() {
        val task = _state.value.task ?: return
        if (task.id > 0) TaskBoard.cancel(task.id)
    }

    fun hideCurrentTask() {
        val task = _state.value.task ?: return
        if (task.id <= 0) return
        TaskBoard.hide(task.id)
        _state.update { if (it.task?.id == task.id) it.copy(task = null) else it }
    }

    private fun markTaskCancelling() {
        _state.update { state ->
            state.copy(
                task = state.task?.copy(
                    title = tr(R.string.explorer_task_cancelling),
                    detail = "",
                    indeterminate = true,
                    cancellable = false,
                    cancelling = true,
                ),
            )
        }
    }

    private fun startTask(
        title: String,
        cancellable: Boolean = true,
        onError: (Exception) -> Unit = {},
        body: suspend (Long) -> Unit,
    ) {
        var job: Job? = null
        val id = TaskBoard.register(getApplication(), title, cancellable) {
            job?.cancel()
            markTaskCancelling()
        }
        job = viewModelScope.launch {
            _state.update { it.copy(task = TaskState(title, indeterminate = true, id = id, cancellable = cancellable)) }
            try {
                body(id)
            } catch (e: CancellationException) {
                _state.update { if (it.task?.id == id) it.copy(task = null, message = tr(R.string.explorer_task_cancelled)) else it }
                throw e
            } catch (e: Exception) {
                onError(e)
            } finally {
                _state.update { if (it.task?.id == id) it.copy(task = null) else it }
                TaskBoard.finish(id, getApplication())
            }
        }
    }

    /**
     * Picks the access that can create the destination: a folder that does not
     * exist yet is judged by its nearest existing ancestor, so extracting into
     * a new folder under root-only storage still goes through root.
     */
    private suspend fun writeAccessFor(destDir: String): FileAccess {
        var dir: File? = File(destDir)
        while (dir != null && !runCatching { dir!!.exists() }.getOrDefault(false)) {
            dir = dir!!.parentFile
        }
        val writable = runCatching { dir?.canWrite() == true }.getOrDefault(false)
        return if (writable) LocalFileAccess else (RootManager.access() ?: LocalFileAccess)
    }

    fun extractWithChoice(paths: Set<String>, destDir: String, passwordOverride: CharArray? = null, choice: ConflictChoice, onDone: (String) -> Unit = {}) {
        when (choice) {
            ConflictChoice.ASK -> checkConflictsAndExtract(paths, destDir, passwordOverride, onDone)
            ConflictChoice.KEEP_BOTH -> extract(paths, destDir, passwordOverride, Conflict.KEEP_BOTH, onDone)
            ConflictChoice.OVERWRITE -> extract(paths, destDir, passwordOverride, Conflict.OVERWRITE, onDone)
            ConflictChoice.SKIP -> extract(paths, destDir, passwordOverride, Conflict.SKIP, onDone)
        }
    }

    fun extract(paths: Set<String>, destDir: String, passwordOverride: CharArray? = null, conflict: Conflict = Conflict.OVERWRITE, onDone: (String) -> Unit = {}) {
        val s = _state.value
        val selection = if (paths.isEmpty()) null else ArchiveSelection(paths, base = s.dir)
        val pw = passwordOverride?.takeIf { it.isNotEmpty() } ?: password
        val file = File(s.path)
        val title = tr(R.string.archive_extracting)

        startTask(title, onError = { e ->
            _state.update { it.copy(message = tr(R.string.archive_extract_failed, e.message ?: e.javaClass.simpleName)) }
        }) { id ->
            val access = if (file.canRead()) LocalFileAccess else (RootManager.access() ?: LocalFileAccess)
            val writeAccess = writeAccessFor(destDir)
            ArchiveManager.extract(s.path, destDir, from = access, to = writeAccess, password = pw, selection = selection, conflict = conflict, context = getApplication()).collect { p ->
                if (p is OpProgress.Running) {
                    TaskBoard.progress(id, p)
                    _state.update { it.copy(task = taskState(title, p, id)) }
                }
            }
            _state.update { it.copy(selected = emptySet(), message = tr(R.string.archive_extracted_to, destDir)) }
            onDone(destDir)
        }
    }

    fun delete(paths: Set<String>) {
        val s = _state.value
        if (!s.canUpdate || paths.isEmpty()) return
        runTask(R.string.archive_deleting, R.string.archive_delete_failed, "Deleting", onSuccess = {
            _state.update { it.copy(selected = emptySet(), apkChanged = it.apkChanged || it.isApk) }
            reload(keepDir = true)
        }) {
            val removed = ZipEditor.delete(File(s.path), paths)
            if (removed == 0) throw java.io.IOException(tr(R.string.archive_nothing_to_delete))
        }
    }

    fun rename(path: String, newName: String) {
        val s = _state.value
        val name = newName.trim()
        if (!s.canUpdate || name.isEmpty() || name.contains('/')) return
        val parent = path.substringBeforeLast('/', "")
        runTask(R.string.archive_renaming, R.string.archive_rename_failed, "Renaming", onSuccess = {
            _state.update { it.copy(selected = emptySet(), apkChanged = it.apkChanged || it.isApk) }
            reload(keepDir = true)
        }) {
            ZipEditor.rename(File(s.path), path, if (parent.isEmpty()) name else "$parent/$name")
        }
    }

    fun add(sources: List<File>) {
        val s = _state.value
        if (!s.canUpdate || sources.isEmpty()) return
        runTask(R.string.archive_adding, R.string.archive_add_failed, "Adding", onSuccess = {
            _state.update { it.copy(apkChanged = it.apkChanged || it.isApk, message = trPlural(R.plurals.archive_added_items, sources.size, sources.size)) }
            reload(keepDir = true)
        }) {
            ZipEditor.add(File(s.path), sources, s.dir)
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun acknowledgeApkChange() = _state.update { it.copy(apkChanged = false) }

    private fun runTask(@StringRes title: Int, @StringRes failed: Int, soundKey: String, onSuccess: () -> Unit, work: () -> Unit) {
        startTask(tr(title), onError = { e ->
            UiSounds.play(UiSound.ERROR)
            _state.update { it.copy(message = tr(failed, e.message ?: e.javaClass.simpleName)) }
        }) {
            withContext(Dispatchers.IO) { work() }
            UiSounds.forTask(soundKey, failed = false, okCount = 1)
            onSuccess()
        }
    }

    override fun onCleared() {
        password?.fill('\u0000')
        val root = runCatching { cacheRoot }.getOrNull()
        if (root != null && _state.value.path.isNotEmpty()) FsUtil.deleteRecursively(root)
    }

    private companion object {
        fun sorted(list: List<ArchiveEntry>): List<ArchiveEntry> =
            list.sortedWith(compareBy<ArchiveEntry>({ !it.isDirectory }, { it.name.lowercase() }))

        fun digest(text: String): String =
            MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
    }
}