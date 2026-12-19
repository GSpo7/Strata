package dev.cluvex.strata.core.dhizuku

import android.app.admin.DevicePolicyManager
import android.os.Build
import android.content.Context
import android.content.pm.PackageManager
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object DhizukuBridge {

    enum class Status { UNAVAILABLE, NEEDS_PERMISSION, DENIED, READY }

    private val _state = MutableStateFlow(Status.UNAVAILABLE)
    val state: StateFlow<Status> = _state.asStateFlow()
    val isReady: Boolean get() = _state.value == Status.READY

    @Volatile private var appContext: Context? = null
    @Volatile private var initialized = false
    @Volatile private var delegated = false

    fun init(context: Context) {
        appContext = context.applicationContext
        if (Build.VERSION.SDK_INT < 26) {
            initialized = false
            refresh()
            return
        }
        initialized = runCatching { Dhizuku.init(context.applicationContext) }.getOrDefault(false)
        refresh()
    }

    fun refresh() {
        _state.value = when {
            !initialized -> Status.UNAVAILABLE
            isPermissionGranted() -> Status.READY
            _state.value == Status.DENIED -> Status.DENIED
            else -> Status.NEEDS_PERMISSION
        }
        if (_state.value != Status.READY) delegated = false
    }

    private fun isPermissionGranted(): Boolean =
        runCatching { Dhizuku.isPermissionGranted() }.getOrDefault(false)

    suspend fun ensurePermission(): Boolean {
        if (!initialized) return false
        if (isPermissionGranted()) { refresh(); return true }

        val granted = suspendCancellableCoroutine { cont ->
            val listener = object : DhizukuRequestPermissionListener() {
                override fun onRequestPermission(grantResult: Int) {
                    if (cont.isActive) cont.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                }
            }
            runCatching { Dhizuku.requestPermission(listener) }.onFailure {
                if (cont.isActive) cont.resume(false)
            }
        }
        if (granted) {
            refresh()
        } else if (initialized) {
            delegated = false
            _state.value = Status.DENIED
        }
        return granted
    }

    fun clearDenied() {
        if (_state.value != Status.DENIED) return
        _state.value = if (initialized) Status.NEEDS_PERMISSION else Status.UNAVAILABLE
    }

    fun ensurePackageDelegation(): Boolean {
        if (!initialized) return false
        if (delegated) return true
        if (!isPermissionGranted()) return false

        val version = runCatching { Dhizuku.getVersionCode() }.getOrDefault(0)
        if (version < 5) return false

        return runCatching {
            Dhizuku.setDelegatedScopes(arrayOf(DevicePolicyManager.DELEGATION_PACKAGE_ACCESS))
            delegated = true
            true
        }.getOrDefault(false)
    }

    fun devicePolicyManager(): DevicePolicyManager? {
        val ctx = appContext ?: return null
        return runCatching {
            ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        }.getOrNull()
    }

    fun setPackagesSuspended(packages: Array<String>, suspended: Boolean): String? {
        if (!ensurePackageDelegation()) return "delegation unavailable"
        val dpm = devicePolicyManager() ?: return "device policy manager unavailable"
        return runCatching {
            dpm.setPackagesSuspended(null, packages, suspended)
        }.fold(
            onSuccess = { null },
            onFailure = { it.message ?: it.javaClass.simpleName },
        )
    }

    fun setApplicationHidden(pkg: String, hidden: Boolean): String? {
        if (!ensurePackageDelegation()) return "delegation unavailable"
        val dpm = devicePolicyManager() ?: return "device policy manager unavailable"
        return runCatching {
            val ok = dpm.setApplicationHidden(null as android.content.ComponentName?, pkg, hidden)
            if (ok) null else "setApplicationHidden returned false"
        }.getOrElse { it.message ?: it.javaClass.simpleName }
    }

    fun isApplicationHidden(pkg: String): Boolean {
        val dpm = devicePolicyManager() ?: return false
        return runCatching { dpm.isApplicationHidden(null as android.content.ComponentName?, pkg) }.getOrDefault(false)
    }

    fun isSuspended(context: Context, pkg: String): Boolean = runCatching {
        val info = context.packageManager.getApplicationInfo(pkg, 0)
        (info.flags and android.content.pm.ApplicationInfo.FLAG_SUSPENDED) != 0
    }.getOrDefault(false)
}