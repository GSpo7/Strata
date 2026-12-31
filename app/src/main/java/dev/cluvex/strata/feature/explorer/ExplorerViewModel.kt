@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package dev.cluvex.strata.feature.explorer

import dev.cluvex.strata.core.model.Pane
import dev.cluvex.strata.core.fs.RESTRICTED_ANDROID_DIR
import dev.cluvex.strata.core.fs.isInRestrictedAndroidDir
import dev.cluvex.strata.core.fs.isRestrictedAndroidDir
import dev.cluvex.strata.core.i18n.separator
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.i18n.trPlural
import dev.cluvex.strata.core.vault.Vault
import dev.cluvex.strata.core.vault.VaultLockedException
import dev.cluvex.strata.core.vault.VaultStore
import dev.cluvex.strata.core.vault.VaultTransfers
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.os.Environment
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.core.apk.ApkSigning
import dev.cluvex.strata.core.apk.KeyStoreFactory
import dev.cluvex.strata.core.apk.KeystoreFile
import dev.cluvex.strata.core.apk.KeystoreFormat
import dev.cluvex.strata.core.apk.SavedKeys
import dev.cluvex.strata.core.apk.SigningKey
import dev.cluvex.strata.core.apk.SigningKeys
import dev.cluvex.strata.core.archive.ArchiveCreator
import dev.cluvex.strata.core.archive.ArchiveManager
import dev.cluvex.strata.core.archive.ArchiveOptions
import dev.cluvex.strata.core.archive.PasswordRequiredException
import dev.cluvex.strata.core.archive.WrongPasswordException
import dev.cluvex.strata.core.data.PasswordStore
import dev.cluvex.strata.core.bookmarks.Bookmark
import dev.cluvex.strata.core.bookmarks.BookmarkRepository
import dev.cluvex.strata.core.bookmarks.BookmarkTrees
import dev.cluvex.strata.core.text.Base64Tool
import dev.cluvex.strata.core.task.TaskBoard
import dev.cluvex.strata.core.task.TaskNotifier
import dev.cluvex.strata.core.task.TaskState
import dev.cluvex.strata.core.task.taskState
import dev.cluvex.strata.core.bookmarks.Bookmarks
import dev.cluvex.strata.core.crypto.FileCipher
import dev.cluvex.strata.core.crypto.IncorrectPasswordException
import dev.cluvex.strata.core.data.SettingsRepository
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.data.StartFolders
import dev.cluvex.strata.core.fs.DropRules
import dev.cluvex.strata.core.fs.DropVerdict
import dev.cluvex.strata.core.fs.TopLevel
import dev.cluvex.strata.core.fs.Conflict
import dev.cluvex.strata.core.fs.DirectoryLister
import dev.cluvex.strata.core.fs.FileBackup
import dev.cluvex.strata.core.dex.DexConvert
import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.fs.FileOperations
import dev.cluvex.strata.core.fs.FsUtil
import dev.cluvex.strata.core.fs.LinkRequest
import dev.cluvex.strata.core.fs.Listing
import dev.cluvex.strata.core.fs.Mounts
import dev.cluvex.strata.core.fs.MountEntry
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.fs.OpProgress
import dev.cluvex.strata.core.model.ConflictChoice
import dev.cluvex.strata.core.model.DropAction
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.model.PaneMode
import dev.cluvex.strata.core.model.visibleIn
import dev.cluvex.strata.core.pdf.PdfMerger
import dev.cluvex.strata.core.model.SortOrder
import dev.cluvex.strata.core.open.IncomingFiles
import dev.cluvex.strata.core.open.IncomingPaths
import dev.cluvex.strata.core.plugin.PluginFiles
import dev.cluvex.strata.core.remote.Place
import dev.cluvex.strata.core.remote.RemoteConnection
import dev.cluvex.strata.core.remote.RemoteConnectionRepository
import dev.cluvex.strata.core.remote.RemoteHostKeyChangedException
import dev.cluvex.strata.core.remote.RemotePasswordNeededException
import dev.cluvex.strata.core.remote.RemoteSessions
import dev.cluvex.strata.core.remote.RemoteTransfers
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.rename.AndroidRenameInfo
import dev.cluvex.strata.core.rename.BatchRename
import dev.cluvex.strata.core.rename.RenameOrder
import dev.cluvex.strata.core.rename.RenamePlan
import dev.cluvex.strata.core.rename.RenameRule
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.root.RootShell
import dev.cluvex.strata.core.shizuku.ShizukuManager
import dev.cluvex.strata.core.root.RootPaths
import dev.cluvex.strata.core.sound.UiSound
import dev.cluvex.strata.core.sound.UiSounds
import dev.cluvex.strata.core.tools.FileSplitter
import dev.cluvex.strata.core.tools.SplitMethod
import dev.cluvex.strata.core.trash.RecycleBin
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class ExplorerViewModel(
    app: Application,
    private val settingsRepo: SettingsRepository = SettingsRepository(app),
    private val bookmarkRepo: BookmarkRepository = BookmarkRepository(app),
    private val remoteRepo: RemoteConnectionRepository = RemoteConnectionRepository(app),
    initialSettings: StrataSettings? = null,
) : AndroidViewModel(app) {

    val rootPath: String = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"

    val recycleBin: RecycleBin = RecycleBin.forStorage(rootPath)

    private val sessions = RemoteSessions(
        lookup = { id -> if (id == Vault.ID) Vault.connection() else remoteRepo.connections.first().firstOrNull { it.id == id } },
        onTrusted = { c -> remoteRepo.save(c) },
    )

    private val remoteOpened = LinkedHashMap<String, RemoteOpened>()

    private data class RemoteOpened(val uri: String, val stamp: Long, val length: Long)

    private val lister = DirectoryLister(
        storageRoot = rootPath,
        local = { p ->
            withContext(Dispatchers.IO) {
                val dir = File(p).takeIf { it.isDirectory } ?: return@withContext null
                val files = dir.listFiles() ?: return@withContext null
                val showHidden = _state.value.settings.showHidden
                val visible = if (showHidden) files.toList() else files.filter { !it.name.startsWith(".") }
                if (visible.size < 128) {
                    visible.map { FileItem.of(it, LocalFileAccess) }
                } else {
                    runCatching {
                        visible.parallelStream().map { FileItem.of(it, LocalFileAccess) }.collect(java.util.stream.Collectors.toList())
                    }.getOrElse { visible.map { FileItem.of(it, LocalFileAccess) } }
                }
            }
        },
        root = { p ->
            val privileged = if (rootEnabled) privilegedAccess(prompt = false) else null
            val shellList = if (rootEnabled) withContext(Dispatchers.IO) { RootShell.list(p, privileged) } else null
            Log.i("StrataNav", "root list p=$p rootEnabled=$rootEnabled shell=${shellList?.size}")
            shellList ?: privilegedAccess()?.let { a ->
                runCatching { withContext(Dispatchers.IO) { a.list(p) } }
                    .onFailure { Log.w("StrataNav", "RootFileAccess list failed p=$p", it) }
                    .getOrNull()
            }
        },
        missing = { p -> isMissing(p) },
        fallback = { p ->
            withContext(Dispatchers.IO) {
                when (p) {
                    "/" -> TopLevel.probe()
                    else -> TopLevel.probeVirtual(p, rootPath, externalVolumes())
                }
            }
        },
        remote = { uri -> listRemote(uri) },
    )

    private val _state = MutableStateFlow(
        ExplorerUiState(
            left = PaneState(path = rootPath),
            middle = PaneState(path = rootPath),
            right = PaneState(path = rootPath),
            mode = initialSettings?.paneMode ?: PaneMode.DUAL,
            settings = initialSettings ?: StrataSettings(),
        ),
    )
    val state: StateFlow<ExplorerUiState> = _state.asStateFlow()

    private val navJobs = mutableMapOf<Pane, Job>()
    private val blockJobs = mutableMapOf<Pane, Job>()
    private val taskJobs = mutableMapOf<Long, Job>()
    private var nextTaskId = 1L

    private val rootEnabled: Boolean get() = _state.value.settings.rootAccess
    private val shizukuEnabled: Boolean get() = _state.value.settings.shizukuAccess

    private fun externalVolumes(): List<String> =
        runCatching {
            getApplication<Application>().getExternalFilesDirs(null)
                .filterNotNull()
                .mapNotNull { it.absolutePath.substringBefore("/Android/").takeIf { path -> path != it.absolutePath } }
        }.getOrDefault(emptyList())

    suspend fun listForExport(path: String): List<dev.cluvex.strata.core.model.FileItem>? =
        runCatching { lister.list(path, rootEnabled).items }.getOrNull()

    suspend fun archiveAccessForExport(): dev.cluvex.strata.core.fs.FileAccess =
        if (rootEnabled) (privilegedAccess(prompt = false) ?: dev.cluvex.strata.core.fs.LocalFileAccess)
        else dev.cluvex.strata.core.fs.LocalFileAccess

    private suspend fun privilegedAccess(prompt: Boolean = true): dev.cluvex.strata.core.root.RootFileAccess? {
        if (rootEnabled) RootManager.access()?.let { return it }
        if (!shizukuEnabled) return null
        if (!prompt && !ShizukuManager.isReady) return null
        return ShizukuManager.access()
    }

    private val privilegedAvailable: Boolean get() = rootEnabled || (shizukuEnabled && ShizukuManager.isReady)

    private val renameInfo = AndroidRenameInfo(app)

    init {
        TaskNotifier.cancelHandler = { id -> if (!cancelTask(id)) TaskBoard.cancel(id) }
        viewModelScope.launch {
            var previousRoot: Boolean? = null
            settingsRepo.settings.collect { s ->
                _state.update { it.copy(settings = s, mode = s.paneMode, active = it.active.visibleIn(s.paneMode)) }
                if (previousRoot != null && previousRoot != s.rootAccess) onRootModeChanged(s.rootAccess)
                previousRoot = s.rootAccess
            }
        }
        viewModelScope.launch { bookmarkRepo.bookmarks.collect { b -> _state.update { it.copy(bookmarks = b) } } }
        viewModelScope.launch {
            var previous = emptyMap<String, RemoteConnection>()
            remoteRepo.connections.collect { c ->
                _state.update { it.copy(storages = c.filterNot { BookmarkTrees.isTreeConnection(it) }) }
                val now = c.associateBy { it.id }
                previous.forEach { (id, old) ->
                    val new = now[id]
                    if (new == null || new.copy(hostKey = "") != old.copy(hostKey = "")) sessions.forget(id)
                }
                previous = now
            }
        }
        viewModelScope.launch { settingsRepo.renameHistory.collect { h -> _state.update { it.copy(renameHistory = h) } } }
        if (Vault.ready) {
            viewModelScope.launch {
                Vault.store.state.collect { s ->
                    if (s != VaultStore.State.UNLOCKED) leaveVault(s == VaultStore.State.LOCKED)
                }
            }
        }
        viewModelScope.launch {
            settingsRepo.settings.map { it.trashAutoCleanDays }.distinctUntilChanged().collect { days ->
                if (days > 0) {
                    val purged = withContext(Dispatchers.IO) { recycleBin.purgeOlderThan(days * 86_400_000L) }
                    if (purged > 0) postMessage(tr(R.string.explorer_trash_cleaned, purged))
                }
            }
        }
        viewModelScope.launch {
            val s = settingsRepo.settings.first()
            val last = settingsRepo.lastFolders.first()
            val start = StartFolders.resolve(s.behavior, last, rootPath)
            for (pane in Pane.entries) {
                val target = when (pane) {
                    Pane.LEFT -> start.left
                    Pane.CENTER -> start.middle
                    Pane.RIGHT -> start.right
                }
                if (navJobs[pane] == null) navigate(pane, target, initial = true, history = HistoryOp.NONE, fallbacks = listOf(rootPath))
            }
            for (pane in Pane.entries) navJobs[pane]?.join()
            _state.map { Triple(it.left.path, it.middle.path, it.right.path) }.distinctUntilChanged().debounce(800).collect { (l, m, r) ->
                if (!RemoteUri.isRemote(l) && !RemoteUri.isRemote(m) && !RemoteUri.isRemote(r)) settingsRepo.setLastFolders(l, r, m)
            }
        }
    }

    private fun conflictPolicy(): Conflict? = when (_state.value.settings.operations.conflict) {
        ConflictChoice.ASK -> null
        ConflictChoice.KEEP_BOTH -> Conflict.KEEP_BOTH
        ConflictChoice.OVERWRITE -> Conflict.OVERWRITE
        ConflictChoice.SKIP -> Conflict.SKIP
    }

    private val keepTime: Boolean get() = _state.value.settings.operations.keepModifiedTime

    private suspend fun conflictsIn(dst: PaneState, names: List<String>): List<String> = conflictsAt(dst.path, dst.viaRoot, names)

    private suspend fun conflictsAt(path: String, viaRoot: Boolean, names: List<String>): List<String> = withContext(Dispatchers.IO) {
        if (RemoteUri.isRemote(path)) {
            val taken = runCatching {
                sessions.use(RemoteUri.id(path)) { fs -> fs.list(RemoteUri.path(path)).mapTo(HashSet()) { it.name } }
            }.getOrDefault(emptySet())
            return@withContext names.filter { it in taken }
        }
        val to = runCatching { access(path, write = true, viaRoot = viaRoot) }.getOrNull() ?: return@withContext emptyList<String>()
        val destFile = to.file(path)
        names.filter { FsUtil.exists(to.child(destFile, it), to) }
    }

    fun setPaneMode(mode: PaneMode) {
        val current = _state.value
        if (current.settings.paneMode == mode) return
        viewModelScope.launch { settingsRepo.setPaneMode(mode) }
        _state.update { it.copy(mode = mode, active = it.active.visibleIn(mode)) }
    }

    fun setActive(pane: Pane) {
        if (_state.value.active != pane) _state.update { it.copy(active = pane) }
    }

    fun open(pane: Pane, item: FileItem) {
        if (item.isDirectory) openPath(pane, item.path)
    }

    fun openPath(pane: Pane, path: String) {
        val clean = path.trim().let { if (it.length > 1) it.trimEnd('/') else it }
        if (clean.isEmpty()) return
        if (RemoteUri.isRemote(clean)) return navigate(pane, clean)
        val resolved = if (clean.startsWith("/")) clean else File(_state.value.pane(pane).path, clean).path
        if (isRestrictedAndroidDir(resolved) && !rootEnabled && !shizukuEnabled) {
            updatePane(pane) {
                it.copy(
                    path = resolved,
                    items = emptyList(),
                    loading = false,
                    error = RESTRICTED_ANDROID_DIR,
                    viaRoot = false,
                    selected = emptySet(),
                    direction = NavDirection.NONE,
                    cameFrom = null,
                )
            }
            return
        }
        navigate(pane, resolved)
    }

    fun navigateUp(pane: Pane) {
        val current = _state.value.pane(pane).path
        if (RemoteUri.isRemote(current)) {
            RemoteUri.parent(current)?.let { return navigate(pane, it) }
            val places = _state.value.pane(pane).history.outsideStorages(rootPath)
            navigate(pane, places.first(), fallbacks = places.drop(1))
            return
        }
        val pkg = getApplication<Application>().packageName
        val trimmed = current.trimEnd('/')
        if (!rootEnabled && !shizukuEnabled &&
            (trimmed.endsWith("/Android/data/$pkg") || trimmed.endsWith("/Android/obb/$pkg"))
        ) {
            val restricted = File(trimmed).parentFile
            if (restricted != null && isRestrictedAndroidDir(restricted.path)) {
                updatePane(pane) {
                    it.copy(
                        path = restricted.path,
                        items = emptyList(),
                        loading = false,
                        error = RESTRICTED_ANDROID_DIR,
                        viaRoot = false,
                        selected = emptySet(),
                        direction = NavDirection.NONE,
                        cameFrom = null,
                    )
                }
                return
            }
        }
        val ancestors = generateSequence(File(_state.value.pane(pane).path).parentFile) { it.parentFile }.map { it.path }.toList()
        if (ancestors.isEmpty()) return
        navigate(pane, ancestors.first(), fallbacks = ancestors.drop(1))
    }

    fun goHome(pane: Pane) = navigate(pane, rootPath)

    fun goBack(pane: Pane) {
        val target = _state.value.pane(pane).history.back.lastOrNull() ?: return
        navigate(pane, target, history = HistoryOp.BACK)
    }

    fun goForward(pane: Pane) {
        val target = _state.value.pane(pane).history.forward.lastOrNull() ?: return
        navigate(pane, target, history = HistoryOp.FORWARD)
    }

    fun refresh(pane: Pane, reveal: Collection<String> = emptyList()) =
        navigate(pane, _state.value.pane(pane).path, refresh = true, history = HistoryOp.NONE, reveal = reveal)

    fun refreshAll() {
        for (pane in _state.value.visiblePanes) {
            if (!_state.value.pane(pane).loading) refresh(pane)
        }
    }

    fun refreshForBroadcast(action: String?, data: Uri?) {
        val path = data?.path?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return
        val state = _state.value
        val parent = path.substringBeforeLast('/', "")
        val mountChange = action == android.content.Intent.ACTION_MEDIA_MOUNTED ||
            action == android.content.Intent.ACTION_MEDIA_UNMOUNTED ||
            action == android.content.Intent.ACTION_MEDIA_EJECT
        val affected = state.visiblePanes.filter { pane ->
            val current = state.pane(pane).path.trimEnd('/')
            current == path || current == parent || current.startsWith("$path/") ||
                (mountChange && path.startsWith("$current/"))
        }
        affected.forEach { refresh(it) }
    }

    private fun navigate(
        pane: Pane,
        path: String,
        refresh: Boolean = false,
        initial: Boolean = false,
        history: HistoryOp = HistoryOp.VISIT,
        reveal: Collection<String> = emptyList(),
        fallbacks: List<String> = emptyList(),
        immediateLoading: Boolean = false,
    ) {
        navJobs[pane]?.cancel()
        blockJobs[pane]?.cancel()
        updatePane(pane) { it.copy(loading = true, blocking = immediateLoading, selected = if (immediateLoading) emptySet() else it.selected) }
        if (!immediateLoading) {
            blockJobs[pane] = viewModelScope.launch {
                kotlinx.coroutines.delay(800)
                if (navJobs[pane]?.isActive == true) {
                    updatePane(pane) { it.copy(blocking = true, selected = emptySet()) }
                }
            }
        }
        navJobs[pane] = viewModelScope.launch {
            var opened = path
            val listing = try {
                listFirst(listOf(path) + fallbacks) { opened = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("StrataNav", "navigate failed pane=$pane path=$path", e)
                updatePane(pane) { it.copy(loading = false, blocking = false, error = if (initial) e.message else it.error) }
                if (!initial && !askAboutStorage(pane, path, e)) {
                    val shown = if (RemoteUri.isRemote(path)) _state.value.displayPath(path) else File(path).name.ifEmpty { path }
                    postMessage(tr(R.string.explorer_cannot_open, shown, e.message ?: tr(R.string.explorer_permission_denied)))
                }
                return@launch
            }
            val items = listing.items
            Log.i("StrataNav", "navigate ok pane=$pane path=$opened items=${items.size} viaRoot=${listing.viaRoot}")
            updatePane(pane) { p ->
                val samePath = p.path == opened
                val dir = directionOf(p.path, opened)
                p.copy(
                    path = opened,
                    items = items,
                    loading = false,
                    blocking = false,
                    error = null,
                    viaRoot = listing.viaRoot,
                    selected = if (samePath) p.selected.filterTo(HashSet()) { s -> items.any { it.path == s } } else emptySet(),
                    direction = if (initial || refresh || samePath) NavDirection.NONE else dir,
                    cameFrom = if (!samePath && dir == NavDirection.BACK) childTowards(opened, p.path) else null,
                    history = if (samePath) p.history else when (history) {
                        HistoryOp.VISIT -> p.history.visit(p.path, opened)
                        HistoryOp.BACK -> p.history.afterBack(p.path)
                        HistoryOp.FORWARD -> p.history.afterForward(p.path)
                        HistoryOp.NONE -> p.history
                    },
                    reveal = reveal.toSet(),
                    revealSeq = if (reveal.isEmpty()) p.revealSeq else p.revealSeq + 1,
                )
            }
            refreshMountState(pane, opened, listing.viaRoot)
        }
    }

    private var mountsCache: Pair<Long, List<MountEntry>>? = null

    private suspend fun mounts(force: Boolean = false): List<MountEntry> {
        val now = android.os.SystemClock.elapsedRealtime()
        mountsCache?.let { (t, m) -> if (!force && now - t < 3_000) return m }
        val text = withContext(Dispatchers.IO) {
            (if (rootEnabled) runCatching { RootManager.exec("cat /proc/self/mounts").out.joinToString("\n") }.getOrNull() else null)
                ?: runCatching { File("/proc/self/mounts").readText() }.getOrDefault("")
        }
        return Mounts.parse(text).also { mountsCache = now to it }
    }

    private fun refreshMountState(pane: Pane, path: String, viaRoot: Boolean) {
        if (RemoteUri.isRemote(path)) {
            updatePane(pane) { if (it.path == path) it.copy(mount = null, readOnly = false) else it }
            return
        }
        viewModelScope.launch {
            val table = mounts()
            val (m, ro) = withContext(Dispatchers.IO) { Mounts.mountOf(File(path), table) to Mounts.readOnly(File(path), table, viaRoot) }
            updatePane(pane) { if (it.path == path) it.copy(mount = m, readOnly = ro) else it }
        }
    }

    fun remount(pane: Pane, writable: Boolean) = viewModelScope.launch {
        val m = _state.value.pane(pane).mount ?: return@launch
        if (writable && Mounts.isReadOnlyType(m)) {
            postMessage(tr(R.string.explorer_remount_ro_fs, m.point, m.type.uppercase()))
            return@launch
        }
        val r = runCatching { RootManager.exec(Mounts.remountCommand(m, writable) + " 2>&1") }.getOrNull()
        val detail = r?.out?.joinToString(" ")?.trim().orEmpty()
        postMessage(
            when {
                r == null -> tr(R.string.explorer_root_unavailable)
                r.isSuccess -> tr(if (writable) R.string.explorer_mounted_rw else R.string.explorer_mounted_ro, m.point)
                detail.isNotEmpty() -> tr(R.string.explorer_remount_failed_detail, m.point, detail)
                else -> tr(R.string.explorer_remount_failed, m.point)
            },
        )
        mounts(force = true)
        refresh(pane)
    }

    private suspend fun listFirst(paths: List<String>, opened: (String) -> Unit): Listing {
        var first: Exception? = null
        for (p in paths) {
            try {
                return lister.list(p, privilegedAvailable).also { opened(p) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (first == null) first = e
            }
        }
        throw first ?: IOException("nothing to open")
    }

    private suspend fun isMissing(path: String): Boolean = withContext(Dispatchers.IO) {
        val f = File(path)
        if (f.exists()) return@withContext false
        f.parentFile?.list()?.let { siblings -> return@withContext f.name !in siblings }
        val priv = privilegedAccess(prompt = false)?.file(path) ?: return@withContext false
        !priv.exists()
    }

    private fun onRootModeChanged(enabled: Boolean) {
        for (p in Pane.entries) {
            if (!enabled && _state.value.pane(p).viaRoot) navigate(p, rootPath) else refresh(p)
        }
    }

    fun toggleSelect(pane: Pane, item: FileItem, sound: Boolean = true) {
        if (sound && _state.value.pane(pane).selected.isEmpty()) UiSounds.play(UiSound.SELECT)
        updatePane(pane) {
            val next = it.selected.toMutableSet()
            if (!next.add(item.path)) next.remove(item.path)
            it.copy(selected = next)
        }
    }

    fun selectAll(pane: Pane, visiblePaths: List<String>) =
        updatePane(pane) { it.copy(selected = visiblePaths.toSet()) }

    fun invertSelection(pane: Pane, visiblePaths: List<String>) = updatePane(pane) {
        it.copy(selected = visiblePaths.filterNot { p -> p in it.selected }.toSet())
    }

    fun clearSelection(pane: Pane) = updatePane(pane) { it.copy(selected = emptySet()) }

    private fun selectedItems(pane: Pane): List<FileItem> {
        val ps = _state.value.pane(pane)
        return ps.items.filter { it.path in ps.selected }
    }

    fun selectionOf(pane: Pane): List<FileItem> = selectedItems(pane)

    fun setSort(order: SortOrder) = viewModelScope.launch { settingsRepo.setSortOrder(order) }

    fun setFolderSort(path: String, order: SortOrder?) = viewModelScope.launch { settingsRepo.setFolderSort(path, order) }
    fun setPaneSort(pane: Pane, order: SortOrder?) = viewModelScope.launch { settingsRepo.setPaneSort(pane, order) }
    fun setShowHidden(value: Boolean) = viewModelScope.launch { settingsRepo.setShowHidden(value) }

    fun setSearchActive(active: Boolean) = _state.update {
        it.copy(searchActive = active, query = if (active) it.query else "")
    }

    fun setQuery(q: String) = _state.update { it.copy(query = q) }

    fun newFolder(pane: Pane, name: String) {
        if (_state.value.isRemote(pane)) remoteCreate(pane, name, folder = true)
        else create(pane) { dir, access -> FileOperations.mkdir(dir, name, access) }
    }

    fun newFile(pane: Pane, name: String) {
        if (_state.value.isRemote(pane)) remoteCreate(pane, name, folder = false)
        else create(pane) { dir, access -> FileOperations.newFile(dir, name, access) }
    }

    private fun create(pane: Pane, op: suspend (String, FileAccess) -> Result<FileItem>) = viewModelScope.launch {
        val ps = _state.value.pane(pane)
        val result = try {
            op(ps.path, access(ps.path, write = true, viaRoot = ps.viaRoot))
        } catch (e: IOException) {
            Result.failure(e)
        }
        result
            .onSuccess { created -> refreshAllRevealing(ps.path, listOf(created.path)) }
            .onFailure { postMessage(it.message) }
    }

    fun rename(pane: Pane, item: FileItem, newName: String) = viewModelScope.launch {
        if (RemoteUri.isRemote(item.path)) return@launch remoteRename(item, newName)
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return@launch
        val clean = newName.trim()
        FileOperations.validateName(clean)?.let { return@launch postMessage(it) }
        if (clean == item.name) return@launch
        val access = access(dir, write = true, viaRoot = ps.viaRoot)
        val target = access.child(access.file(dir), clean)
        if (FsUtil.exists(target, access) && !clean.equals(item.name, ignoreCase = true)) {
            _state.update { it.copy(renamePrompt = RenamePrompt(pane, item, clean, clean)) }
            return@launch
        }
        applyRename(pane, item, clean, null)
    }

    fun cancelRename() = _state.update { it.copy(renamePrompt = null) }

    fun confirmRename(mode: RenameConflict) {
        val prompt = _state.value.renamePrompt ?: return
        _state.update { it.copy(renamePrompt = null) }
        viewModelScope.launch { applyRename(prompt.pane, prompt.item, prompt.newName, mode) }
    }

    private suspend fun applyRename(pane: Pane, item: FileItem, newName: String, mode: RenameConflict?) {
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return
        val access = access(dir, write = true, viaRoot = ps.viaRoot)
        val src = access.file(item.path)
        val target = access.child(access.file(dir), newName)
        val result = try {
            when (mode) {
                null -> FileOperations.rename(item, newName, access)
                RenameConflict.SWAP -> swapNames(src, target, access)
                RenameConflict.DELETE -> {
                    FsUtil.deleteRecursively(target, access)
                    if (src.renameTo(target)) Result.success(FileOperations.itemOf(target, access))
                    else Result.failure(IOException(tr(R.string.files_rename_failed)))
                }
                RenameConflict.BACKUP -> {
                    val timestamped = _state.value.settings.backup.timestamped
                    val parent = target.parentFile ?: throw IOException(tr(R.string.files_rename_failed))
                    val backup = access.child(parent, FileBackup.backupNameFor(target.name, timestamped))
                    if (FsUtil.exists(backup, access)) FsUtil.deleteRecursively(backup, access)
                    if (!target.renameTo(backup)) throw IOException(tr(R.string.explorer_rename_backup_failed))
                    if (src.renameTo(target)) Result.success(FileOperations.itemOf(target, access))
                    else {
                        backup.renameTo(target)
                        Result.failure(IOException(tr(R.string.files_rename_failed)))
                    }
                }
            }
        } catch (e: IOException) {
            Result.failure(e)
        }
        result
            .onSuccess { renamed -> refreshAllRevealing(dir, listOf(renamed.path)) }
            .onFailure { postMessage(it.message) }
    }

    private fun swapNames(src: File, target: File, access: FileAccess): Result<FileItem> {
        val parent = src.parentFile ?: return Result.failure(IOException(tr(R.string.files_rename_failed)))
        val temp = access.child(parent, ".strata-swap-${java.util.UUID.randomUUID()}")
        if (!src.renameTo(temp)) return Result.failure(IOException(tr(R.string.files_rename_failed)))
        if (!target.renameTo(src)) {
            temp.renameTo(src)
            return Result.failure(IOException(tr(R.string.files_rename_failed)))
        }
        if (!temp.renameTo(access.child(parent, target.name))) {
            return Result.failure(IOException(tr(R.string.files_rename_failed)))
        }
        return Result.success(FileOperations.itemOf(target, access))
    }

    fun restoreBackup(pane: Pane, item: FileItem) = viewModelScope.launch {
        if (RemoteUri.isRemote(item.path)) return@launch postMessage(tr(R.string.explorer_not_on_storage))
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return@launch
        val access = access(dir, write = true, viaRoot = ps.viaRoot)
        FileBackup.restore(access.file(item.path), access)
            .onSuccess { restored -> refreshAllRevealing(dir, listOf(restored.path)) }
            .onFailure { postMessage(it.message) }
    }

    fun canRecycle(pane: Pane): Boolean {
        if (_state.value.isRemote(pane)) return false
        val ps = _state.value.pane(pane)
        return !ps.viaRoot && !RootPaths.needsRoot(File(ps.path), rootPath, write = true)
    }

    fun openBase64(pane: Pane, item: FileItem) = openBase64Items(pane, listOf(item))

    fun openBase64Selection(pane: Pane) = openBase64Items(pane, selectedItems(pane))

    private fun openBase64Items(pane: Pane, items: List<FileItem>) {
        val files = items.filter { !it.isDirectory && !RemoteUri.isRemote(it.path) && !Vault.isVault(it.path) }
        if (files.isEmpty()) {
            postMessage(tr(R.string.explorer_base64_none))
            return
        }
        viewModelScope.launch {
            val ps = _state.value.pane(pane)
            val entries = withContext(Dispatchers.IO) {
                files.mapNotNull { item ->
                    runCatching {
                        val dir = item.parentPath ?: ps.path
                        val access = access(dir, write = false, viaRoot = ps.viaRoot)
                        val text = access.openInput(access.file(item.path)).use { Base64Tool.encode(it.readBytes()) }
                        Base64Entry(item.name, item.path, dir, text, pane)
                    }.getOrNull()
                }
            }
            if (entries.isEmpty()) {
                postMessage(tr(R.string.explorer_base64_none))
            } else {
                _state.update { it.copy(base64 = Base64View(entries)) }
            }
        }
    }

    fun dismissBase64() = _state.update { it.copy(base64 = null) }

    fun saveBase64(entry: Base64Entry) = viewModelScope.launch {
        val ps = _state.value.pane(entry.pane)
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val access = access(entry.parentPath, write = true, viaRoot = ps.viaRoot)
                val parent = access.file(entry.parentPath)
                val target = FsUtil.uniqueSibling(
                    access.child(parent, Base64Tool.encodedName(entry.name)),
                    isDirectory = false,
                    access = access,
                )
                access.openOutput(target).use { it.write(entry.text.toByteArray(Charsets.US_ASCII)) }
                target
            }
        }
        result.onSuccess { target ->
            refreshAllRevealing(entry.parentPath, listOf(target.path))
            postMessage(tr(R.string.explorer_base64_saved, target.name))
        }.onFailure { postMessage(it.message) }
    }

    fun restoreBase64(pane: Pane, item: FileItem) = viewModelScope.launch {
        if (RemoteUri.isRemote(item.path)) return@launch postMessage(tr(R.string.explorer_not_on_storage))
        val dir = item.parentPath ?: return@launch
        val original = Base64Tool.originalName(item.name) ?: return@launch postMessage(tr(R.string.explorer_base64_invalid))
        val ps = _state.value.pane(pane)
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val access = access(dir, write = true, viaRoot = ps.viaRoot)
                val text = access.openInput(access.file(item.path)).use { it.readBytes().toString(Charsets.UTF_8) }
                val bytes = Base64Tool.decode(text)
                val target = access.child(access.file(dir), original)
                access.openOutput(target).use { it.write(bytes) }
                target
            }
        }
        result.onSuccess { target ->
            refreshAllRevealing(dir, listOf(target.path))
            postMessage(tr(R.string.explorer_base64_restored, target.name))
        }.onFailure { postMessage(tr(R.string.explorer_base64_invalid)) }
    }

    fun deleteSelection(pane: Pane, toRecycleBin: Boolean) {
        val items = selectedItems(pane)
        if (items.isEmpty()) return
        val ps = _state.value.pane(pane)
        if (RemoteUri.isRemote(ps.path)) {
            runTask(tr(R.string.explorer_task_deleting), { RemoteTransfers.delete(items, sessions) }, sound = UiSound.TRASH) {
                clearSelection(pane)
                refreshAll()
            }
            return
        }
        val useBin = toRecycleBin && canRecycle(pane)
        runTask(tr(if (useBin) R.string.explorer_task_to_bin else R.string.explorer_task_deleting), {
            if (useBin) recycleBin.moveToTrash(items) else FileOperations.delete(items, access(ps.path, write = true, viaRoot = ps.viaRoot))
        }, sound = UiSound.TRASH, cancellable = !useBin) {
            clearSelection(pane)
            refreshAll()
        }
    }

    fun copySelectionToClipboard(pane: Pane, move: Boolean) {
        val items = selectedItems(pane)
        if (items.isEmpty()) return
        val ps = _state.value.pane(pane)
        _state.update { it.copy(clipboard = ClipboardState(items, move, sourceDir = ps.path, viaRoot = ps.viaRoot)) }
        UiSounds.play(UiSound.POP)
        clearSelection(pane)
        postMessage(trPlural(if (move) R.plurals.explorer_clip_cut else R.plurals.explorer_clip_copied, items.size, items.size))
    }

    fun clearClipboard() = _state.update { it.copy(clipboard = null) }

    fun paste(pane: Pane) {
        if (_state.value.pane(pane).blocking) return notifyLoadingWait()
        val clip = _state.value.clipboard ?: return
        val dst = _state.value.pane(pane)
        val policy = conflictPolicy()
        if (policy != null || dst.path == clip.sourceDir) return pasteWith(pane, policy ?: Conflict.KEEP_BOTH)
        viewModelScope.launch {
            val conflicts = conflictsIn(dst, clip.items.map { it.name })
            if (conflicts.isEmpty()) {
                pasteWith(pane, Conflict.KEEP_BOTH)
            } else {
                UiSounds.play(UiSound.ATTENTION)
                _state.update { it.copy(transferPrompt = TransferPrompt(clip.move, clip.items.size, dst.path, conflicts, pastePane = pane)) }
            }
        }
    }

    private fun pasteWith(pane: Pane, conflict: Conflict) {
        if (_state.value.pane(pane).blocking) return notifyLoadingWait()
        val clip = _state.value.clipboard ?: return
        val dst = _state.value.pane(pane)
        val title = tr(if (clip.move) R.string.explorer_task_moving else R.string.explorer_task_copying)
        if (RemoteUri.isRemote(clip.sourceDir) || RemoteUri.isRemote(dst.path)) {
            runTask(title, {
                RemoteTransfers.transfer(clip.items, Place.of(dst.path), clip.move, conflict, sessions, transferTemp())
            }, sound = UiSound.LAND, cancellable = !clip.move) { done ->
                _state.update { it.copy(clipboard = null) }
                refreshAllRevealing(dst.path, done.created)
            }
            return
        }
        runTask(title, {
            val from = access(clip.sourceDir, write = clip.move, viaRoot = clip.viaRoot)
            val to = access(dst.path, write = true, viaRoot = dst.viaRoot)
            if (clip.move) {
                FileOperations.move(clip.items, dst.path, conflict, from = from, to = to)
            } else {
                FileOperations.copy(clip.items, dst.path, conflict, from = from, to = to, keepTime = keepTime)
            }
        }, sound = UiSound.LAND, cancellable = !clip.move) { done ->
            _state.update { it.copy(clipboard = null) }
            refreshAllRevealing(dst.path, done.created)
        }
    }

    fun beginTransfer(move: Boolean) {
        val s = _state.value
        val items = selectedItems(s.active)
        if (items.isEmpty()) return
        val target = transferTargetFor(s.active, s)
        if (s.pane(target).blocking) return notifyLoadingWait()
        val dst = s.pane(target)
        conflictPolicy()?.let { return transferToOther(move, it) }
        viewModelScope.launch {
            val conflicts = conflictsIn(dst, items.map { it.name })
            if (conflicts.isEmpty()) {
                transferToOther(move, Conflict.KEEP_BOTH)
            } else {
                UiSounds.play(UiSound.ATTENTION)
                _state.update { it.copy(transferPrompt = TransferPrompt(move, items.size, dst.path, conflicts)) }
            }
        }
    }

    fun beginTransferTo(move: Boolean, target: Pane) {
        val s = _state.value
        val items = selectedItems(s.active)
        if (items.isEmpty()) return
        if (s.pane(target).blocking) return notifyLoadingWait()
        val dst = s.pane(target)
        conflictPolicy()?.let { return transferToOther(move, it, target) }
        viewModelScope.launch {
            val conflicts = conflictsIn(dst, items.map { it.name })
            if (conflicts.isEmpty()) {
                transferToOther(move, Conflict.KEEP_BOTH, target)
            } else {
                UiSounds.play(UiSound.ATTENTION)
                _state.update { it.copy(transferPrompt = TransferPrompt(move, items.size, dst.path, conflicts, targetPane = target)) }
            }
        }
    }

    fun cancelTransfer() = _state.update { it.copy(transferPrompt = null) }

    fun confirmTransfer(conflict: Conflict) {
        val prompt = _state.value.transferPrompt ?: return
        _state.update { it.copy(transferPrompt = null) }
        prompt.drop?.let { return transferDropped(prompt.move, it, conflict) }
        val pane = prompt.pastePane
        if (pane != null) pasteWith(pane, conflict) else transferToOther(prompt.move, conflict, prompt.targetPane)
    }

    fun dropInto(fromPane: Pane, items: List<FileItem>, destination: String) {
        if (items.isEmpty()) return
        if (_state.value.visiblePanes.any { it != fromPane && _state.value.pane(it).path == destination && _state.value.pane(it).blocking }) {
            return
        }
        if (DropRules.verdict(items.map { it.path }, destination) != DropVerdict.MOVE) return
        val request = DropRequest(fromPane, items, destination)
        when (_state.value.settings.behavior.dropAction) {
            DropAction.ASK -> _state.update { it.copy(dropChoice = request) }
            DropAction.COPY -> performDrop(request, move = false)
            DropAction.MOVE -> performDrop(request, move = true)
        }
    }

    fun confirmDropChoice(move: Boolean) {
        val request = _state.value.dropChoice ?: return
        _state.update { it.copy(dropChoice = null) }
        performDrop(request, move)
    }

    fun cancelDropChoice() = _state.update { it.copy(dropChoice = null) }

    private fun performDrop(request: DropRequest, move: Boolean) {
        conflictPolicy()?.let { return transferDropped(move, request, it) }
        viewModelScope.launch {
            val viaRoot = viaRootFor(request.destination) || _state.value.pane(request.pane).viaRoot
            val conflicts = conflictsAt(request.destination, viaRoot, request.items.map { it.name })
            if (conflicts.isEmpty()) {
                transferDropped(move, request, Conflict.KEEP_BOTH)
            } else {
                UiSounds.play(UiSound.ATTENTION)
                _state.update {
                    it.copy(transferPrompt = TransferPrompt(move, request.items.size, request.destination, conflicts, drop = request))
                }
            }
        }
    }

    private fun transferDropped(move: Boolean, request: DropRequest, conflict: Conflict) {
        val fromPane = request.pane
        val items = request.items
        val destination = request.destination
        val src = _state.value.pane(fromPane)
        val sourceDir = items.first().parentPath ?: src.path
        val title = tr(if (move) R.string.explorer_task_moving else R.string.explorer_task_copying)
        if (RemoteUri.isRemote(sourceDir) || RemoteUri.isRemote(destination)) {
            runTask(title, {
                RemoteTransfers.transfer(items, Place.of(destination), move, conflict, sessions, transferTemp())
            }, sound = UiSound.LAND) { done ->
                clearSelection(fromPane)
                refreshAllRevealing(destination, done.created)
            }
            return
        }
        runTask(title, {
            val from = access(sourceDir, write = true, viaRoot = src.viaRoot)
            val to = access(destination, write = true, viaRoot = viaRootFor(destination) || src.viaRoot)
            if (move) {
                FileOperations.move(items, destination, conflict, from, to)
            } else {
                FileOperations.copy(items, destination, conflict, from, to, keepTime)
            }
        }, sound = UiSound.LAND) { done ->
            clearSelection(fromPane)
            refreshAllRevealing(destination, done.created)
            if (move && done.created.isNotEmpty()) {
                val name = File(destination).name.ifEmpty { destination }
                val count = done.created.size
                val message = if (count == 1) {
                    tr(R.string.explorer_moved_one, File(done.created.first()).name, name)
                } else {
                    trPlural(R.plurals.explorer_moved_many, count, count, name)
                }
                _state.update { it.copy(undo = MoveUndo(message, done.created, sourceDir, (it.undo?.seq ?: 0) + 1)) }
            }
        }
    }

    fun undoMove(undo: MoveUndo) {
        _state.update { it.copy(undo = null) }
        runTask(tr(R.string.explorer_task_moving), {
            val viaRoot = viaRootFor(undo.backTo)
            val firstDir = File(undo.moved.first()).parent ?: undo.backTo
            val from = access(firstDir, write = true, viaRoot = viaRoot)
            val to = access(undo.backTo, write = true, viaRoot = viaRoot)
            val items = undo.moved.map { FileOperations.itemOf(from.file(it), from) }
            FileOperations.move(items, undo.backTo, Conflict.KEEP_BOTH, from, to)
        }, sound = UiSound.LAND, cancellable = true) { done -> refreshAllRevealing(undo.backTo, done.created) }
    }

    fun consumeUndo(seq: Int) = _state.update { if (it.undo?.seq == seq) it.copy(undo = null) else it }

    fun transferToOther(move: Boolean, conflict: Conflict = Conflict.KEEP_BOTH, target: Pane? = null) {
        val s = _state.value
        val fromPane = s.active
        val items = selectedItems(fromPane)
        if (items.isEmpty()) return
        val targetPane = target ?: transferTargetFor(fromPane, s)
        if (s.pane(targetPane).blocking) return notifyLoadingWait()
        val src = s.pane(fromPane)
        val dst = s.pane(targetPane)
        val title = tr(if (move) R.string.explorer_task_moving else R.string.explorer_task_copying)
        if (RemoteUri.isRemote(src.path) || RemoteUri.isRemote(dst.path)) {
            runTask(title, {
                RemoteTransfers.transfer(items, Place.of(dst.path), move, conflict, sessions, transferTemp())
            }, sound = UiSound.LAND) { done ->
                clearSelection(fromPane)
                refreshAllRevealing(dst.path, done.created)
            }
            return
        }
        runTask(title, {
            val from = access(src.path, write = move, viaRoot = src.viaRoot)
            val to = access(dst.path, write = true, viaRoot = dst.viaRoot)
            if (move) {
                FileOperations.move(items, dst.path, conflict, from, to)
            } else {
                FileOperations.copy(items, dst.path, conflict, from, to, keepTime)
            }
        }, sound = UiSound.LAND) { done ->
            clearSelection(fromPane)
            refreshAllRevealing(dst.path, done.created)
        }
    }

    fun extractArchive(pane: Pane, item: FileItem, password: CharArray? = null, remember: Boolean? = null) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        val destParent = ps.path
        val stored = if (password == null) PasswordStore.get(item.path)?.toCharArray() else null
        val effective = password ?: stored
        runTask(tr(R.string.explorer_task_extracting), {
            val from = access(item.parentPath ?: destParent, write = false, viaRoot = ps.viaRoot)
            val to = access(destParent, write = true, viaRoot = ps.viaRoot)
            val folder = to.child(to.file(destParent), ArchiveManager.extractionFolderName(item.name))
            val dest = FsUtil.uniqueSibling(folder, isDirectory = true, access = to)
            ArchiveManager.extract(item.path, dest.absolutePath, from, to, effective)
        }, onError = { e ->
            when (e) {
                is PasswordRequiredException -> true.also {
                    PasswordStore.forget(item.path)
                    askPassword(pane, item, PasswordPurpose.EXTRACT, wrong = false)
                }
                is WrongPasswordException -> true.also {
                    PasswordStore.forget(item.path)
                    askPassword(pane, item, PasswordPurpose.EXTRACT, wrong = true)
                }
                else -> false
            }
        }, onFinally = { password?.fill('\u0000'); stored?.fill('\u0000') }, sound = UiSound.LAND) { done ->
            when (remember) {
                true -> effective?.let { pw -> PasswordStore.remember(item.path, String(pw)) }
                false -> PasswordStore.forget(item.path)
                null -> Unit
            }
            refreshAllRevealing(destParent, done.created)
        }
    }

    fun createArchive(pane: Pane, items: List<FileItem>, name: String, options: ArchiveOptions, independent: Boolean) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        if (items.isEmpty()) return
        val ps = _state.value.pane(pane)
        val fileName = options.format.fileName(name)
        if (!independent) {
            FileOperations.validateName(fileName)?.let {
                postMessage(it)
                return
            }
        }
        runTask(tr(R.string.explorer_task_compressing), {
            val from = access(ps.path, write = false, viaRoot = ps.viaRoot)
            val to = access(ps.path, write = true, viaRoot = ps.viaRoot)
            if (independent) {
                ArchiveCreator.createEach(items, ps.path, options, from, to)
            } else {
                val dest = FsUtil.uniqueSibling(to.child(to.file(ps.path), fileName), isDirectory = false, access = to)
                ArchiveCreator.create(items, dest.absolutePath, options, from, to)
            }
        }, onFinally = { options.password?.fill('\u0000') }, sound = UiSound.SUCCESS) { done ->
            clearSelection(pane)
            refreshAllRevealing(ps.path, done.created)
        }
    }

    fun signApk(item: FileItem, request: dev.cluvex.strata.feature.apk.SignRequest, originalDir: String? = null, originalName: String? = null) {
        if (RemoteUri.isRemote(item.path)) return notOnStorage()
        val dir = originalDir ?: item.parentPath ?: return
        val keyStep = tr(
            when (request) {
                is dev.cluvex.strata.feature.apk.SignRequest.Quick -> R.string.explorer_step_default_key
                is dev.cluvex.strata.feature.apk.SignRequest.SavedKey -> R.string.explorer_step_saved_key
                is dev.cluvex.strata.feature.apk.SignRequest.NewKey -> R.string.explorer_step_new_key
                is dev.cluvex.strata.feature.apk.SignRequest.ExistingKeystore -> R.string.explorer_step_keystore
            },
        )
        var keptMessage: String? = null
        if (_state.value.build?.finished == false) return
        viewModelScope.launch {
            try {
                val result = dev.cluvex.strata.feature.build.runBuild(
                    tr(R.string.explorer_signing_title),
                    item.name,
                    listOf(keyStep, ApkSigning.STEP_SIGN, ApkSigning.STEP_VERIFY),
                    publish = { run -> _state.update { it.copy(build = run) } },
                    summary = { out: File -> tr(R.string.explorer_signed_as, out.name) },
                ) { log ->
                    log.step(keyStep)
                    val key: SigningKey = when (request) {
                        is dev.cluvex.strata.feature.apk.SignRequest.Quick -> defaultSigningKey()
                        is dev.cluvex.strata.feature.apk.SignRequest.SavedKey ->
                            SavedKeys(File(getApplication<Application>().filesDir, "keystores")).load(request.id)
                        is dev.cluvex.strata.feature.apk.SignRequest.NewKey -> {
                            val key = KeyStoreFactory.generateKey(request.identity)
                            SavedKeys(File(getApplication<Application>().filesDir, "keystores")).save(request.alias, key)
                            log.info(tr(R.string.explorer_kept_as, request.alias))
                            keptMessage = tr(R.string.explorer_signed_kept)
                            if (request.jksCopy) {
                                val jks = FsUtil.uniqueSibling(File(dir, "\${request.alias}.jks"), isDirectory = false)
                                jks.writeBytes(KeystoreFile.export(KeystoreFormat.JKS, listOf(request.alias to key), request.storePassword, request.keyPassword))
                                log.info(tr(R.string.explorer_saved_file, jks.name))
                                keptMessage = tr(R.string.explorer_signed_kept_jks, jks.name)
                            }
                            key
                        }
                        is dev.cluvex.strata.feature.apk.SignRequest.ExistingKeystore -> KeyStoreFactory.load(request.spec)
                    }
                    key.certificates.firstOrNull()?.let { log.info(it.subjectX500Principal.name) }
                    val out = withContext(Dispatchers.IO) {
                        val access = if (rootEnabled) RootManager.access()
                            else if (shizukuEnabled && ShizukuManager.isReady) ShizukuManager.access()
                            else null
                        val input = if (File(item.path).canRead()) File(item.path)
                            else access?.materialize(File(item.path), File(getApplication<Application>().cacheDir, "sign"))
                                ?: File(item.path)
                        val inputIsTemp = input.absolutePath != item.path
                        val baseName = signedApkName(originalName ?: item.name)
                        val dirWritable = File(dir).canWrite()
                        val out: File
                        if (access == null) {
                            val outDir = if (dirWritable) File(dir) else File(getApplication<Application>().cacheDir, "sign").apply { mkdirs() }
                            out = FsUtil.uniqueSibling(File(outDir, baseName), isDirectory = false)
                            ApkSigning.sign(input, out, key, request.options, log = log)
                        } else if (dirWritable) {
                            out = FsUtil.uniqueSibling(File(dir, baseName), isDirectory = false)
                            ApkSigning.sign(input, out, key, request.options, log = log)
                        } else {
                            out = FsUtil.uniqueSibling(access.child(access.file(dir), baseName), isDirectory = false, access = access)
                            val tmp = File(getApplication<Application>().cacheDir, "sign").apply { mkdirs() }
                                .let { File(it, "sign-${System.nanoTime()}.apk") }
                            try {
                                ApkSigning.sign(input, tmp, key, request.options, log = log)
                                access.openOutput(out).use { o -> tmp.inputStream().use { it.copyTo(o) } }
                            } finally {
                                tmp.delete()
                            }
                        }
                        if (inputIsTemp) runCatching { input.delete() }
                        return@withContext out
                    }
                    out
                }
                result.onSuccess { out ->
                    keptMessage?.let { postMessage(it) }
                    refreshAllRevealing(dir, listOf(out.absolutePath))
                }
            } finally {
                request.wipe()
            }
        }
    }

    suspend fun openInput(item: FileItem): InputStream {
        val dir = item.parentPath ?: throw IOException(tr(R.string.explorer_no_folder))
        val access = access(dir, write = false, viaRoot = viaRootFor(dir))
        return withContext(Dispatchers.IO) { access.openInput(access.file(item.path)) }
    }

    fun savePluginResult(item: FileItem, result: File, name: String?, replace: Boolean, onFinally: () -> Unit) {
        val dir = item.parentPath ?: return onFinally()
        runTask(tr(R.string.explorer_task_saving), {
            flow {
                emit(OpProgress.Running(item.name, 0, 1, 0, 1))
                val access = access(dir, write = true, viaRoot = viaRootFor(dir))
                val out = PluginFiles.save(result, access.file(item.path), name, replace, access)
                emit(OpProgress.Finished(1, emptyList(), created = listOf(out.absolutePath)))
            }
        }, onFinally = onFinally, sound = UiSound.SUCCESS) { done ->
            postMessage(if (replace) tr(R.string.explorer_replaced, item.name) else tr(R.string.explorer_saved_as, File(done.created.first()).name))
            refreshAllRevealing(dir, done.created)
        }
    }

    private fun signedApkName(name: String): String = when {
        name.endsWith(".apk.1", ignoreCase = true) -> name.dropLast(6) + "-signed.apk"
        name.endsWith(".apk", ignoreCase = true) -> name.dropLast(4) + "-signed.apk"
        else -> "$name-signed.apk"
    }

    private fun defaultSigningKey(): SigningKey = SigningKeys.default(getApplication<Application>().filesDir)

    fun dismissPasswordPrompt() = _state.update { it.copy(passwordPrompt = null) }

    fun submitPassword(password: CharArray, remember: Boolean) {
        val prompt = _state.value.passwordPrompt ?: return
        dismissPasswordPrompt()
        when (prompt.purpose) {
            PasswordPurpose.EXTRACT -> extractArchive(prompt.pane, prompt.item, password, remember)
            PasswordPurpose.DECRYPT -> decryptFile(prompt.pane, prompt.item, password)
        }
    }

    private fun askPassword(pane: Pane, item: FileItem, purpose: PasswordPurpose, wrong: Boolean) =
        _state.update { it.copy(passwordPrompt = PasswordPrompt(pane, item, purpose, wrong)) }

    fun encryptFile(pane: Pane, item: FileItem, password: CharArray) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return
        runTask(tr(R.string.explorer_task_encrypting), {
            val from = access(dir, write = false, viaRoot = ps.viaRoot)
            val to = access(dir, write = true, viaRoot = ps.viaRoot)
            val out = FsUtil.uniqueSibling(to.child(to.file(dir), FileCipher.encryptedName(item.name)), isDirectory = false, access = to)
            FileCipher.encrypt(item.path, out.absolutePath, password, from, to)
        }, onFinally = { password.fill('\u0000') }, sound = UiSound.LOCK) { done -> refreshAllRevealing(dir, done.created) }
    }

    fun decryptFile(pane: Pane, item: FileItem, password: CharArray) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return
        runTask(tr(R.string.explorer_task_decrypting), {
            val from = access(dir, write = false, viaRoot = ps.viaRoot)
            val to = access(dir, write = true, viaRoot = ps.viaRoot)
            val out = FsUtil.uniqueSibling(to.child(to.file(dir), FileCipher.decryptedName(item.name)), isDirectory = false, access = to)
            FileCipher.decrypt(item.path, out.absolutePath, password, from, to)
        }, onError = { e ->
            (e is IncorrectPasswordException).also { wrong -> if (wrong) askPassword(pane, item, PasswordPurpose.DECRYPT, wrong = true) }
        }, onFinally = { password.fill('\u0000') }, sound = UiSound.UNLOCK) { done -> refreshAllRevealing(dir, done.created) }
    }

    fun splitFile(pane: Pane, item: FileItem, method: SplitMethod, pattern: String) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        val dir = item.parentPath ?: return
        runTask(tr(R.string.explorer_task_splitting), {
            val from = access(dir, write = false, viaRoot = ps.viaRoot)
            val to = access(dir, write = true, viaRoot = ps.viaRoot)
            FileSplitter.split(item.path, dir, method, pattern, from, to)
        }, sound = UiSound.SUCCESS) { done -> refreshAllRevealing(dir, done.created) }
    }

    fun mergeFiles(pane: Pane, parts: List<FileItem>, outputName: String, pdf: Boolean = false) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        FileOperations.validateName(outputName)?.let {
            postMessage(it)
            return
        }
        val ps = _state.value.pane(pane)
        runTask(tr(R.string.explorer_task_merging), {
            val from = access(ps.path, write = false, viaRoot = ps.viaRoot)
            val to = access(ps.path, write = true, viaRoot = ps.viaRoot)
            val output = to.child(to.file(ps.path), outputName).absolutePath
            if (pdf) PdfMerger.merge(parts.map { it.path }, output, from, to) else FileSplitter.merge(parts.map { it.path }, output, from, to)
        }, sound = UiSound.SUCCESS) { done ->
            clearSelection(pane)
            refreshAllRevealing(ps.path, done.created)
        }
    }

    suspend fun hasSmali(pane: Pane, folder: FileItem): Boolean {
        if (!folder.isDirectory || _state.value.isRemote(pane)) return false
        val ps = _state.value.pane(pane)
        return withContext(Dispatchers.IO) {
            runCatching {
                val from = access(ps.path, write = false, viaRoot = ps.viaRoot)
                DexConvert.containsSmali(from.file(folder.path), from)
            }.getOrDefault(false)
        }
    }

    fun smaliToDex(pane: Pane, folder: FileItem) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        build(tr(R.string.model_smali_to_dex), folder.name, listOf(DexConvert.STEP_COLLECT), pane, ps.path) { log ->
            val from = access(ps.path, write = false, viaRoot = ps.viaRoot)
            val to = access(ps.path, write = true, viaRoot = ps.viaRoot)
            DexConvert.smaliToDex(folder.path, from, to, log)
        }
    }

    fun jarToDex(pane: Pane, jar: FileItem) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        val ps = _state.value.pane(pane)
        build(tr(R.string.model_jar_to_dex), jar.name, listOf(DexConvert.STEP_READ_JAR, DexConvert.STEP_D8), pane, ps.path) { log ->
            val from = access(ps.path, write = false, viaRoot = ps.viaRoot)
            val to = access(ps.path, write = true, viaRoot = ps.viaRoot)
            DexConvert.jarToDex(jar.path, from, to, log = log)
        }
    }

    private fun build(title: String, subject: String, plan: List<String>, pane: Pane?, dir: String, onDone: (File) -> Unit = {}, work: suspend (dev.cluvex.strata.core.build.BuildListener) -> File) {
        if (_state.value.build?.finished == false) return
        viewModelScope.launch {
            val result = dev.cluvex.strata.feature.build.runBuild(
                title,
                subject,
                plan,
                publish = { run -> _state.update { it.copy(build = run) } },
                summary = { out: File -> tr(R.string.explorer_wrote, out.name) },
                work = work,
            )
            result.onSuccess { out ->
                pane?.let { clearSelection(it) }
                refreshAllRevealing(dir, listOf(out.absolutePath))
                onDone(out)
            }.onFailure { refreshAll() }
        }
    }

    fun closeBuild() = _state.update { it.copy(build = null) }

    fun createLinks(pane: Pane, destDir: String, requests: List<LinkRequest>) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        if (requests.isEmpty()) return
        val dest = destDir.trim().let { if (it.length > 1) it.trimEnd('/') else it }
        runTask(tr(R.string.explorer_task_linking), {
            FileOperations.createLinks(dest, requests, access(dest, write = true, viaRoot = viaRootFor(dest)), keepBoth = true)
        }, sound = UiSound.SUCCESS) { done ->
            clearSelection(pane)
            refreshAllRevealing(dest, done.created)
        }
    }

    suspend fun previewRename(pane: Pane, items: List<FileItem>, rule: RenameRule, order: RenameOrder, descending: Boolean): RenamePlan {
        val existing = _state.value.pane(pane).items.map { it.name }
        return withContext(Dispatchers.IO) {
            BatchRename.plan(BatchRename.ordered(items, order, descending), rule, existing, renameInfo)
        }
    }

    fun applyRename(pane: Pane, plan: RenamePlan, rule: RenameRule) {
        if (_state.value.isRemote(pane)) return notOnStorage()
        if (!plan.canApply) return
        val ps = _state.value.pane(pane)
        viewModelScope.launch { settingsRepo.pushRenameHistory(rule) }
        runTask(tr(R.string.explorer_task_renaming), { BatchRename.apply(plan, access(ps.path, write = true, viaRoot = ps.viaRoot)) }, sound = UiSound.SUCCESS) { done ->
            clearSelection(pane)
            refreshAllRevealing(ps.path, done.created)
        }
    }

    fun addBookmarks(paths: List<String>) = viewModelScope.launch {
        var added = 0
        bookmarkRepo.edit { list -> Bookmarks.add(list, paths).also { added = it.second }.first }
        postMessage(
            when (added) {
                0 -> tr(R.string.explorer_bookmark_exists)
                1 -> tr(R.string.explorer_bookmark_added)
                else -> trPlural(R.plurals.explorer_bookmarks_added, added, added)
            },
        )
    }

    fun addSelectionToBookmarks(pane: Pane) {
        val paths = selectedItems(pane).map { it.path }
        if (paths.isEmpty()) return
        addBookmarks(paths)
        clearSelection(pane)
    }

    fun updateBookmark(path: String, edited: Bookmark) = viewModelScope.launch {
        var error: String? = null
        bookmarkRepo.edit { list -> Bookmarks.update(list, path, edited).getOrElse { e -> error = e.message; list } }
        postMessage(error)
    }

    fun removeBookmark(path: String) = viewModelScope.launch { bookmarkRepo.edit { Bookmarks.remove(it, listOf(path)) } }

    fun moveBookmark(path: String, offset: Int) = viewModelScope.launch { bookmarkRepo.edit { Bookmarks.move(it, path, offset) } }

    fun deleteBookmarkGroup(group: String) = viewModelScope.launch { bookmarkRepo.edit { Bookmarks.deleteGroup(it, group) } }

    fun renameBookmarkGroup(from: String, to: String) = viewModelScope.launch { bookmarkRepo.edit { Bookmarks.renameGroup(it, from, to) } }

    fun addTreeBookmark(uri: Uri) = viewModelScope.launch {
        val app = getApplication<Application>()
        val bookmark = runCatching { withContext(Dispatchers.IO) { BookmarkTrees.bookmarkFor(app, uri) } }.getOrNull() ?: return@launch
        var added = false
        bookmarkRepo.edit { list ->
            if (list.any { it.path == bookmark.path }) {
                list
            } else {
                added = true
                list + bookmark
            }
        }
        postMessage(tr(if (added) R.string.explorer_bookmark_added else R.string.explorer_bookmark_exists))
    }

    fun addFileBookmark(uri: Uri) = viewModelScope.launch {
        val app = getApplication<Application>()
        BookmarkTrees.takePermission(app, uri)
        val name = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
        }
        val path = uri.toString()
        var added = false
        bookmarkRepo.edit { list ->
            if (list.any { it.path == path }) {
                list
            } else {
                added = true
                list + Bookmark(name = name, path = path, fileUri = path)
            }
        }
        postMessage(tr(if (added) R.string.explorer_bookmark_added else R.string.explorer_bookmark_exists))
    }

    fun reauthorizeBookmark(bookmark: Bookmark, uri: Uri) = viewModelScope.launch {
        val app = getApplication<Application>()
        val updated = runCatching { withContext(Dispatchers.IO) { BookmarkTrees.bookmarkFor(app, uri, bookmark) } }.getOrNull() ?: return@launch
        bookmarkRepo.edit { list -> Bookmarks.update(list, bookmark.path, updated).getOrElse { list } }
        openBookmark(_state.value.active, updated)
    }

    fun openBookmark(pane: Pane, bookmark: Bookmark) = viewModelScope.launch {
        setActive(pane)
        if (BookmarkTrees.isFile(bookmark)) {
            val app = getApplication<Application>()
            val uri = Uri.parse(bookmark.fileUri)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, app.contentResolver.getType(uri) ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { app.startActivity(intent) }.isFailure) {
                postMessage(tr(R.string.explorer_bookmark_missing, bookmark.name, bookmark.path))
            }
            return@launch
        }
        if (BookmarkTrees.isTree(bookmark)) {
            val app = getApplication<Application>()
            val treeUri = bookmark.treeUri
            if (!BookmarkTrees.isAuthorized(app, treeUri)) {
                postMessage(tr(R.string.explorer_bookmark_needs_auth))
                return@launch
            }
            val accessible = withContext(Dispatchers.IO) { BookmarkTrees.canAccess(app, treeUri) }
            if (!accessible) {
                val provider = withContext(Dispatchers.IO) { BookmarkTrees.providerApp(app, treeUri) }
                if (provider != null) {
                    _state.update { it.copy(treeProviderPrompt = TreeProviderPrompt(provider.label, provider.packageName, provider.launchable)) }
                    return@launch
                }
                postMessage(tr(R.string.explorer_bookmark_missing, bookmark.name, bookmark.path))
                return@launch
            }
            val updated = runCatching { withContext(Dispatchers.IO) { BookmarkTrees.bookmarkFor(app, Uri.parse(treeUri), bookmark) } }.getOrNull()
            if (updated == null) {
                postMessage(tr(R.string.explorer_bookmark_missing, bookmark.name, bookmark.path))
                return@launch
            }
            if (updated != bookmark) {
                bookmarkRepo.edit { list -> Bookmarks.update(list, bookmark.path, updated).getOrElse { list } }
            }
            navigate(pane, updated.path, immediateLoading = true)
            return@launch
        }
        val path = bookmark.path
        if (RemoteUri.isRemote(path)) {
            navigate(pane, path, immediateLoading = true)
            return@launch
        }
        when (kindOf(path)) {
            PathKind.FOLDER -> navigate(pane, path, immediateLoading = true)
            PathKind.FILE -> navigate(pane, File(path).parent ?: "/", reveal = listOf(path), immediateLoading = true)
            PathKind.MISSING -> postMessage(tr(R.string.explorer_bookmark_missing, bookmark.name, bookmark.path))
        }
    }

    fun dismissTreeProviderPrompt() = _state.update { it.copy(treeProviderPrompt = null) }

    fun showInFolder(pane: Pane, folder: String, reveal: String? = null) {
        setActive(pane)
        navigate(pane, folder, reveal = listOfNotNull(reveal))
    }

    fun locateIncoming(uri: Uri) = viewModelScope.launch {
        val app = getApplication<Application>()
        val pane = _state.value.active
        if (shizukuEnabled && !ShizukuManager.isReady) {
            withTimeoutOrNull(2_000) { ShizukuManager.state.first { it != ShizukuManager.Status.NOT_RUNNING } }
        }
        val privileged = if (rootEnabled || shizukuEnabled) privilegedAccess() else null
        val path = withContext(Dispatchers.IO) {
            IncomingFiles.locate(app, uri) { File(it).exists() || privileged?.file(it)?.exists() == true }
        }
        val kind = if (path == null) PathKind.MISSING else kindOf(path)
        when {
            path != null && kind == PathKind.FILE -> showInFolder(pane, File(path).parent ?: "/", path)
            path != null && kind == PathKind.FOLDER -> showInFolder(pane, path)
            else -> {
                val name = withContext(Dispatchers.IO) { IncomingPaths.safeName(IncomingFiles.displayName(app, uri)) }
                val issue = when {
                    path == null -> IncomingIssue.HIDDEN
                    isInRestrictedAndroidDir(path) -> if (privileged != null) IncomingIssue.UNREACHABLE else IncomingIssue.PROTECTED
                    rootEnabled && RootManager.access() != null -> IncomingIssue.UNREACHABLE
                    else -> IncomingIssue.PRIVATE
                }
                _state.update { it.copy(incoming = IncomingCopy(uri.toString(), name, (it.incoming?.seq ?: 0) + 1, path, issue)) }
            }
        }
    }

    fun grantIncomingAccess(copy: IncomingCopy, shizuku: Boolean) = viewModelScope.launch {
        consumeIncoming(copy.seq)
        val granted = if (shizuku) ShizukuManager.ensurePermission() else RootManager.request()
        if (!granted) return@launch postMessage(tr(R.string.explorer_incoming_denied))
        if (shizuku) settingsRepo.setShizukuAccess(true) else settingsRepo.setRootAccess(true)
        withTimeoutOrNull(2_000) { _state.first { if (shizuku) it.settings.shizukuAccess else it.settings.rootAccess } }
        locateIncoming(Uri.parse(copy.uri))
    }

    fun consumeIncoming(seq: Int) = _state.update { if (it.incoming?.seq == seq) it.copy(incoming = null) else it }

    fun saveIncomingCopy(copy: IncomingCopy) {
        consumeIncoming(copy.seq)
        val app = getApplication<Application>()
        val uri = Uri.parse(copy.uri)
        val dir = File(rootPath, Environment.DIRECTORY_DOWNLOADS).path
        runTask(tr(R.string.explorer_task_saving), work = {
            flow {
                val to = access(dir, write = true, viaRoot = false)
                val target = FsUtil.uniqueSibling(to.child(to.file(dir), copy.name), false, to)
                val total = IncomingFiles.size(app, uri)
                val input = app.contentResolver.openInputStream(uri) ?: throw IOException(tr(R.string.explorer_incoming_unreadable))
                try {
                    input.use { i ->
                        to.openOutput(target).use { o ->
                            val buffer = ByteArray(256 * 1024)
                            var done = 0L
                            var shown = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = i.read(buffer)
                                if (n < 0) break
                                o.write(buffer, 0, n)
                                done += n
                                val now = System.nanoTime()
                                if (now - shown > 100_000_000L) {
                                    shown = now
                                    emit(OpProgress.Running(copy.name, done, total, 0, if (total > 0) 1 else 0))
                                }
                            }
                        }
                    }
                } catch (e: Throwable) {
                    runCatching { target.delete() }
                    throw e
                }
                emit(OpProgress.Finished(okCount = 1, failed = emptyList(), created = listOf(target.path)))
            }.flowOn(Dispatchers.IO)
        }, sound = UiSound.LAND) { done ->
            done.created.firstOrNull()?.let { showInFolder(_state.value.active, dir, it) }
        }
    }

    private enum class PathKind { FOLDER, FILE, MISSING }

    private suspend fun kindOf(path: String): PathKind = withContext(Dispatchers.IO) {
        val f = File(path)
        when {
            f.isDirectory -> PathKind.FOLDER
            f.exists() -> PathKind.FILE
            else -> {
                val root = privilegedAccess(prompt = false)?.file(path)
                when {
                    root?.isDirectory == true -> PathKind.FOLDER
                    root?.exists() == true -> PathKind.FILE
                    runCatching { lister.list(path, privilegedAvailable) }.isSuccess -> PathKind.FOLDER
                    else -> PathKind.MISSING
                }
            }
        }
    }

    fun swapPanes() {
        val snapshot = _state.value
        val target = if (snapshot.mode == PaneMode.TRIPLE) Pane.CENTER else snapshot.active.counterpart
        if (snapshot.pane(target).blocking) return notifyLoadingWait()
        _state.update { s ->
            if (s.mode == PaneMode.TRIPLE) {
                when (s.active) {
                    Pane.CENTER -> s
                    Pane.LEFT -> s.copy(
                        left = s.middle.copy(direction = NavDirection.NONE),
                        middle = s.left.copy(direction = NavDirection.NONE),
                        active = Pane.CENTER,
                    )
                    Pane.RIGHT -> s.copy(
                        right = s.middle.copy(direction = NavDirection.NONE),
                        middle = s.right.copy(direction = NavDirection.NONE),
                        active = Pane.CENTER,
                    )
                }
            } else {
                s.copy(
                    left = s.right.copy(direction = NavDirection.NONE),
                    right = s.left.copy(direction = NavDirection.NONE),
                    active = if (s.active == Pane.LEFT) Pane.RIGHT else Pane.LEFT,
                )
            }
        }
    }

    private fun transferTargetFor(from: Pane, state: ExplorerUiState): Pane =
        if (state.mode == PaneMode.TRIPLE && from != Pane.CENTER) Pane.CENTER else from.counterpart

    fun notifyLoadingWait() {
        postMessage(tr(R.string.explorer_loading_wait))
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private suspend fun access(dir: String, write: Boolean, viaRoot: Boolean): FileAccess {
        val needsPrivileged = viaRoot || withContext(Dispatchers.IO) { RootPaths.needsRoot(File(dir), rootPath, write) }
        if (!needsPrivileged) return LocalFileAccess
        return privilegedAccess() ?: LocalFileAccess
    }

    private fun viaRootFor(dir: String): Boolean =
        Pane.entries.map { _state.value.pane(it) }.firstOrNull { it.path.trimEnd('/') == dir.trimEnd('/') }?.viaRoot ?: false

    fun revealCreated(dir: String, path: String) = refreshAllRevealing(dir, listOf(path))

    private fun refreshAllRevealing(dir: String, paths: Collection<String>) {
        val target = dir.trimEnd('/')
        for (p in Pane.entries) {
            val showing = _state.value.pane(p).path.trimEnd('/') == target
            refresh(p, reveal = if (showing) paths else emptyList())
        }
    }

    private fun updateTask(id: Long, transform: (TaskState) -> TaskState) {
        _state.update { s -> s.copy(tasks = s.tasks.map { if (it.id == id) transform(it) else it }) }
    }

    private fun removeTask(id: Long) {
        _state.update { s -> s.copy(tasks = s.tasks.filterNot { it.id == id }) }
    }

    private fun showNotificationFor(task: TaskState) {
        TaskNotifier.show(
            getApplication(),
            task.id,
            task.title,
            task.detail,
            task.indeterminate,
            task.fraction,
            task.cancellable,
        )
    }

    private fun runTask(
        title: String,
        work: suspend () -> Flow<OpProgress>,
        onError: (Exception) -> Boolean = { false },
        onFinally: () -> Unit = {},
        sound: UiSound? = null,
        cancellable: Boolean = true,
        onDone: (OpProgress.Finished) -> Unit,
    ) {
        val id = nextTaskId++
        _state.update { it.copy(tasks = it.tasks + TaskState(title = title, indeterminate = true, id = id, cancellable = cancellable)) }
        val job = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { work() }.collect { p ->
                    when (p) {
                        is OpProgress.Running -> {
                            val current = _state.value.tasks.firstOrNull { it.id == id } ?: return@collect
                            if (current.cancelling) return@collect
                            val next = taskState(title, p, id, cancellable).copy(visible = current.visible, notified = current.notified)
                            updateTask(id) { next }
                            if (next.notified) showNotificationFor(next)
                        }
                        is OpProgress.Finished -> {
                            removeTask(id)
                            TaskNotifier.clear(getApplication(), id)
                            if (sound == null) {
                                UiSounds.forTask(title, failed = p.failed.isNotEmpty(), okCount = p.okCount)
                            } else if (p.failed.isNotEmpty()) {
                                UiSounds.play(UiSound.ERROR)
                            } else if (p.okCount > 0) {
                                UiSounds.play(sound)
                            }
                            val parts = buildList {
                                if (p.failed.isNotEmpty()) add(tr(R.string.explorer_task_failed, p.failed.size, p.failed.first()))
                                if (p.skipped.isNotEmpty()) add(tr(R.string.explorer_task_skipped, p.skipped.size))
                            }
                            if (parts.isNotEmpty()) postMessage(parts.joinToString(separator()))
                            onDone(p)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!onError(e)) {
                    UiSounds.play(UiSound.ERROR)
                    postMessage(tr(R.string.explorer_task_error, title, e.message ?: e.javaClass.simpleName))
                }
                refreshAll()
            } finally {
                val finishedTask = _state.value.tasks.firstOrNull { it.id == id }
                removeTask(id)
                TaskNotifier.clear(getApplication(), id)
                taskJobs.remove(id)
                if (finishedTask?.cancelling == true) postMessage(tr(R.string.explorer_task_cancelled))
                onFinally()
            }
        }
        taskJobs[id] = job
    }

    fun hideTask(id: Long, notify: Boolean = true) {
        val task = _state.value.tasks.firstOrNull { it.id == id } ?: return
        val notified = task.notified || notify
        updateTask(id) { it.copy(visible = false, notified = notified) }
        if (notified) showNotificationFor(task.copy(visible = false, notified = true))
    }

    fun hideVisibleTasks(notify: Boolean = false) {
        _state.value.tasks.filter { it.visible }.forEach { hideTask(it.id, notify) }
    }

    fun showTask(id: Long) {
        TaskNotifier.clear(getApplication(), id)
        _state.update { s ->
            s.copy(
                tasks = s.tasks.map {
                    if (it.id == id) it.copy(visible = true, notified = false) else it.copy(visible = false)
                },
            )
        }
    }

    fun refreshTaskNotifications() {
        _state.value.tasks.filter { it.notified }.forEach { showNotificationFor(it) }
    }

    fun cancelTask(id: Long): Boolean {
        val task = _state.value.tasks.firstOrNull { it.id == id } ?: return false
        if (!task.cancellable || task.cancelling) return false
        updateTask(id) {
            it.copy(
                title = tr(R.string.explorer_task_cancelling),
                detail = "",
                indeterminate = true,
                cancellable = false,
                cancelling = true,
            )
        }
        val updated = _state.value.tasks.firstOrNull { it.id == id }
        if (updated?.notified == true) showNotificationFor(updated)
        taskJobs[id]?.cancel()
        return true
    }

    private suspend fun listRemote(uri: String): List<FileItem> = withContext(Dispatchers.IO) {
        val (id, path) = RemoteUri.parse(uri) ?: throw IOException(tr(R.string.explorer_not_network))
        sessions.use(id) { fs ->
            fs.list(path).map { e ->
                FileItem(e.name, RemoteUri.of(id, e.path), e.isDirectory, e.size, e.modified, e.name.startsWith("."), canRead = true, canWrite = true, isSymlink = e.isSymlink)
            }
        }
    }

    private fun remoteCreate(pane: Pane, name: String, folder: Boolean) = viewModelScope.launch {
        val dir = _state.value.pane(pane).path
        val clean = name.trim()
        if (clean.isEmpty() || '/' in clean) return@launch postMessage(tr(R.string.common_invalid_name))
        val target = RemoteUri.child(dir, clean)
        runCatching {
            withContext(Dispatchers.IO) {
                sessions.use(RemoteUri.id(dir)) { fs ->
                    val path = RemoteUri.path(target)
                    if (fs.stat(path) != null) throw IOException(tr(R.string.common_already_exists, clean))
                    if (folder) fs.mkdir(path) else fs.upload(ByteArray(0).inputStream(), path)
                }
            }
        }.onSuccess { refreshAllRevealing(dir, listOf(target)) }.onFailure { postMessage(it.message ?: tr(R.string.explorer_couldnt_create, clean)) }
    }

    private suspend fun remoteRename(item: FileItem, newName: String) {
        val dir = RemoteUri.parent(item.path) ?: return
        val clean = newName.trim()
        if (clean.isEmpty() || '/' in clean) return postMessage(tr(R.string.common_invalid_name))
        val target = RemoteUri.child(dir, clean)
        runCatching {
            withContext(Dispatchers.IO) {
                sessions.use(RemoteUri.id(dir)) { fs -> fs.rename(RemoteUri.path(item.path), RemoteUri.path(target)) }
            }
        }.onSuccess { refreshAllRevealing(dir, listOf(target)) }.onFailure { postMessage(it.message ?: tr(R.string.files_rename_failed)) }
    }

    fun openRemote(item: FileItem, onReady: (FileItem) -> Unit) {
        val (id, path) = RemoteUri.parse(item.path) ?: return
        viewModelScope.launch {
            val taskId = beginSimpleTask(tr(R.string.explorer_opening, item.name))
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val local = File(File(getApplication<Application>().cacheDir, "remote-panes/\$id"), path.removePrefix("/"))
                    local.parentFile?.mkdirs()
                    sessions.use(id) { fs -> local.outputStream().use { out -> fs.download(path, out) } }
                    remoteOpened[local.path] = RemoteOpened(item.path, local.lastModified(), local.length())
                    if (id == Vault.ID) Vault.store.trackOpened(local, path)
                    local
                }
            }
            endSimpleTask(taskId)
            result.onSuccess { onReady(FileItem.of(it)) }.onFailure { postMessage(tr(R.string.explorer_couldnt_open, item.name, it.message ?: it.javaClass.simpleName)) }
        }
    }

    fun checkRemoteEdits() {
        remoteOpened.keys.filter { !File(it).exists() }.forEach { remoteOpened.remove(it) }
        val edited = remoteOpened.filter { (copy, o) -> File(copy).let { it.exists() && (it.lastModified() != o.stamp || it.length() != o.length) } }
        _state.update { it.copy(remoteEdits = edited.map { (copy, o) -> RemoteEdit(copy, o.uri) }) }
    }

    fun uploadRemoteEdits() {
        val edits = _state.value.remoteEdits
        if (edits.isEmpty()) return
        _state.update { it.copy(remoteEdits = emptyList()) }
        viewModelScope.launch {
            val taskId = beginSimpleTask(tr(R.string.explorer_task_uploading))
            val failed = ArrayList<String>()
            withContext(Dispatchers.IO) {
                for (e in edits) {
                    val (id, path) = RemoteUri.parse(e.uri) ?: continue
                    runCatching { sessions.use(id) { fs -> File(e.copy).inputStream().use { fs.upload(it, path) } } }
                        .onSuccess {
                            File(e.copy).let { f ->
                                remoteOpened[e.copy] = RemoteOpened(e.uri, f.lastModified(), f.length())
                                if (id == Vault.ID) Vault.store.trackOpened(f, path)
                            }
                        }
                        .onFailure { failed += "\${RemoteUri.name(e.uri)}: \${it.message}" }
                }
            }
            endSimpleTask(taskId)
            postMessage(if (failed.isEmpty()) trPlural(R.plurals.explorer_uploaded, edits.size, edits.size) else tr(R.string.explorer_upload_failed, failed.first()))
            refreshAll()
        }
    }

    private fun beginSimpleTask(title: String): Long {
        val id = nextTaskId++
        _state.update { it.copy(tasks = it.tasks + TaskState(title = title, indeterminate = true, id = id, cancellable = false)) }
        return id
    }

    private fun endSimpleTask(id: Long) {
        removeTask(id)
        TaskNotifier.clear(getApplication(), id)
    }

    fun keepRemoteEdits() {
        _state.value.remoteEdits.forEach { e ->
            remoteOpened[e.copy]?.let { o -> File(e.copy).let { f -> remoteOpened[e.copy] = o.copy(stamp = f.lastModified(), length = f.length()) } }
        }
        _state.update { it.copy(remoteEdits = emptyList()) }
    }

    private fun askAboutStorage(pane: Pane, path: String, e: Exception): Boolean {
        val id = RemoteUri.parse(path)?.first ?: return false
        if (id == Vault.ID) {
            if (e !is VaultLockedException || !Vault.ready) return false
            _state.update { it.copy(storagePrompt = StoragePrompt.Vault(pane, path, Vault.connection(), setup = !Vault.store.exists)) }
            return true
        }
        val connection = _state.value.storages.firstOrNull { it.id == id } ?: return false
        val prompt = when {
            e is RemotePasswordNeededException -> StoragePrompt.Password(pane, path, connection)
            e is RemoteHostKeyChangedException && e.presented != null -> StoragePrompt.HostKey(pane, path, connection, e.presented)
            else -> return false
        }
        _state.update { it.copy(storagePrompt = prompt) }
        return true
    }

    fun unlockStorage(password: String) {
        val prompt = _state.value.storagePrompt as? StoragePrompt.Password ?: return
        _state.update { it.copy(storagePrompt = null) }
        viewModelScope.launch {
            sessions.unlock(prompt.connection.id, password)
            navigate(prompt.pane, prompt.path)
        }
    }

    fun trustStorageKey() {
        val prompt = _state.value.storagePrompt as? StoragePrompt.HostKey ?: return
        _state.update { it.copy(storagePrompt = null) }
        viewModelScope.launch {
            remoteRepo.save(prompt.connection.copy(hostKey = prompt.presented))
            sessions.trust(prompt.connection.id, prompt.presented)
            navigate(prompt.pane, prompt.path)
        }
    }

    fun dismissStoragePrompt() = _state.update { it.copy(storagePrompt = null) }

    fun openVault(pane: Pane = _state.value.active) {
        if (!Vault.ready) return postMessage(tr(R.string.vault_err_unavailable))
        val store = Vault.store
        if (store.isUnlocked) return navigate(pane, Vault.root)
        _state.update { it.copy(storagePrompt = StoragePrompt.Vault(pane, Vault.root, Vault.connection(), setup = !store.exists)) }
    }

    fun vaultReady() {
        val prompt = _state.value.storagePrompt as? StoragePrompt.Vault ?: return
        _state.update { it.copy(storagePrompt = null) }
        if (prompt.moving.isNotEmpty()) runVaultMove(prompt.pane, prompt.moving) else navigate(prompt.pane, prompt.path)
    }

    fun moveToVault(pane: Pane, items: List<FileItem>) {
        if (items.isEmpty()) return
        if (items.any { RemoteUri.isRemote(it.path) }) return notOnStorage()
        if (!Vault.ready) return postMessage(tr(R.string.vault_err_unavailable))
        val store = Vault.store
        if (!store.isUnlocked) {
            _state.update { it.copy(storagePrompt = StoragePrompt.Vault(pane, Vault.root, Vault.connection(), setup = !store.exists, moving = items)) }
            return
        }
        runVaultMove(pane, items)
    }

    fun moveSelectionToVault(pane: Pane) = moveToVault(pane, selectedItems(pane))

    private fun runVaultMove(pane: Pane, items: List<FileItem>) {
        clearSelection(pane)
        val conflict = conflictPolicy() ?: Conflict.KEEP_BOTH
        runTask(tr(R.string.vault_task_moving), { VaultTransfers.moveIn(items, Vault.store, "/", conflict) }, sound = UiSound.LOCK, cancellable = false) { done ->
            if (done.okCount > 0) postMessage(trPlural(R.plurals.vault_moved, done.okCount, done.okCount))
            refreshAll()
        }
    }

    fun restoreFromVault(pane: Pane, items: List<FileItem> = selectedItems(pane)) {
        val paths = items.mapNotNull { RemoteUri.parse(it.path)?.takeIf { (id, _) -> id == Vault.ID }?.second }
        if (paths.isEmpty() || !Vault.ready) return
        clearSelection(pane)
        val state = _state.value
        val other = state.pane(transferTargetFor(pane, state)).path
        val fallback = if (!RemoteUri.isRemote(other)) File(other) else File(rootPath, Environment.DIRECTORY_DOWNLOADS)
        val conflict = conflictPolicy() ?: Conflict.KEEP_BOTH
        runTask(tr(R.string.vault_task_restoring), { VaultTransfers.restore(paths, Vault.store, fallback, conflict) }, sound = UiSound.UNLOCK, cancellable = false) { done ->
            if (done.created.isNotEmpty()) postMessage(trPlural(R.plurals.vault_restored, done.created.size, done.created.size))
            refreshAll()
        }
    }

    fun lockVault() = viewModelScope.launch {
        withContext(Dispatchers.IO) { if (Vault.ready) Vault.store.lock() }
        UiSounds.play(UiSound.LOCK)
    }

    private fun leaveVault(locked: Boolean) {
        var left = false
        for (pane in Pane.entries) {
            if (!Vault.isVault(_state.value.pane(pane).path)) continue
            left = true
            val back = _state.value.pane(pane).history.back.lastOrNull { !Vault.isVault(it) } ?: rootPath
            updatePane(pane) { it.copy(items = emptyList(), selected = emptySet()) }
            navigate(pane, back, history = HistoryOp.NONE)
        }
        remoteOpened.keys.filter { it.contains("/remote-panes/\${Vault.ID}/") }.forEach { remoteOpened.remove(it) }
        if (left && locked) postMessage(tr(R.string.vault_locked_message))
    }

    private fun transferTemp(): File = File(getApplication<Application>().cacheDir, "transfers").apply { mkdirs() }

    private fun notOnStorage() = postMessage(tr(R.string.explorer_not_on_storage))

    override fun onCleared() {
        sessions.closeAll()
    }

    private fun postMessage(msg: String?) {
        if (msg != null) _state.update { it.copy(message = msg) }
    }

    private inline fun updatePane(pane: Pane, crossinline block: (PaneState) -> PaneState) =
        _state.update {
            when (pane) {
                Pane.LEFT -> it.copy(left = block(it.left))
                Pane.CENTER -> it.copy(middle = block(it.middle))
                Pane.RIGHT -> it.copy(right = block(it.right))
            }
        }

    companion object {
        fun factory(app: Application, initialSettings: StrataSettings? = null): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                ExplorerViewModel(app, initialSettings = initialSettings) as T
        }
    }
}
