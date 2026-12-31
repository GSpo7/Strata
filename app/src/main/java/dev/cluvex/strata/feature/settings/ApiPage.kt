package dev.cluvex.strata.feature.settings

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.cluvex.strata.R
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.i18n.trPlural
import dev.cluvex.strata.ui.rememberTextClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ApiPermissionState(
    val storage: Boolean,
    val overlay: Boolean,
    val background: Boolean,
    val appList: Boolean,
)

private const val MIUI_APP_LIST_PERMISSION = "com.android.permission.GET_INSTALLED_APPS"
private val POLICY_VALUES = listOf("ASK", "ALLOW", "DENY")
private val APP_POLICY_VALUES = listOf("DEFAULT", "ASK", "ALLOW", "DENY")

@Composable
fun ApiPage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = rememberTextClipboard()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(readPermissionState(context)) }
    var copied by remember { mutableStateOf(false) }
    var showApps by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val popupRom = remember { vendorPopupRom() }
    var popupGranted by remember { mutableStateOf(popupRom?.let { vendorPopupGranted(context, it) } ?: true) }
    LifecycleResumeEffect(Unit) {
        state = readPermissionState(context)
        popupGranted = popupRom?.let { vendorPopupGranted(context, it) } ?: true
        onPauseOrDispose { }
    }
    val authority = "${context.packageName}.api"
    val appListPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        state = readPermissionState(context)
    }
    BackHandler(enabled = showApps) { showApps = false }
    if (showApps) {
        ApiAppPoliciesPage(settings, act, onBack = { showApps = false })
        return
    }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_page_api),
        onBack = onBack,
        subtitle = stringResource(R.string.settings_api_subtitle),
    ) {
        SettingsGroup(stringResource(R.string.api_group_general)) {
            switch(
                title = tr(R.string.api_master_title),
                checked = settings.apiEnabled,
                onChange = { v -> act.run { setApiEnabled(v) } },
                summary = tr(R.string.api_master_summary),
                icon = Icons.Rounded.Security,
            )
        }
        SettingsGroup(stringResource(R.string.api_group_permissions)) {
            PermissionRow(
                title = tr(R.string.api_perm_storage),
                granted = state.storage,
                onOpen = {
                    openIntent(
                        context,
                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                },
            )
            PermissionRow(
                title = tr(R.string.api_perm_overlay),
                granted = state.overlay,
                onOpen = {
                    openIntent(
                        context,
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                },
            )
            PermissionRow(
                title = tr(R.string.api_perm_background),
                granted = state.background,
                onOpen = {
                    openIntent(
                        context,
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    )
                },
            )
            PermissionRow(
                title = tr(R.string.api_perm_applist),
                granted = state.appList,
                onOpen = { openAppListSettings(context) },
                onRequest = { appListPermission.launch(MIUI_APP_LIST_PERMISSION) },
                footer = tr(R.string.api_perm_applist_note),
            )
            if (popupRom != null) {
                PermissionRow(
                    title = tr(R.string.api_perm_background_popup),
                    granted = popupGranted,
                    onOpen = { openVendorPopupSettings(context, popupRom) },
                    footer = tr(R.string.api_perm_background_popup_note),
                )
            }
        }
        SettingsGroup(stringResource(R.string.api_group_usage), footer = tr(R.string.api_usage_footer)) {
            custom(title = tr(R.string.api_usage_provider), icon = Icons.Rounded.Info) {
                Text(authority, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            val adb = tr(R.string.api_sample_adb, authority)
            val app = tr(R.string.api_sample_app, authority)
            custom(title = tr(R.string.api_sample_adb_title), icon = Icons.Rounded.Android) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            adb,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            clipboard.setText(adb)
                            copied = true
                        }) { Text(tr(R.string.common_copy)) }
                        if (copied) {
                            Text(
                                tr(R.string.explorer_base64_copied),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            custom(title = tr(R.string.api_sample_app_title), icon = Icons.Rounded.ContentCopy) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        app,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            custom(
                title = tr(R.string.api_self_test),
                summary = if (settings.apiEnabled) null else tr(R.string.api_self_test_enable_first),
                icon = Icons.Rounded.Security,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        enabled = settings.apiEnabled && !testing,
                        onClick = {
                            if (testing) return@TextButton
                            testing = true
                            testResult = null
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { runApiSelfTest(context, authority) }
                                testing = false
                                testResult = result
                            }
                        },
                    ) { Text(tr(R.string.api_self_test)) }
                    if (testing) {
                        Text(tr(R.string.api_self_test_running), style = MaterialTheme.typography.bodySmall)
                    }
                    testResult?.let { result ->
                        Text(
                            result,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.startsWith(tr(R.string.api_self_test_ok))) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        SettingsGroup(
            title = tr(R.string.api_group_policies),
            footer = tr(R.string.api_policies_footer),
        ) {
            custom(
                title = tr(R.string.api_default_policy_label),
                summary = tr(R.string.api_default_policy_note),
                icon = Icons.Rounded.Security,
            ) {
                PolicySpinner(
                    current = settings.apiDefaultPolicy,
                    options = POLICY_VALUES,
                    label = { tr(policyLabel(it)) },
                    onSelect = { value -> act.run { setApiDefaultPolicy(value) } },
                )
            }
            link(
                tr(R.string.api_app_policies_title),
                summary = trPlural(
                    R.plurals.api_policy_overrides,
                    settings.apiPolicies.size,
                    settings.apiPolicies.size,
                ),
                icon = Icons.Rounded.Android,
                onClick = { showApps = true },
            )
        }
    }
}

@Composable
private fun ApiAppPoliciesPage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    val context = LocalContext.current
    val permissionState = remember { readPermissionState(context) }
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                pm.getInstalledApplications(0)
                    .map { AppEntry(it.packageName, appLabel(context, it.packageName)) }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.api_app_policies_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item(key = "default") {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Text(
                        stringResource(R.string.api_default_policy_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!permissionState.appList) {
                        Text(
                            stringResource(R.string.api_apps_need_permission),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    PolicySpinner(
                        current = settings.apiDefaultPolicy,
                        options = POLICY_VALUES,
                        label = { tr(policyLabel(it)) },
                        onSelect = { value -> act.run { setApiDefaultPolicy(value) } },
                    )
                }
            }
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.apps_search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.apps_close_search))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            val list = apps
            val shown = list?.filter {
                val q = query.trim()
                q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
            }
            if (list == null) {
                item(key = "loading") {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Text(
                            stringResource(R.string.api_apps_loading),
                            modifier = Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else if (shown.isNullOrEmpty()) {
                item(key = "nomatch") {
                    Text(
                        stringResource(R.string.search_nothing_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else {
                items(shown, key = { it.packageName }) { app ->
                    val policy = settings.apiPolicies[app.packageName]
                    AppPolicyRow(
                        app = app,
                        current = policy ?: "DEFAULT",
                        defaultPolicy = settings.apiDefaultPolicy,
                        icon = iconCache[app.packageName],
                        iconCache = iconCache,
                        onSelect = { value ->
                            act.run {
                                setApiPolicy(app.packageName, if (value == "DEFAULT") null else value)
                            }
                        },
                    )
                }
            }
        }
    }
}

private data class AppEntry(val packageName: String, val label: String)

@Composable
private fun AppPolicyRow(
    app: AppEntry,
    current: String,
    defaultPolicy: String,
    icon: ImageBitmap?,
    iconCache: MutableMap<String, ImageBitmap>,
    onSelect: (String) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(app.packageName) {
        if (icon == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(app.packageName)
                    drawable.toBitmap(96, 96, Bitmap.Config.ARGB_8888).asImageBitmap()
                }.getOrNull()
            }
            if (loaded != null) iconCache[app.packageName] = loaded
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
        } else {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Android, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PolicySpinner(
            current = current,
            options = APP_POLICY_VALUES,
            label = { value ->
                if (value == "DEFAULT") {
                    tr(R.string.api_policy_follow_default, tr(policyLabel(defaultPolicy)))
                } else {
                    tr(policyLabel(value))
                }
            },
            onSelect = onSelect,
        )
    }
}

@Composable
private fun PolicySpinner(
    current: String,
    options: List<String>,
    label: (String) -> String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(label(current), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

private fun policyLabel(policy: String): Int = when (policy) {
    "ALLOW" -> R.string.api_policy_allow
    "DENY" -> R.string.api_policy_deny
    else -> R.string.api_policy_ask
}

private fun runApiSelfTest(context: Context, authority: String): String {
    val uri = Uri.parse("content://$authority")
    val resolver = context.contentResolver
    val failed = context.getString(R.string.api_self_test_failed, "")
    return runCatching {
        val ping = resolver.call(uri, "ping", null, null)
            ?: return@runCatching failed + "no response"
        if (ping.getBoolean("ok") != true) {
            return@runCatching context.getString(R.string.api_self_test_failed, ping.getString("error") ?: "no response")
        }
        val path = File(context.cacheDir, "strata-api-self-test.txt").absolutePath
        val write = Bundle().apply {
            putString("path", path)
            putString("data", "strata-api-ok")
            putString("encoding", "text")
        }
        val written = resolver.call(uri, "write", null, write)
        if (written?.getBoolean("ok") != true) {
            return@runCatching context.getString(R.string.api_self_test_failed, written?.getString("error") ?: "write failed")
        }
        val read = Bundle().apply {
            putString("path", path)
            putLong("limit", 64L)
        }
        val result = resolver.call(uri, "read", null, read)
        val encoded = result?.getString("result")
        if (result?.getBoolean("ok") != true || encoded.isNullOrEmpty()) {
            return@runCatching context.getString(R.string.api_self_test_failed, result?.getString("error") ?: "read failed")
        }
        val text = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        resolver.call(uri, "delete", null, Bundle().apply { putString("path", path) })
        File(path).delete()
        if (text != "strata-api-ok") {
            return@runCatching context.getString(R.string.api_self_test_failed, "content mismatch")
        }
        context.getString(R.string.api_self_test_ok)
    }.getOrElse { error ->
        context.getString(R.string.api_self_test_failed, error.message ?: error.javaClass.simpleName)
    }
}

private fun SettingsGroupScope.PermissionRow(
    title: String,
    granted: Boolean,
    onOpen: () -> Unit,
    onRequest: (() -> Unit)? = null,
    footer: String? = null,
) {
    custom(
        title = title,
        summary = tr(if (granted) R.string.api_granted else R.string.api_not_granted),
        icon = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
        tint = if (granted) Tint.TERTIARY else Tint.SECONDARY,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onRequest != null) {
                    TextButton(onClick = onRequest) { Text(tr(R.string.api_request_permission)) }
                }
                TextButton(onClick = onOpen) { Text(tr(R.string.api_open_settings)) }
            }
            if (footer != null) {
                Text(footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

private fun readPermissionState(context: Context): ApiPermissionState {
    val pkg = context.packageName
    val storage = if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
    val overlay = Settings.canDrawOverlays(context)
    val background = runCatching {
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoring = pm.isIgnoringBatteryOptimizations(pkg)
        val am = context.getSystemService(ActivityManager::class.java)
        val restricted = am?.isBackgroundRestricted == true
        val ops = context.getSystemService(AppOpsManager::class.java)
        val runAny = runCatching {
            ops.checkOpNoThrow("android:run_any_in_background", Process.myUid(), pkg) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
        ignoring || (!restricted && runAny)
    }.getOrDefault(false)
    val appList = runCatching {
        val pm = context.packageManager
        val declared = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS).requestedPermissions
            ?.contains(MIUI_APP_LIST_PERMISSION) == true
        if (declared) {
            context.checkSelfPermission(MIUI_APP_LIST_PERMISSION) == PackageManager.PERMISSION_GRANTED
        } else {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val opAllowed = ops.checkOpNoThrow("android:get_installed_apps", Process.myUid(), pkg) == AppOpsManager.MODE_ALLOWED
            val queryAllowed = context.checkSelfPermission(Manifest.permission.QUERY_ALL_PACKAGES) == PackageManager.PERMISSION_GRANTED
            opAllowed || queryAllowed
        }
    }.getOrDefault(false)
    return ApiPermissionState(storage, overlay, background, appList)
}

private fun openIntent(context: Context, primary: Intent, fallback: Intent? = null) {
    val started = runCatching {
        context.startActivity(primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (!started && fallback != null) {
        runCatching { context.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

private enum class VendorPopupRom { XIAOMI, OPPO, VIVO, HUAWEI }

private fun vendorPopupRom(): VendorPopupRom? {
    val id = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
    return when {
        id.contains("xiaomi") || id.contains("redmi") || id.contains("poco") -> VendorPopupRom.XIAOMI
        id.contains("oppo") || id.contains("realme") || id.contains("oneplus") -> VendorPopupRom.OPPO
        id.contains("vivo") || id.contains("iqoo") -> VendorPopupRom.VIVO
        id.contains("huawei") || id.contains("honor") -> VendorPopupRom.HUAWEI
        else -> null
    }
}

private fun vendorPopupGranted(context: Context, rom: VendorPopupRom): Boolean {
    val allowed = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return@runCatching null
        val method = AppOpsManager::class.java.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
        val result = method.invoke(ops, 10021, Process.myUid(), context.packageName) as? Int
        if (result == null) null else result == AppOpsManager.MODE_ALLOWED
    }.getOrNull()
    return allowed ?: Settings.canDrawOverlays(context)
}

private fun openVendorPopupSettings(context: Context, rom: VendorPopupRom) {
    val pkg = context.packageName
    val candidates = when (rom) {
        VendorPopupRom.XIAOMI -> listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", pkg)
                putExtra("extra_package_name", pkg)
                putExtra("extra_package_label", appLabel(context, pkg))
            },
        )
        VendorPopupRom.OPPO -> listOf(
            Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.PermissionAppListActivity")),
            Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
        )
        VendorPopupRom.VIVO -> listOf(
            Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")),
            Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
        )
        VendorPopupRom.HUAWEI -> listOf(
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity")),
        )
    }
    for (intent in candidates) {
        val started = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (started) return
    }
    openIntent(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
}

private fun openAppListSettings(context: Context) {
    val pkg = context.packageName
    val miui = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
        putExtra("extra_pkgname", pkg)
        putExtra("extra_package_name", pkg)
        putExtra("extra_package_label", appLabel(context, pkg))
    }
    val started = runCatching { context.startActivity(miui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!started) {
        openIntent(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
        )
    }
}
