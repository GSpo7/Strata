package dev.cluvex.strata.ui

import androidx.compose.material3.ExperimentalMaterial3Api

import dev.cluvex.strata.core.text.StgxRegistry

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.HorizontalDivider

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dev.cluvex.strata.feature.grammar.GrammarPage
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.core.bookmarks.Bookmark
import dev.cluvex.strata.core.bookmarks.BookmarkTrees
import dev.cluvex.strata.core.bookmarks.Bookmarks
import dev.cluvex.strata.core.data.SettingsRepository
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.model.DrawerComponent
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.media.MediaFiles
import dev.cluvex.strata.core.open.OpenResolver
import dev.cluvex.strata.core.open.OpenTarget
import dev.cluvex.strata.core.open.Opener
import dev.cluvex.strata.core.permission.rememberStorageAccessState
import dev.cluvex.strata.core.remote.RemoteConnection
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.shizuku.ShizukuManager
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.core.util.IntentUtils
import dev.cluvex.strata.feature.apk.ApkDialog
import dev.cluvex.strata.feature.apk.ApkDialogActions
import dev.cluvex.strata.feature.apk.ApkInfoScreen
import dev.cluvex.strata.feature.apk.InstallPolicy
import dev.cluvex.strata.feature.apk.SignApkDialog
import dev.cluvex.strata.feature.apk.SplitInstallDialog
import dev.cluvex.strata.feature.apps.AppsActions
import dev.cluvex.strata.feature.apps.AppsScreen
import dev.cluvex.strata.feature.archive.ArchiveActions
import dev.cluvex.strata.feature.archive.ArchiveScreen
import dev.cluvex.strata.feature.arsc.ArscEditorScreen
import dev.cluvex.strata.feature.color.ColorPickerScreen
import dev.cluvex.strata.feature.compare.CompareScreen
import dev.cluvex.strata.feature.dex.DexScreen
import dev.cluvex.strata.feature.db.DbEditorScreen
import dev.cluvex.strata.feature.drawerbox.DrawerBoxScreen
import dev.cluvex.strata.feature.editor.TextEditorScreen
import dev.cluvex.strata.feature.explorer.ExplorerScreen
import dev.cluvex.strata.feature.explorer.ExplorerViewModel
import dev.cluvex.strata.feature.hex.HexEditorScreen
import dev.cluvex.strata.feature.keys.ImportKeyDialog
import dev.cluvex.strata.feature.keys.SigningKeysScreen
import dev.cluvex.strata.feature.plugin.PluginsScreen
import dev.cluvex.strata.feature.plugin.PluginPackageSheet
import dev.cluvex.strata.feature.plugin.PluginScreenHost
import dev.cluvex.strata.feature.plugin.pluginSignerLabel
import dev.cluvex.strata.feature.markdown.HtmlPreviewScreen
import dev.cluvex.strata.feature.markdown.MarkdownScreen
import dev.cluvex.strata.feature.media.FontViewerScreen
import dev.cluvex.strata.feature.pdf.PdfReaderScreen
import dev.cluvex.strata.feature.pdf.ReaderSource
import dev.cluvex.strata.feature.media.ImageViewerScreen
import dev.cluvex.strata.feature.media.MusicPlayerSheet
import dev.cluvex.strata.feature.media.VideoPlayerScreen
import dev.cluvex.strata.feature.ninepatch.NinePatchScreen
import dev.cluvex.strata.feature.open.OpenWithDialog
import dev.cluvex.strata.feature.remote.RemoteScreen
import dev.cluvex.strata.feature.search.SearchScreen
import dev.cluvex.strata.feature.settings.SettingsPage
import dev.cluvex.strata.feature.settings.SettingsScreen
import dev.cluvex.strata.feature.settings.ToolbarTab
import dev.cluvex.strata.feature.share.ShareScreen
import dev.cluvex.strata.feature.termux.CommandRunnerScreen
import dev.cluvex.strata.feature.update.UpdateDialog
import dev.cluvex.strata.feature.update.UpdateViewModel
import dev.cluvex.strata.core.update.UpdateInstaller
import dev.cluvex.strata.core.apk.install.ApkInstaller
import dev.cluvex.strata.core.apk.install.ApkSource
import dev.cluvex.strata.core.apk.install.InstallAccess
import dev.cluvex.strata.core.apk.install.InstallResult
import dev.cluvex.strata.core.plugin.PluginEvent
import dev.cluvex.strata.core.plugin.PluginActionExecutor
import dev.cluvex.strata.core.plugin.PluginMenu
import dev.cluvex.strata.core.plugin.PluginMenuTarget
import dev.cluvex.strata.core.plugin.PluginPreview
import dev.cluvex.strata.core.plugin.PluginRuntime
import dev.cluvex.strata.core.plugin.PluginStore
import dev.cluvex.strata.plugin.api.PluginFile
import androidx.core.content.FileProvider
import android.os.Bundle
import dev.cluvex.strata.feature.termux.LanguagesScreen
import dev.cluvex.strata.feature.so.SoEditorScreen
import dev.cluvex.strata.feature.chm.ChmReaderScreen
import dev.cluvex.strata.feature.ffmpeg.FfmpegScreen
import dev.cluvex.strata.feature.termux.TermuxViewModel
import dev.cluvex.strata.feature.trash.RecycleBinScreen
import dev.cluvex.strata.ui.expressive.ExpressiveDialog
import dev.cluvex.strata.ui.drawer.DrawerActions
import dev.cluvex.strata.ui.drawer.StrataDrawerContent
import java.io.File
import dev.cluvex.strata.ui.expressive.Art
import dev.cluvex.strata.ui.expressive.ExpressiveHero
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog

