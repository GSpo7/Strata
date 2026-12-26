package dev.cluvex.strata.feature.api

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import dev.cluvex.strata.R
import dev.cluvex.strata.core.api.ApiPermissionBroker
import dev.cluvex.strata.ui.i18n.AppLocales

class ApiPermissionActivity : Activity() {

    companion object {
        const val EXTRA_REQUEST_ID = "request_id"
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_LABEL = "label"
        const val EXTRA_OPERATION = "operation"
    }

    private var requestId: String? = null
    private var resolved = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val label = intent.getStringExtra(EXTRA_LABEL).orEmpty().ifBlank { packageName }
        val operation = intent.getStringExtra(EXTRA_OPERATION).orEmpty()
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.api_request_title))
            .setMessage(getString(R.string.api_request_message, label, packageName, operation))
            .setPositiveButton(R.string.api_request_allow_once) { _, _ -> finishWith(true, false) }
            .setNeutralButton(R.string.api_request_allow_always) { _, _ -> finishWith(true, true) }
            .setNegativeButton(R.string.api_request_deny) { _, _ -> finishWith(false, false) }
            .setOnCancelListener { finishWith(false, false) }
            .create()
        dialog.setOnDismissListener { if (!resolved) finishWith(false, false) }
        dialog.show()
    }

    private fun finishWith(allow: Boolean, remember: Boolean) {
        if (resolved) return
        resolved = true
        requestId?.let { ApiPermissionBroker.resolve(it, allow, remember) }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!resolved) requestId?.let { ApiPermissionBroker.cancel(it) }
    }
}
