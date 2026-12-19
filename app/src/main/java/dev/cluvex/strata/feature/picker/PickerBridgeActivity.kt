package dev.cluvex.strata.feature.picker

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity

/**
 * Receives document-picker requests from other apps and forwards the selected files
 * as content URIs. The picker UI itself stays internal to the app.
 */
class PickerBridgeActivity : FragmentActivity() {

    private var requestAction: String? = null

    override fun attachBaseContext(newBase: Context) {
        val wrapped = dev.cluvex.strata.ui.i18n.AppLocales.wrap(newBase)
        super.attachBaseContext(
            if (dev.cluvex.strata.core.plugin.PluginRuntime.hasTextOverrides(wrapped)) {
                dev.cluvex.strata.core.plugin.PluginContext(wrapped)
            } else {
                wrapped
            },
        )
    }

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val picked = PickerResult.from(result.data)
        val uris = picked?.uris.orEmpty()
        if (result.resultCode != Activity.RESULT_OK || uris.isEmpty()) {
            setResult(Activity.RESULT_CANCELED)
        } else {
            val first = uris.first()
            setResult(
                Activity.RESULT_OK,
                Intent().apply {
                    data = first
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (requestAction == Intent.ACTION_OPEN_DOCUMENT) {
                        addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }
                    if (uris.size > 1) {
                        clipData = ClipData.newRawUri("", first).apply {
                            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                        }
                    }
                },
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            finish()
            return
        }
        val action = intent?.action
        requestAction = action
        if (action != Intent.ACTION_GET_CONTENT && action != Intent.ACTION_OPEN_DOCUMENT) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        val multiple = intent?.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false) == true
        val requestedType = intent?.type
        val request = Intent(this, PickerActivity::class.java).apply {
            putExtra(PickerActivity.EXTRA_MODE, if (multiple) PickerMode.FILES.name else PickerMode.FILE.name)
            requestedType?.takeIf { it.isNotBlank() }?.let { putExtra(PickerActivity.EXTRA_MIME, it) }
        }
        runCatching { picker.launch(request) }.onFailure {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }
}
