package dev.cluvex.strata.core.api

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import dev.cluvex.strata.BuildConfig
import dev.cluvex.strata.core.data.SettingsRepository
import dev.cluvex.strata.feature.api.ApiPermissionActivity
import dev.cluvex.strata.feature.api.ApiPermissionOverlay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.UUID

class StrataApiProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = context ?: return error("No context")
        val settings = runBlocking { runCatching { SettingsRepository(context).settings.first() }.getOrNull() }
            ?: return error("Settings unavailable")
        if (!settings.apiEnabled) return error("API is disabled in Strata settings")
        val callerUid = Binder.getCallingUid()
        val callerPackage = callerPackage(context, callerUid)
        if (callerUid != android.os.Process.myUid() && callerPackage != context.packageName) {
            val policy = settings.apiPolicies[callerPackage] ?: settings.apiDefaultPolicy
            when (policy) {
                "DENY" -> return error("Denied by policy for $callerPackage")
                "ALLOW" -> Unit
                else -> {
                    val granted = requestPermission(context, callerPackage, callerUid, method, arg)
                    if (!granted) return error("Permission denied by user for $callerPackage")
                }
            }
        }
        if (method !in ApiFileOps.METHODS) return error("Unknown method: $method")
        return runBlocking { ApiFileOps.handle(context, method, arg, extras) }
    }

    private fun callerPackage(context: Context, uid: Int): String {
        val packages = context.packageManager.getPackagesForUid(uid)
        return packages?.firstOrNull() ?: "uid:$uid"
    }

    private fun requestPermission(
        context: Context,
        packageName: String,
        uid: Int,
        method: String,
        arg: String?,
    ): Boolean {
        val label = runCatching {
            val pm = context.packageManager
            val appUid = if (packageName.startsWith("uid:")) uid else uid
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
        val id = UUID.randomUUID().toString()
        val pending = ApiPermissionBroker.create(id)
        val intent = Intent(context, ApiPermissionActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
            .putExtra(ApiPermissionActivity.EXTRA_REQUEST_ID, id)
            .putExtra(ApiPermissionActivity.EXTRA_PACKAGE, packageName)
            .putExtra(ApiPermissionActivity.EXTRA_LABEL, label)
            .putExtra(ApiPermissionActivity.EXTRA_OPERATION, listOfNotNull(method, arg).joinToString(" "))
        val overlay = ApiPermissionOverlay.show(
            context,
            id,
            label,
            packageName,
            listOfNotNull(method, arg).joinToString(" "),
            timeoutSeconds = 90,
        ) { allow, remember -> ApiPermissionBroker.resolve(id, allow, remember) }
        if (!overlay) {
            val started = runCatching { context.startActivity(intent) }.isSuccess
            if (!started) {
                ApiPermissionBroker.cancel(id)
                return false
            }
        }
        val (allow, remember) = ApiPermissionBroker.await(id, pending, 90)
        if (allow && remember) {
            runBlocking {
                runCatching { SettingsRepository(context).setApiPolicy(packageName, "ALLOW") }
            }
        }
        return allow
    }

    private fun error(message: String): Bundle = Bundle().apply {
        putBoolean("ok", false)
        putString("error", message)
        putString("version", BuildConfig.VERSION_NAME)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