sealed interface Route {
    data object Files : Route
    data object Settings : Route
    data class Customize(val tab: ToolbarTab) : Route
    data object RecycleBin : Route
    data class Editor(val path: String) : Route
    data class Markdown(val path: String) : Route
    data class HtmlPreview(val path: String) : Route
    data class NinePatch(val path: String) : Route
    data class Hex(val path: String) : Route
    data class Search(val root: String) : Route
    data class ApkInfo(val path: String, val originalPath: String? = null) : Route
    data class Archive(val path: String, val originalPath: String? = null, val middlePane: Boolean = false) : Route
    data class Image(val item: FileItem) : Route
    data class Video(val item: FileItem) : Route
    data class Font(val item: FileItem) : Route
    data class Pdf(val path: String?, val uri: String?, val external: Boolean = false) : Route
    data object Apps : Route
    data object Remote : Route
    data object Languages : Route
    data object ColorPicker : Route
    data object SigningKeys : Route
    data object Plugins : Route
    data object Grammar : Route
    data object Share : Route
    data object CommandRunner : Route
    data object DrawerBox : Route
    data class Dex(val path: String, val originalPath: String? = null) : Route
    data class Compare(val left: String, val right: String) : Route
    data class Arsc(val path: String, val entry: String?) : Route
    data class Db(val path: String, val originalPath: String? = null) : Route
    data class SoEditor(val path: String) : Route
    data class Chm(val path: String) : Route
    data class Ffmpeg(val paths: List<String>) : Route
    data class PluginScreen(val pluginId: String, val screenId: String, val title: String, val args: Bundle? = null) : Route
}

private sealed interface OpenDialog {
    data class StgxAction(val path: String) : OpenDialog
    data class StrpAction(val path: String) : OpenDialog
    data class PluginPackage(val path: String) : OpenDialog
    data class Apk(val path: String) : OpenDialog
    data class SplitInstall(val path: String) : OpenDialog
    data class OpenWith(val item: FileItem) : OpenDialog
    data class SignApk(val item: FileItem, val originalDir: String?, val originalName: String?) : OpenDialog
    data class Music(val item: FileItem) : OpenDialog
    data class ImportKey(val path: String) : OpenDialog
}

