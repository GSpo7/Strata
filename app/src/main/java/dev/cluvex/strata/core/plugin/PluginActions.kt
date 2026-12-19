package dev.cluvex.strata.core.plugin

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.open.Opener
import dev.cluvex.strata.core.util.IntentUtils
import java.io.File
import java.util.Locale

object PluginActionExecutor {
    fun open(
        context: Context,
        item: FileItem,
        pluginId: String,
        handler: PluginOpen,
        onBuiltIn: (Opener) -> Unit,
        onScreen: (String, String, Bundle?) -> Boolean,
    ): Boolean = when (handler.type.lowercase(Locale.ROOT)) {
        "builtin" -> {
            val opener = handler.opener?.let { raw ->
                runCatching { Opener.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()
            }
            if (opener == null) false else {
                onBuiltIn(opener)
                true
            }
        }
        "intent" -> {
            val uri = IntentUtils.contentUri(context, item)
            if (uri == null) false else {
                val intent = Intent(handler.action?.takeIf { it.isNotBlank() } ?: Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, handler.mime?.takeIf { it.isNotBlank() } ?: IntentUtils.mimeType(item))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    handler.targetPackage?.takeIf { it.isNotBlank() }?.let { setPackage(it) }
                    handler.component?.takeIf { it.isNotBlank() }?.let { raw ->
                        ComponentName.unflattenFromString(raw)?.let { component = it }
                    }
                }
                runCatching { context.startActivity(intent) }.isSuccess
            }
        }
        "screen" -> {
            val screen = handler.screen?.takeIf { it.isNotBlank() } ?: return false
            onScreen(pluginId, screen, fileArguments(item, IntentUtils.contentUri(context, item)))
        }
        else -> false
    }

    fun fileArguments(item: FileItem, uri: Uri? = null): Bundle = Bundle().apply {
        putString("path", item.path)
        putString("name", item.name)
        putString("mime", IntentUtils.mimeType(item))
        putString("extension", item.extension)
        uri?.let { putString("uri", it.toString()) }
    }

    fun runUninstallOperations(context: Context, pluginId: String, operations: List<PluginOperation>): List<String> {
        if (operations.isEmpty()) return emptyList()
        val failures = ArrayList<String>()
        for (operation in operations) {
            runCatching { runOperation(context, pluginId, operation) }
                .onFailure { failures += "${operation.type}: ${it.message ?: it.javaClass.simpleName}" }
        }
        return failures
    }

    private fun runOperation(context: Context, pluginId: String, operation: PluginOperation) {
        when (operation.type) {
            "delete" -> {
                val raw = operation.path ?: return
                val base = context.filesDir.canonicalFile
                val target = File(base, raw).canonicalFile
                if (target != base && target.path.startsWith(base.path + File.separator)) {
                    if (target.exists()) target.deleteRecursively()
                }
            }
            "broadcast" -> {
                val intent = Intent(operation.action ?: "").applyIntent(pluginId, operation)
                intent.putExtras(bundleOf(operation.extras))
                context.sendBroadcast(intent)
            }
            "start" -> {
                val uri = operation.uri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                val intent = Intent(operation.action?.takeIf { it.isNotBlank() } ?: Intent.ACTION_VIEW)
                    .applyIntent(pluginId, operation)
                if (uri != null) {
                    if (operation.mime.isNullOrBlank()) intent.setData(uri) else intent.setDataAndType(uri, operation.mime)
                }
                intent.putExtras(bundleOf(operation.extras))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (uri != null) intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(intent) }
            }
        }
    }

    private fun Intent.applyIntent(pluginId: String, operation: PluginOperation): Intent {
        operation.targetPackage?.takeIf { it.isNotBlank() }?.let { setPackage(it) }
        operation.component?.takeIf { it.isNotBlank() }?.let { raw ->
            ComponentName.unflattenFromString(raw)?.let { component = it }
        }
        if (operation.targetPackage.isNullOrBlank() && operation.component.isNullOrBlank()) {
            putExtra("pluginId", pluginId)
        }
        return this
    }

    private fun bundleOf(extras: Map<String, String>): Bundle = Bundle().apply {
        extras.forEach { (key, value) -> putString(key, value) }
    }
}
