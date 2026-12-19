package dev.cluvex.strata.feature.picker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

enum class PickerMode { FILE, FILES, DIRECTORY, SAVE }

data class PickerResult(
    val mode: PickerMode,
    val paths: List<String>,
    val uris: List<Uri>,
) {
    val uri: Uri? get() = uris.firstOrNull()

    companion object {
        internal fun from(intent: Intent?): PickerResult? {
            if (intent == null) return null
            val mode = intent.getStringExtra(PickerActivity.EXTRA_MODE)
                ?.let { runCatching { PickerMode.valueOf(it) }.getOrNull() }
                ?: return null
            val paths = intent.getStringArrayListExtra(PickerActivity.EXTRA_PATHS).orEmpty()
            @Suppress("DEPRECATION")
            val uris = intent.getParcelableArrayListExtra<Uri>(PickerActivity.EXTRA_URIS).orEmpty()
            if (paths.isEmpty() && uris.isEmpty()) return null
            return PickerResult(mode, paths, uris)
        }
    }
}

class StrataPickerLauncher(
    private val context: Context,
    private val launcher: ActivityResultLauncher<Intent>,
) {
    fun open(mime: String = "*/*", initialPath: String? = null) {
        launch(PickerMode.FILE, mime, initialPath, null)
    }

    fun openMultiple(mime: String = "*/*", initialPath: String? = null) {
        launch(PickerMode.FILES, mime, initialPath, null)
    }

    fun directory(initialPath: String? = null) {
        launch(PickerMode.DIRECTORY, "*/*", initialPath, null)
    }

    fun save(suggestedName: String, mime: String = "*/*", initialPath: String? = null) {
        launch(PickerMode.SAVE, mime, initialPath, suggestedName)
    }

    private fun launch(mode: PickerMode, mime: String, initialPath: String?, suggestedName: String?) {
        val intent = Intent(context, PickerActivity::class.java).apply {
            putExtra(PickerActivity.EXTRA_MODE, mode.name)
            putExtra(PickerActivity.EXTRA_MIME, mime)
            initialPath?.let { putExtra(PickerActivity.EXTRA_INITIAL_PATH, it) }
            suggestedName?.let { putExtra(PickerActivity.EXTRA_SUGGESTED_NAME, it) }
        }
        launcher.launch(intent)
    }
}

@Composable
fun rememberStrataPicker(onResult: (PickerResult) -> Unit): StrataPickerLauncher {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            PickerResult.from(result.data)?.let(callback)
        }
    }
    return remember(context, launcher) { StrataPickerLauncher(context, launcher) }
}