private class ShellActions(
    val push: (Route) -> Unit,
    val pop: () -> Unit,
    val replace: (Route) -> Unit,
    val openFile: (FileItem) -> Unit,
    val openWith: (FileItem) -> Unit,
    val openWithOpener: (FileItem, Opener) -> Unit,
    val signApk: (FileItem, String?) -> Unit,
    val locate: (folder: String, reveal: String?) -> Unit,
    val finish: () -> Unit,
    val openVault: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    settings: StrataSettings,
    settingsRepo: SettingsRepository,
    startPath: String? = null,
    startPathOther: String? = null,
    incoming: ReaderSource? = null,
    incomingFile: Uri? = null,
    incomingMode: IncomingMode = IncomingMode.LOCATE,
    incomingSeq: Long = 0L,
    onIncomingDone: () -> Unit = {},
) {
    val access = rememberStorageAccessState()
    if (!access.granted) {
        if (incoming?.uri != null) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PdfReaderScreen(source = incoming, rootEnabled = false, onBack = onIncomingDone, onOpenWith = null)
            }
            return
        }
        PermissionScreen(onGrant = access.request)
        return
    }

    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: ExplorerViewModel = viewModel(factory = ExplorerViewModel.factory(app, settings))
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var transferActive by remember { mutableStateOf(false) }
    var explorerSidePanel by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val stack = remember { RouteStack(app) }
    val route = stack.route
    var visitedOtherRoute by remember { mutableStateOf(false) }
    var openDialog by remember { mutableStateOf<OpenDialog?>(null) }
    var treeBookmarkPick by remember { mutableStateOf<Bookmark?>(null) }
    val treeBookmarkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pending = treeBookmarkPick
        treeBookmarkPick = null
        if (uri != null && pending != null) {
            vm.reauthorizeBookmark(pending, uri)
            scope.launch { drawerState.close() }
            stack.clear()
        }
    }
    val termuxVm: TermuxViewModel = viewModel()
    val updateVm: UpdateViewModel = viewModel()
    val updateUi by updateVm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        if (settings.updateAutoCheck) {
            updateVm.autoCheck(settings.updateCheckMirrorUrl.takeIf { settings.updateCheckMirror })
        }
    }
    LaunchedEffect(updateUi.release?.tag, updateUi.autoPrompt, settings.updateAutoDownload) {
        val release = updateUi.release ?: return@LaunchedEffect
        if (updateUi.autoPrompt && settings.updateAutoDownload && updateVm.claimAutoDownload(release.tag)) {
            updateVm.download(settings.updateDownloadMirrorUrl.takeIf { settings.updateDownloadMirror })
        }
    }
    LaunchedEffect(updateUi.installFile) {
        val file = updateUi.installFile ?: return@LaunchedEffect
        val thirdParty = InstallAccess.thirdPartyOf(settings)
        val installed = if (thirdParty.active) {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ApkInstaller(context).installWithThirdParty(
                        listOf(ApkSource.FileApk(file)),
                        null,
                        thirdParty.packageName,
                    )
                }.getOrNull()
            }
            result is InstallResult.ThirdPartyDispatched
        } else {
            UpdateInstaller.install(context, file)
        }
        if (installed) updateVm.consumeInstall() else updateVm.installFailed()
    }
    val snackbar = remember { SnackbarHostState() }
    val saveable = rememberSaveableStateHolder()
    val motion = MaterialTheme.motionScheme
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    val root = remember { Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0" }
    val sidebarBookmarks by remember(vm) {
        vm.state.map { s -> Bookmarks.inGroup(s.bookmarks, Bookmarks.DEFAULT_GROUP) }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(emptyList())
    val storages by remember(vm) {
        vm.state.map { it.storages }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(incoming, incomingSeq) {
        incoming?.let {
            stack.clear()
            stack.push(Route.Pdf(it.path, it.uri, external = true))
        }
    }

    LaunchedEffect(startPath, startPathOther) {
        startPath?.let { vm.openPath(vm.state.value.active, it) }
        startPathOther?.let { vm.openPath(vm.state.value.inactive, it) }
    }

    LaunchedEffect(incomingFile, incomingSeq) {
        val uri = incomingFile ?: return@LaunchedEffect
        if (incomingMode == IncomingMode.LOCATE) {
            stack.clear()
            vm.locateIncoming(uri)
            return@LaunchedEffect
        }
        val item = withContext(Dispatchers.IO) { IncomingContent.viewerItem(app, uri) }
        if (item == null) {
            stack.clear()
            vm.locateIncoming(uri)
            return@LaunchedEffect
        }
        stack.clear()
        when (incomingMode) {
            IncomingMode.IMAGE -> stack.push(Route.Image(item))
            IncomingMode.VIDEO -> stack.push(Route.Video(item))
            IncomingMode.AUDIO -> openDialog = OpenDialog.Music(item)
            IncomingMode.TEXT -> stack.push(Route.Editor(item.path))
            IncomingMode.MARKDOWN -> stack.push(Route.Markdown(item.path))
            IncomingMode.LOCATE -> vm.locateIncoming(uri)
        }
    }

    LaunchedEffect(route) {
        if (route == Route.Files) {
            if (visitedOtherRoute) {
                vm.refreshAll()
                vm.checkRemoteEdits()
            }
        } else {
            visitedOtherRoute = true
        }
    }

    val currentRoute by rememberUpdatedState(route)
    var firstResume by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var listening = false
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (currentRoute != Route.Files) return
                when (intent?.action) {
                    Intent.ACTION_MEDIA_MOUNTED,
                    Intent.ACTION_MEDIA_UNMOUNTED,
                    Intent.ACTION_MEDIA_EJECT,
                    Intent.ACTION_MEDIA_SCANNER_FINISHED,
                    -> vm.refreshForBroadcast(intent.action, intent.data)
                    else -> {}
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED)
            addDataScheme("package")
            addDataScheme("file")
        }
        fun startListening() {
            if (listening) return
            listening = true
            runCatching {
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            }
        }
        fun stopListening() {
            if (!listening) return
            listening = false
            runCatching { context.unregisterReceiver(receiver) }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    startListening()
                    if (firstResume) {
                        firstResume = false
                    } else if (currentRoute == Route.Files) {
                        vm.refreshAll()
                        vm.checkRemoteEdits()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> stopListening()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopListening()
        }
    }

    fun message(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun openWith(item: FileItem, opener: Opener) {
        when (opener) {
            Opener.APK_VIEWER -> openDialog = OpenDialog.Apk(item.path)
            Opener.SPLIT_APK_INSTALLER -> openDialog = OpenDialog.SplitInstall(item.path)
            Opener.ARCHIVE_VIEWER -> stack.push(Route.Archive(item.path, middlePane = vm.state.value.let { it.mode == dev.cluvex.strata.core.model.PaneMode.TRIPLE && it.active == dev.cluvex.strata.core.model.Pane.CENTER }))
            Opener.TEXT_EDITOR -> stack.push(Route.Editor(item.path))
            Opener.MARKDOWN_VIEWER -> stack.push(Route.Markdown(item.path))
            Opener.HTML_VIEWER -> stack.push(Route.HtmlPreview(item.path))
            Opener.NINE_PATCH_EDITOR -> stack.push(Route.NinePatch(item.path))
            Opener.SIGNING_KEY -> openDialog = OpenDialog.ImportKey(item.path)
            Opener.HEX_EDITOR -> stack.push(Route.Hex(item.path))
            Opener.IMAGE_VIEWER -> stack.push(Route.Image(item))
            Opener.VIDEO_PLAYER -> stack.push(Route.Video(item))
            Opener.MUSIC_PLAYER -> openDialog = OpenDialog.Music(item)
            Opener.FONT_VIEWER -> stack.push(Route.Font(item))
            Opener.PDF_READER -> stack.push(Route.Pdf(item.path, null))
            Opener.DEX_EDITOR -> stack.push(Route.Dex(item.path))
            Opener.ARSC_EDITOR -> stack.push(Route.Arsc(item.path, null))
            Opener.DB_EDITOR -> stack.push(Route.Db(item.path))
            Opener.SO_EDITOR -> stack.push(Route.SoEditor(item.path))
            Opener.CHM_READER -> stack.push(Route.Chm(item.path))
        }
    }

    fun openResolved(item: FileItem, target: OpenTarget?) {
        when (target) {
            null -> openDialog = OpenDialog.OpenWith(item)
            is OpenTarget.BuiltIn -> openWith(item, target.opener)
            is OpenTarget.App ->
                if (!IntentUtils.openIn(context, item, target.packageName, target.activity)) openDialog = OpenDialog.OpenWith(item)
        }
    }

    fun openPluginMenu(menu: PluginMenu) {
        when (val target = menu.target) {
            is PluginMenuTarget.Url -> {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { message(it.message ?: it.javaClass.simpleName) }
            }
            is PluginMenuTarget.IntentTarget -> {
                val intent = Intent(target.action?.takeIf { it.isNotBlank() } ?: Intent.ACTION_VIEW).apply {
                    target.packageName?.takeIf { it.isNotBlank() }?.let { setPackage(it) }
                    target.component?.takeIf { it.isNotBlank() }?.let { raw ->
                        android.content.ComponentName.unflattenFromString(raw)?.let { component = it }
                    }
                    target.uri?.takeIf { it.isNotBlank() }?.let { uri ->
                        if (target.mime.isNullOrBlank()) setData(Uri.parse(uri)) else setDataAndType(Uri.parse(uri), target.mime)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }.onFailure { message(it.message ?: it.javaClass.simpleName) }
            }
            is PluginMenuTarget.Screen -> {
                val screen = PluginRuntime.screen(menu.pluginId, target.screenId)
                if (screen != null) {
                    stack.push(Route.PluginScreen(menu.pluginId, target.screenId, screen.title, target.args))
                }
            }
        }
    }

    fun openFile(item: FileItem) {
        if (item.extension == "stgx") {
            openDialog = OpenDialog.StgxAction(item.path)
            return
        }
        if (item.extension == "strp") {
            openDialog = OpenDialog.StrpAction(item.path)
            return
        }
        val userDefault = settings.openDefaults[item.extension.ifEmpty { OpenResolver.NO_EXTENSION }]
        if (userDefault != null) {
            openResolved(item, userDefault)
            return
        }
        val owner = PluginRuntime.openFor(item.extension)
        if (owner != null) {
            val handled = PluginActionExecutor.open(
                context = context,
                item = item,
                pluginId = owner.pluginId,
                handler = owner.handler,
                onBuiltIn = { openWith(item, it) },
                onScreen = { pluginId, screenId, args ->
                    val screen = PluginRuntime.screen(pluginId, screenId)
                    if (screen != null) {
                        stack.push(Route.PluginScreen(pluginId, screenId, screen.title, args))
                        true
                    } else {
                        false
                    }
                },
            )
            if (handled) return
        }
        if (PluginRuntime.hasFileOpeners(item.extension)) {
            scope.launch {
                val prepared = withContext(Dispatchers.IO) {
                    runCatching {
                        MediaFiles.readable(File(item.path), item.access, File(context.cacheDir, "plugin-open"))
                    }.getOrNull()
                }
                val handled = if (prepared != null && prepared.exists()) {
                    val uri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", prepared)
                    }.getOrNull()
                    val file = PluginFile(
                        name = item.name,
                        path = prepared.absolutePath,
                        uri = uri,
                        mime = IntentUtils.mimeType(item),
                        size = prepared.length(),
                    )
                    withContext(Dispatchers.Main) { PluginRuntime.openWithCode(item.extension, file) }
                } else {
                    false
                }
                if (!handled) {
                    val fallback = OpenResolver.resolve(item, settings.openDefaults)
                    withContext(Dispatchers.Main) { openResolved(item, fallback) }
                }
            }
            return
        }
        openResolved(item, OpenResolver.resolve(item, settings.openDefaults))
    }

    fun locate(folder: String, reveal: String?) {
        android.util.Log.i("StrataNav", "locate folder=$folder reveal=$reveal active=${vm.state.value.active} stack=${stack.entries.size}")
        stack.clear()
        openDialog = null
        vm.showInFolder(vm.state.value.active, folder, reveal)
    }

    LaunchedEffect(Unit) {
        PluginRuntime.events.collect { event ->
            when (event) {
                is PluginEvent.OpenScreen -> {
                    val screen = PluginRuntime.screen(event.pluginId, event.screenId) ?: return@collect
                    stack.push(Route.PluginScreen(event.pluginId, event.screenId, screen.title, event.args))
                }
                is PluginEvent.Message -> message(event.text)
            }
        }
    }

    val actions = ShellActions(
        push = { stack.push(it) },
        pop = { stack.pop() },
        replace = { stack.replace(it) },
        openFile = { openFile(it) },
        openWith = { openDialog = OpenDialog.OpenWith(it) },
        openWithOpener = { item, opener -> openWith(item, opener) },
        signApk = { item, original ->
            openDialog = OpenDialog.SignApk(
                item,
                original?.let { File(it).parent } ?: item.parentPath,
                original?.let { File(it).name } ?: item.name,
            )
        },
        locate = { folder, reveal -> locate(folder, reveal) },
        finish = onIncomingDone,
        openVault = {
            stack.clear()
            vm.openVault()
        },
    )

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(
        enabled = route == Route.Settings || route is Route.Customize || route == Route.RecycleBin || route is Route.Search || route is Route.ApkInfo ||
            route == Route.ColorPicker || route == Route.DrawerBox || route == Route.Grammar,
    ) {
        stack.pop()
    }

    fun go(path: String) {
        vm.openPath(vm.state.value.active, path)
        scope.launch { drawerState.close() }
        stack.clear()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = route == Route.Files && !transferActive && !explorerSidePanel,
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(topEnd = 40.dp, bottomEnd = 40.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                fun push(r: Route) {
                    scope.launch { drawerState.close() }
                    stack.push(r)
                }
                StrataDrawerContent(
                    root = root,
                    rootMode = settings.rootAccess,
                    bookmarks = sidebarBookmarks,
                    storages = storages,
            drawerBox = settings.drawerBox,
                    open = drawerState.targetValue == DrawerValue.Open,
                    closed = drawerState.currentValue == DrawerValue.Closed && drawerState.targetValue == DrawerValue.Closed,
                    actions = DrawerActions(
                        onShortcut = ::go,
                        onBookmark = { b ->
                            if (BookmarkTrees.isTree(b) && !BookmarkTrees.isAuthorized(context, b.treeUri)) {
                                treeBookmarkPick = b
                                treeBookmarkPicker.launch(null)
                            } else {
                                vm.openBookmark(vm.state.value.active, b)
                                scope.launch { drawerState.close() }
                                stack.clear()
                            }
                        },
                        onRecycleBin = { push(Route.RecycleBin) },
                        onApps = { push(Route.Apps) },
                        onNetwork = { push(Route.Remote) },
                        onStorage = { c ->
                            vm.openPath(vm.state.value.active, RemoteUri.of(c.id, c.initialPath))
                            scope.launch { drawerState.close() }
                            stack.clear()
                        },
                        onLanguages = { push(Route.Languages) },
                        onSettings = { push(Route.Settings) },
                        onShare = { push(Route.Share) },
                        onColorPicker = { push(Route.ColorPicker) },
                        onSigningKeys = { push(Route.SigningKeys) },
                        onPlugins = { push(Route.Plugins) },
                        onGrammar = { push(Route.Grammar) },
                        onVault = {
                            vm.openVault()
                            scope.launch { drawerState.close() }
                            stack.clear()
                        },
                        onCommandRunner = { push(Route.CommandRunner) },
                        onDrawerBox = { push(Route.DrawerBox) },
                        onPluginMenu = { openPluginMenu(it) },
                    ),
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(if (route != Route.Files) Modifier.clearAndSetSemantics { } else Modifier) {
                ExplorerScreen(
                    vm = vm,
                    onTransferActiveChange = { transferActive = it },
                    onSidePanelChange = { explorerSidePanel = it },
                    onOpenFile = { openFile(it) },
                    onOpenWithOpener = { item, opener -> openWith(item, opener) },
                    onOpenWith = { openDialog = OpenDialog.OpenWith(it) },
                    onCompare = { a, b -> stack.push(Route.Compare(a.path, b.path)) },
                    onOpenSearch = { stack.push(Route.Search(it)) },
                    onOpenFfmpeg = { paths -> if (paths.isNotEmpty()) stack.push(Route.Ffmpeg(paths)) },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onCustomize = { tab -> stack.push(Route.Customize(tab)) },
                    drawerOpen = drawerState.isOpen || route != Route.Files,
                    appSnackbar = snackbar.takeIf { route != Route.Files },
                )
            }
            AnimatedContent(
                targetState = stack.top,
                contentKey = { it?.key },
                transitionSpec = {
                    val entering = (targetState?.key ?: -1L) > (initialState?.key ?: -1L)
                    if (entering) {
                        (slideInHorizontally(motion.defaultSpatialSpec()) { w -> side * w / 3 } + fadeIn(motion.defaultEffectsSpec()))
                            .togetherWith(fadeOut(motion.fastEffectsSpec()))
                    } else {
                        fadeIn(motion.fastEffectsSpec())
                            .togetherWith(slideOutHorizontally(motion.defaultSpatialSpec()) { w -> side * w / 3 } + fadeOut(motion.defaultEffectsSpec()))
                    }
                },
            ) { entry ->
                if (entry != null) {
                    DisposableEffect(entry) {
                        onDispose {
                            if (!stack.contains(entry)) {
                                entry.viewModelStore.clear()
                                saveable.removeState(entry.key)
                            }
                        }
                    }
                    saveable.SaveableStateProvider(entry.key) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides entry) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                Screen(entry.route, settings, settingsRepo, vm, termuxVm, actions)
                            }
                        }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }

    val policy = InstallPolicy(
        rootMode = settings.rootAccess,
        installWithRoot = settings.installWithRoot,
        verifyFirst = settings.verifyBeforeInstall,
    )

    if (updateUi.autoPrompt && updateUi.release != null) {
        UpdateDialog(
            ui = updateUi,
            onDownload = { updateVm.download(settings.updateDownloadMirrorUrl.takeIf { settings.updateDownloadMirror }) },
            onPause = updateVm::pause,
            onResume = { updateVm.resume(settings.updateDownloadMirrorUrl.takeIf { settings.updateDownloadMirror }) },
            onCancel = updateVm::cancelDownload,
            onDismiss = updateVm::dismissPrompt,
        )
    }

    when (val d = openDialog) {
        null -> Unit
        is OpenDialog.StrpAction -> {
            var preview by remember(d.path) { mutableStateOf<PluginPreview?>(null) }
            LaunchedEffect(d.path) {
                withContext(Dispatchers.IO) {
                    preview = PluginStore.preview(context, File(d.path))
                }
            }
            val ready = preview as? PluginPreview.Ready
            ModalBottomSheet(
                onDismissRequest = { openDialog = null },
                sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(ready?.manifest?.name ?: stringResource(R.string.plugin_mgr_sheet_title), style = MaterialTheme.typography.headlineSmall)
                    Text(File(d.path).name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ready != null) {
                        Text(
                            stringResource(R.string.plugin_mgr_version_author, ready.manifest.version, ready.manifest.author ?: ready.manifest.id),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(pluginSignerLabel(ready.signer.kind)),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ready.signer.isOfficial) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                        ready.manifest.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                    Button(
                        onClick = { openDialog = OpenDialog.PluginPackage(d.path) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.plugin_mgr_menu_install)) }
                    TextButton(
                        onClick = { openDialog = null; stack.push(Route.Archive(d.path)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.plugin_mgr_menu_archive)) }
                    TextButton(
                        onClick = { openDialog = null; stack.push(Route.Editor(d.path)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.plugin_mgr_menu_text)) }
                    TextButton(
                        onClick = { openDialog = OpenDialog.OpenWith(FileItem.of(File(d.path))) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.common_open_with)) }
                    TextButton(onClick = { openDialog = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            }
        }
        is OpenDialog.StgxAction -> {
            var parsedGrammar by remember { mutableStateOf<dev.cluvex.strata.core.text.StgxGrammar?>(null) }
            LaunchedEffect(d.path) {
                withContext(Dispatchers.IO) {
                    val text = runCatching { File(d.path).readText() }.getOrNull()
                    if (text != null && !text.startsWith("PK")) {
                        parsedGrammar = dev.cluvex.strata.core.text.StgxParser.parse(text).getOrNull()
                    }
                }
            }
            val g = parsedGrammar
            val installing = g != null
            val existing = remember(g?.id) {
                g?.let { gg -> StgxRegistry.allEntries().firstOrNull { it.grammar.id == gg.id } }
            }
            ModalBottomSheet(
                onDismissRequest = { openDialog = null },
                sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(g?.name ?: stringResource(R.string.grammar_dialog_title), style = MaterialTheme.typography.headlineSmall)
                    if (g != null) {
                        Text(stringResource(R.string.grammar_id, g.id), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.grammar_supported_ext, g.extensions.joinToString(", ")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                    TextButton(onClick = { openDialog = null; stack.push(Route.Editor(d.path)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.grammar_edit))
                    }
                    TextButton(onClick = { openDialog = null; stack.push(Route.Grammar) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.grammar_manage))
                    }
                    if (installing) {
                        val doInstall: (Boolean) -> Unit = { overwrite ->
                            val src = File(d.path)
                            val dir = File(context.filesDir, "stgx_extensions").apply { mkdirs() }
                            if (overwrite && existing != null && !existing.isBuiltIn) {
                                existing.file?.let { runCatching { it.delete() } }
                            }
                            val dest = File(dir, src.name)
                            runCatching { src.copyTo(dest, overwrite = true) }
                            StgxRegistry.reload(context)
                            dev.cluvex.strata.feature.editor.TextMateEngine.init(context)
                            val msg = if (overwrite) R.string.grammar_replaced else R.string.grammar_installed
                            message(context.getString(msg, src.name))
                            openDialog = null
                        }
                        if (existing == null) {
                            Button(
                                onClick = { doInstall(false) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.grammar_install)) }
                        } else {
                            Button(
                                onClick = { doInstall(true) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.grammar_replace)) }
                            if (!existing.isBuiltIn) {
                                TextButton(
                                    onClick = {
                                        existing.file?.let { runCatching { it.delete() } }
                                        StgxRegistry.reload(context)
                                        dev.cluvex.strata.feature.editor.TextMateEngine.init(context)
                                        message(context.getString(R.string.grammar_uninstalled, existing.grammar.name))
                                        openDialog = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.grammar_uninstall_existing), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    TextButton(onClick = { openDialog = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.grammar_cancel))
                    }
                }
            }
        }
        is OpenDialog.PluginPackage -> PluginPackageSheet(
            path = d.path,
            onDismiss = { openDialog = null },
            onInstalled = {
                if (PluginRuntime.hasTextOverrides(context)) (context as? android.app.Activity)?.recreate()
            },
            onMessage = ::message,
            onManage = { openDialog = null; stack.push(Route.Plugins) },
        )
        is OpenDialog.Apk -> ApkDialog(
            path = d.path,
            policy = policy,
            actions = ApkDialogActions(
                onView = { p, original -> stack.push(Route.Archive(p, original, vm.state.value.let { it.mode == dev.cluvex.strata.core.model.PaneMode.TRIPLE && it.active == dev.cluvex.strata.core.model.Pane.CENTER })) },
                onSign = { readable, original -> openDialog = OpenDialog.SignApk(FileItem.of(File(readable)), File(original).parent, File(original).name) },
                onDetails = { p, original -> openDialog = null; stack.push(Route.ApkInfo(p, original)) },
                onDexTools = { p, original -> openDialog = null; stack.push(Route.Dex(p, original)) },
                onGoTo = { folder, reveal -> locate(folder, reveal) },
                onMessage = ::message,
            ),
            onDismiss = { openDialog = null },
        )
        is OpenDialog.SplitInstall -> SplitInstallDialog(
            path = d.path,
            policy = policy,
            onView = { stack.push(Route.Archive(d.path, middlePane = vm.state.value.let { it.mode == dev.cluvex.strata.core.model.PaneMode.TRIPLE && it.active == dev.cluvex.strata.core.model.Pane.CENTER })) },
            onDismiss = { openDialog = null },
        )
        is OpenDialog.OpenWith -> OpenWithDialog(
            item = d.item,
            onBuiltIn = { opener -> openDialog = null; openWith(d.item, opener) },
            onApp = { target, mime ->
                openDialog = null
                if (!IntentUtils.openIn(context, d.item, target.packageName, target.activity, mime)) message(tr(R.string.ui_open_in_app_failed))
            },
            onSetDefault = { target ->
                val ext = d.item.extension
                scope.launch { settingsRepo.setOpenDefault(ext, target) }
                message(if (ext.isEmpty()) tr(R.string.ui_default_no_extension) else tr(R.string.ui_default_for_ext, ext))
                openDialog = null
                when (target) {
                    is OpenTarget.BuiltIn -> openWith(d.item, target.opener)
                    is OpenTarget.App -> IntentUtils.openIn(context, d.item, target.packageName, target.activity)
                }
            },
            onDismiss = { openDialog = null },
        )
        is OpenDialog.Music -> MusicPlayerSheet(
            item = d.item,
            showHidden = settings.showHidden,
            onDismiss = { openDialog = null },
        )
        is OpenDialog.SignApk -> SignApkDialog(
            item = d.item,
            onConfirm = { request -> vm.signApk(d.item, request, d.originalDir, d.originalName); openDialog = null },
            onDismiss = { openDialog = null },
        )
        is OpenDialog.ImportKey -> ImportKeyDialog(d.path) { result ->
            openDialog = null
            result?.let(::message)
        }
    }
}

@Composable
private fun Screen(
    r: Route,
    settings: StrataSettings,
    settingsRepo: SettingsRepository,
    vm: ExplorerViewModel,
    termuxVm: TermuxViewModel,
    actions: ShellActions,
) {
    when (r) {
        Route.Files -> Unit
        Route.Settings -> {
            val s = rememberCoroutineScope()
            val rootState by RootManager.state.collectAsStateWithLifecycle()
            val explorer by vm.state.collectAsStateWithLifecycle()
            SettingsScreen(
                settings = settings,
                repo = settingsRepo,
                rootState = rootState,
                onRootAccess = { v -> s.launch { settingsRepo.setRootAccess(v && RootManager.request()) } },
                onOpenRecycleBin = { actions.push(Route.RecycleBin) },
                activeFolder = explorer.activePane.path,
                onBack = actions.pop,
                onOpenVault = actions.openVault,
            )
        }
        is Route.Customize -> {
            val s = rememberCoroutineScope()
            val rootState by RootManager.state.collectAsStateWithLifecycle()
            val explorer by vm.state.collectAsStateWithLifecycle()
            SettingsScreen(
                settings = settings,
                repo = settingsRepo,
                rootState = rootState,
                onRootAccess = { v -> s.launch { settingsRepo.setRootAccess(v && RootManager.request()) } },
                onOpenRecycleBin = { actions.push(Route.RecycleBin) },
                activeFolder = explorer.activePane.path,
                onBack = actions.pop,
                startPage = SettingsPage.TOOLBAR,
                startTab = r.tab,
            )
        }
        Route.RecycleBin -> RecycleBinScreen(
            onBack = actions.pop,
            onChanged = { vm.refreshAll() },
        )
        is Route.Editor -> {
            val s = rememberCoroutineScope()
            TextEditorScreen(
                path = r.path,
                onBack = actions.pop,
                rootEnabled = settings.rootAccess,
                prefs = settings.editor,
                onPrefs = { p -> s.launch { settingsRepo.setEditorPrefs(p) } },
                onOpenHex = { actions.replace(Route.Hex(r.path)) },
                onPreview = when (File(r.path).extension.lowercase()) {
                    in OpenResolver.markdown -> { { actions.push(Route.Markdown(r.path)) } }
                    in OpenResolver.html -> { { actions.push(Route.HtmlPreview(r.path)) } }
                    else -> null
                },
            )
        }
        is Route.NinePatch -> NinePatchScreen(path = r.path, rootEnabled = settings.rootAccess, onBack = actions.pop)
        is Route.Markdown -> MarkdownScreen(
            path = r.path,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
            onEdit = { actions.push(Route.Editor(r.path)) },
            onOpenLocal = { item ->
                val extension = File(item.path).extension.lowercase()
                when {
                    extension in OpenResolver.markdown -> actions.push(Route.Markdown(item.path))
                    extension in OpenResolver.html -> actions.push(Route.HtmlPreview(item.path))
                    else -> actions.openFile(item)
                }
            },
        )
        is Route.HtmlPreview -> HtmlPreviewScreen(
            path = r.path,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
            onOpenLocal = { item ->
                val extension = File(item.path).extension.lowercase()
                when {
                    extension in OpenResolver.markdown -> actions.push(Route.Markdown(item.path))
                    extension in OpenResolver.html -> actions.push(Route.HtmlPreview(item.path))
                    else -> actions.openFile(item)
                }
            },
            onEdit = { actions.push(Route.Editor(r.path)) },
        )
        is Route.Hex -> HexEditorScreen(path = r.path, onBack = actions.pop, rootEnabled = settings.rootAccess)
        is Route.ApkInfo -> ApkInfoScreen(
            path = r.path,
            onBack = actions.pop,
            onSign = { actions.signApk(FileItem.of(File(r.path)), r.originalPath) },
        )
        is Route.Archive -> ArchiveScreen(
            path = r.path,
            originalPath = r.originalPath,
            otherPaneDirs = when {
                vm.state.value.mode != dev.cluvex.strata.core.model.PaneMode.TRIPLE ->
                    listOf(vm.state.value.pane(vm.state.value.inactive).path)
                r.middlePane -> listOf(vm.state.value.left.path, vm.state.value.right.path)
                else -> listOf(vm.state.value.middle.path)
            },
            conflictChoice = settings.operations.conflict,
            actions = ArchiveActions(
                onBack = actions.pop,
                onOpenFile = { item -> actions.openFile(item) },
                onSignApk = { p -> actions.signApk(FileItem.of(File(p)), null) },
                onLocate = actions.locate,
                onOpenArsc = { archive, entry -> actions.push(Route.Arsc(archive, entry)) },
            ),
        )
        is Route.Image -> ImageViewerScreen(
            item = r.item,
            showHidden = settings.showHidden,
            onBack = actions.pop,
            onOpenWith = actions.openWith,
        )
        is Route.Video -> VideoPlayerScreen(item = r.item, showHidden = settings.showHidden, onBack = actions.pop)
        is Route.Font -> FontViewerScreen(item = r.item, onBack = actions.pop)
        is Route.Pdf -> PdfReaderScreen(
            source = ReaderSource(r.path, r.uri),
            rootEnabled = settings.rootAccess,
            onBack = if (r.external) actions.finish else actions.pop,
            onOpenWith = r.path?.let { p -> { actions.openWith(FileItem.of(File(p))) } },
        )
        is Route.Dex -> DexScreen(
            path = r.path,
            originalPath = r.originalPath,
            onBack = actions.pop,
            onLocate = actions.locate,
            onSignApk = { p -> actions.signApk(FileItem.of(File(p)), null) },
        )
        is Route.Db -> DbEditorScreen(
            path = r.path,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
        )
        is Route.Chm -> ChmReaderScreen(
            path = r.path,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
        )
        is Route.Ffmpeg -> FfmpegScreen(
            paths = r.paths,
            onBack = actions.pop,
        )
        is Route.SoEditor -> SoEditorScreen(
            path = r.path,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
            onOpenHex = { actions.replace(Route.Hex(r.path)) },
        )
        is Route.Arsc -> ArscEditorScreen(
            path = r.path,
            entry = r.entry,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
            onSignApk = { p -> actions.signApk(FileItem.of(File(p)), null) },
        )
        is Route.Compare -> CompareScreen(
            leftPath = r.left,
            rightPath = r.right,
            rootEnabled = settings.rootAccess,
            onBack = actions.pop,
        )
        Route.Languages -> LanguagesScreen(onBack = actions.pop)
        Route.ColorPicker -> ColorPickerScreen(onBack = actions.pop)
        Route.Share -> ShareScreen(
            currentFolder = vm.state.value.let { it.pane(it.active).path }.takeUnless { RemoteUri.isRemote(it) }
                ?: android.os.Environment.getExternalStorageDirectory().path,
            privileged = settings.rootAccess || settings.shizukuAccess || RootManager.isGranted || ShizukuManager.isReady,
            onBack = actions.pop,
        )
        Route.SigningKeys -> SigningKeysScreen(
            exportDir = vm.state.value.let { it.pane(it.active).path }.takeUnless { RemoteUri.isRemote(it) }
                ?: android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).path,
            onBack = actions.pop,
            onLocate = actions.locate,
        )
        Route.CommandRunner -> {
            val explorer by vm.state.collectAsStateWithLifecycle()
            CommandRunnerScreen(
                termux = termuxVm,
                explorer = explorer,
                onBack = { actions.pop(); termuxVm.clearCommandResult() },
            )
        }

        Route.Plugins -> PluginsScreen(onBack = actions.pop)
        is Route.PluginScreen -> PluginScreenHost(
            pluginId = r.pluginId,
            screenId = r.screenId,
            title = r.title,
            args = r.args,
            onBack = actions.pop,
        )
        Route.Grammar -> GrammarPage(onBack = actions.pop)
        Route.DrawerBox -> {
            val s2 = rememberCoroutineScope()
            DrawerBoxScreen(
                settings = settings,
                onOpen = { component ->
                    when (component) {
                        DrawerComponent.LANGUAGES -> actions.push(Route.Languages)
                        DrawerComponent.RUN_COMMAND -> actions.push(Route.CommandRunner)
                        DrawerComponent.APPS -> actions.push(Route.Apps)
                        DrawerComponent.COLOR_PICKER -> actions.push(Route.ColorPicker)
                        DrawerComponent.SIGNING_KEYS -> actions.push(Route.SigningKeys)
                        DrawerComponent.PLUGINS -> actions.push(Route.Plugins)
                        DrawerComponent.GRAMMAR -> actions.push(Route.Grammar)
                        DrawerComponent.DRAWER_BOX -> actions.push(Route.DrawerBox)
                    }
                },
                onRelease = { component -> s2.launch { settingsRepo.toggleDrawerComponent(component, false) } },
                onBack = actions.pop,
            )
        }
        Route.Remote -> RemoteScreen(
            onBack = actions.pop,
            onOpenLocalFile = { actions.openFile(FileItem.of(File(it))) },
            onLocate = actions.locate,
            localDir = vm.state.value.let { it.pane(it.active).path },
        )
        Route.Apps -> {
            val s = rememberCoroutineScope()
            AppsScreen(
                extractDir = settings.apkExtractDir,
                namePattern = settings.apkNamePattern,
                actions = AppsActions(
                    onBack = actions.pop,
                    onOpenApk = { p -> actions.openWithOpener(FileItem.of(File(p)), Opener.APK_VIEWER) },
                    onLocate = actions.locate,
                    onExtractSettings = { d, p -> s.launch { settingsRepo.setApkExtraction(d, p) } },
                ),
            )
        }
        is Route.Search -> {
            val ctx = LocalContext.current
            SearchScreen(
                root = r.root,
                onBack = actions.pop,
                onOpenItem = { item ->
                    if (item.isDirectory) actions.locate(item.path, null) else actions.openFile(item)
                },
                listDir = { path -> vm.listForExport(path) },
                readFile = { item ->
                    withContext(Dispatchers.IO) { MediaFiles.readable(File(item.path), item.access, File(ctx.cacheDir, "search")) }
                },
            )
        }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ExpressiveHero(art = Art.WELCOME, size = 200.dp)
            Text(
                stringResource(R.string.ui_storage_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.ui_storage_body),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onGrant) { Text(stringResource(R.string.ui_storage_grant)) }
        }
    }
}
