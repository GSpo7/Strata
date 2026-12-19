package dev.cluvex.strata.core.apk.install

import android.os.Build
import dev.cluvex.strata.core.dhizuku.DhizukuBridge
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.shizuku.ShizukuManager

enum class InstallBackend {
    Session,
    Root,
    Shizuku,
    Dhizuku;

    val needsPrivilege: Boolean get() = this != Session
}

val PRIVILEGED_BACKENDS: List<InstallBackend> =
    listOf(InstallBackend.Root, InstallBackend.Shizuku, InstallBackend.Dhizuku)

data class BackendAvailability(
    val backend: InstallBackend,
    val available: Boolean,
    val reason: String? = null,
)

data class InstallPolicy(
    val enabled: Set<InstallBackend> = emptySet(),

    val priority: List<InstallBackend> = PRIVILEGED_BACKENDS,
    val verifyBeforeInstall: Boolean = true,
) {

    fun resolve(availability: Map<InstallBackend, BackendAvailability>): InstallBackend {
        val ordered = (priority + PRIVILEGED_BACKENDS).distinct()
        for (backend in ordered) {
            if (backend !in enabled) continue
            if (availability[backend]?.available == true) return backend
        }
        return InstallBackend.Session
    }
}

data class ThirdPartyInstaller(
    val enabled: Boolean,
    val packageName: String,
) {
    val active: Boolean get() = enabled && packageName.isNotBlank()
}

object InstallAccess {
    fun thirdPartyOf(settings: dev.cluvex.strata.core.data.StrataSettings): ThirdPartyInstaller =
        ThirdPartyInstaller(
            enabled = settings.useThirdPartyInstaller,
            packageName = settings.thirdPartyInstallerPackage,
        )

    fun probe(): Map<InstallBackend, BackendAvailability> {
        val root = RootManager.isGranted
        val shizuku = ShizukuManager.isReady
        val dhizuku = DhizukuBridge.isReady

        return mapOf(
            InstallBackend.Session to BackendAvailability(InstallBackend.Session, true),
            InstallBackend.Root to BackendAvailability(
                InstallBackend.Root,
                available = root,
                reason = if (root) null else tr(R.string.install_reason_root_denied),
            ),
            InstallBackend.Shizuku to BackendAvailability(
                InstallBackend.Shizuku,
                available = shizuku,
                reason = when (ShizukuManager.state.value) {
                    ShizukuManager.Status.READY -> null
                    ShizukuManager.Status.NOT_RUNNING ->
                        if (ShizukuManager.isInstalled) tr(R.string.install_reason_shizuku_not_running) else tr(R.string.install_reason_shizuku_not_installed)
                    ShizukuManager.Status.NEEDS_PERMISSION -> tr(R.string.install_reason_shizuku_denied)
                },
            ),
            InstallBackend.Dhizuku to BackendAvailability(
                InstallBackend.Dhizuku,
                available = dhizuku,
                reason = if (Build.VERSION.SDK_INT < 26) {
                    tr(R.string.install_reason_dhizuku_android)
                } else {
                    when (DhizukuBridge.state.value) {
                        DhizukuBridge.Status.READY -> null
                        DhizukuBridge.Status.UNAVAILABLE -> tr(R.string.install_reason_dhizuku_unavailable)
                        DhizukuBridge.Status.NEEDS_PERMISSION, DhizukuBridge.Status.DENIED ->
                            tr(R.string.install_reason_dhizuku_denied)
                    }
                },
            ),
        )
    }

    fun policyOf(settings: dev.cluvex.strata.core.data.StrataSettings): InstallPolicy {
        val enabled = buildSet {
            if (settings.installWithRoot) add(InstallBackend.Root)
            if (settings.installWithShizuku) add(InstallBackend.Shizuku)
            if (settings.installWithDhizuku) add(InstallBackend.Dhizuku)
        }
        return InstallPolicy(
            enabled = enabled,
            priority = settings.installPriority,
            verifyBeforeInstall = settings.verifyBeforeInstall,
        )
    }
}
