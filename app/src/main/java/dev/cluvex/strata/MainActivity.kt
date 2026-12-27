package dev.cluvex.strata

import dev.cluvex.strata.core.util.primaryLocale
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.strata.core.data.SettingsRepository
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.i18n.L10n
import dev.cluvex.strata.core.sound.UiSounds
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.feature.pdf.ReaderSource
import dev.cluvex.strata.ui.AppShell
import dev.cluvex.strata.ui.IncomingMode
import dev.cluvex.strata.ui.LocalSettings
import dev.cluvex.strata.ui.LocalUiDensity
import dev.cluvex.strata.ui.i18n.AndroidStrings
import dev.cluvex.strata.ui.i18n.AppLocales
import dev.cluvex.strata.ui.security.AppLock
import dev.cluvex.strata.ui.security.AppLockGate
import dev.cluvex.strata.ui.security.DeviceAuth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import dev.cluvex.strata.ui.theme.StrataTheme

class MainActivity : FragmentActivity() {

    companion object {
        const val EXTRA_PATH = "path"
        const val EXTRA_PATH_OTHER = "path2"
    }

    private data class IncomingRequest(
        val seq: Long,
        val pdf: ReaderSource? = null,
        val file: Uri? = null,
        val mode: IncomingMode = IncomingMode.LOCATE,
    )

    private val incomingRequest = mutableStateOf<IncomingRequest?>(null)
    private var incomingSeq = 0L

    private fun aliasOf(intent: Intent): String =
        intent.component?.className?.substringAfterLast('.') ?: ""

    private fun modeForAlias(alias: String): IncomingMode = when (alias) {
        "ImageViewerActivity" -> IncomingMode.IMAGE
        "VideoPlayerActivity" -> IncomingMode.VIDEO
        "MusicPlayerActivity" -> IncomingMode.AUDIO
        "TextEditorActivity" -> IncomingMode.TEXT
        "MarkdownPreviewActivity" -> IncomingMode.MARKDOWN
        else -> IncomingMode.LOCATE
    }

    private fun isPdf(intent: Intent, uri: Uri): Boolean {
        val type = intent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull()
        val named = uri.lastPathSegment?.endsWith(".pdf", ignoreCase = true) == true
        return type == "application/pdf" || named
    }

    private fun sourceOf(uri: Uri): ReaderSource? {
        return when (uri.scheme) {
            "file" -> uri.path?.let { ReaderSource(it, null) }
            "content" -> ReaderSource(null, uri.toString())
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun sendStream(intent: Intent): Uri? {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return null
        val direct = runCatching { intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) }.getOrNull()
        if (direct != null) return direct
        return runCatching { intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.firstOrNull() }.getOrNull()
    }

    private fun resolveIncoming(intent: Intent?): IncomingRequest? {
        if (intent == null) return null
        val alias = aliasOf(intent)
        val send = intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE
        val view = intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_EDIT
        if (!send && !view) return null
        val uri = if (send) sendStream(intent) else intent.data?.takeIf { it.scheme == "file" || it.scheme == "content" }
        uri ?: return null
        val legacyPdf = alias == "MainActivity" && view && isPdf(intent, uri)
        if (alias == "PdfViewerActivity" || legacyPdf) {
            val source = sourceOf(uri) ?: return null
            return IncomingRequest(seq = ++incomingSeq, pdf = source)
        }
        return IncomingRequest(seq = ++incomingSeq, file = uri, mode = modeForAlias(alias))
    }

    override fun attachBaseContext(newBase: Context) {
        val wrapped = AppLocales.wrap(newBase)
        super.attachBaseContext(
            if (dev.cluvex.strata.core.plugin.PluginRuntime.hasTextOverrides(wrapped)) {
                dev.cluvex.strata.core.plugin.PluginContext(wrapped)
            } else {
                wrapped
            },
        )
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        AppLock.leavingForResult()
        super.startActivityForResult(intent, requestCode, options)
    }

    private fun applySecurity(appLock: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!appLock)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        DeviceAuth.attach(this)
        Formatters.locale = resources.configuration.primaryLocale()

        val settingsRepo = SettingsRepository(applicationContext)
        val startPath = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_PATH) else null
        val startPath2 = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_PATH_OTHER) else null

        val settingsFlow = settingsRepo.settings.catch { emit(StrataSettings()) }
        val initial = runBlocking { withTimeoutOrNull(500) { settingsFlow.first() } } ?: StrataSettings()
        if (initial.security.secureScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        AppLock.apply(initial.security)
        applySecurity(initial.security.appLock)
        Formatters.solarHijri = initial.list.persianCalendar
        UiSounds.enabled = initial.appearance.sounds
        UiSounds.inSilent = initial.appearance.soundsInSilent
        incomingRequest.value = resolveIncoming(intent)
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = initial)
            val sounds = settings.appearance.sounds
            LaunchedEffect(sounds) { UiSounds.enabled = sounds }
            val inSilent = settings.appearance.soundsInSilent
            LaunchedEffect(inSilent) { UiSounds.inSilent = inSilent }
            val secure = settings.security.secureScreen
            LaunchedEffect(secure) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val security = settings.security
            LaunchedEffect(security) {
                AppLock.apply(security)
                applySecurity(security.appLock)
            }
            Formatters.solarHijri = settings.list.persianCalendar
            val scope = rememberCoroutineScope()
            StrataTheme(appearance = settings.appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalUiDensity provides settings.uiDensity, LocalSettings provides settings) {
                        Box(Modifier.fillMaxSize()) {
                            AppLockGate(onTurnOff = { scope.launch { settingsRepo.editSecurity { it.copy(appLock = false) } } }) {
                                val request = incomingRequest.value
                                AppShell(
                                    settings = settings,
                                    settingsRepo = settingsRepo,
                                    startPath = startPath,
                                    startPathOther = startPath2,
                                    incoming = request?.pdf,
                                    incomingFile = request?.file,
                                    incomingMode = request?.mode ?: IncomingMode.LOCATE,
                                    incomingSeq = request?.seq ?: 0L,
                                    onIncomingDone = { finish() },
                                )
                            }
                            dev.cluvex.strata.feature.plugin.PluginSplashHost()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resolveIncoming(intent)?.let { incomingRequest.value = it }
    }
}
