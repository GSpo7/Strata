package dev.cluvex.strata.feature.picker

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.strata.core.data.SettingsRepository
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.core.util.primaryLocale
import dev.cluvex.strata.feature.explorer.ExplorerViewModel
import dev.cluvex.strata.ui.LocalSettings
import dev.cluvex.strata.ui.LocalUiDensity
import dev.cluvex.strata.ui.i18n.AppLocales
import dev.cluvex.strata.ui.theme.StrataTheme
import java.io.File
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class PickerActivity : FragmentActivity() {

    companion object {
        const val EXTRA_MODE = "picker_mode"
        const val EXTRA_MIME = "picker_mime"
        const val EXTRA_INITIAL_PATH = "picker_initial_path"
        const val EXTRA_SUGGESTED_NAME = "picker_suggested_name"
        const val EXTRA_PATHS = "picker_paths"
        const val EXTRA_URIS = "picker_uris"
    }

    private val vm: ExplorerViewModel by viewModels { ExplorerViewModel.factory(application) }

    private var mode: PickerMode = PickerMode.FILE
    private var initialPath: String? = null
    private var suggestedName: String = ""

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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Formatters.locale = resources.configuration.primaryLocale()
        mode = intent.getStringExtra(EXTRA_MODE)
            ?.let { runCatching { PickerMode.valueOf(it) }.getOrNull() }
            ?: PickerMode.FILE
        initialPath = intent.getStringExtra(EXTRA_INITIAL_PATH)?.takeIf { it.isNotBlank() }
        suggestedName = intent.getStringExtra(EXTRA_SUGGESTED_NAME).orEmpty()

        val settingsRepo = SettingsRepository(applicationContext)
        val settingsFlow = settingsRepo.settings.catch { emit(StrataSettings()) }
        val initial = runBlocking { withTimeoutOrNull(500) { settingsFlow.first() } } ?: StrataSettings()

        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = initial)
            StrataTheme(appearance = settings.appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(
                        LocalUiDensity provides settings.uiDensity,
                        LocalSettings provides settings,
                    ) {
                        PickerScreen(
                            vm = vm,
                            mode = mode,
                            initialPath = initialPath ?: defaultPath(),
                            suggestedName = suggestedName,
                            mimeFilter = intent.getStringExtra(EXTRA_MIME),
                            onCancel = { finish() },
                            onPicked = ::finishWith,
                        )
                    }
                }
            }
        }
    }

    private fun defaultPath(): String {
        val external = Environment.getExternalStorageDirectory()?.absolutePath
        return external?.takeIf { File(it).isDirectory } ?: filesDir.absolutePath
    }

    private fun finishWith(paths: List<String>) {
        val selected = paths.filter { it.isNotBlank() }
        if (selected.isEmpty()) return
        val result = Intent().apply {
            putExtra(EXTRA_MODE, mode.name)
            putStringArrayListExtra(EXTRA_PATHS, ArrayList(selected))
        }
        if (mode != PickerMode.DIRECTORY) {
            val uris = selected.mapNotNull { path ->
                runCatching {
                    FileProvider.getUriForFile(this@PickerActivity, "${packageName}.fileprovider", File(path))
                }.getOrNull()
            }
            if (uris.isEmpty()) return
            result.putParcelableArrayListExtra(EXTRA_URIS, ArrayList(uris))
            result.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            val clip = ClipData.newRawUri("", uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            result.clipData = clip
        }
        setResult(RESULT_OK, result)
        finish()
    }
}
