package dev.cluvex.strata.feature.plugin

import android.os.Bundle
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.cluvex.strata.R
import dev.cluvex.strata.core.plugin.PluginRuntime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginScreenHost(
    pluginId: String,
    screenId: String,
    title: String,
    args: Bundle?,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val revision = PluginRuntime.revision
    val entry = remember(pluginId, screenId, revision) { PluginRuntime.screen(pluginId, screenId) }
    val resolvedTitle = entry?.title ?: title
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(resolvedTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        if (entry == null) {
            Text(
                stringResource(R.string.plugin_mgr_screen_missing),
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    runCatching { entry.createView(ctx, args) }.getOrElse { error ->
                        TextView(ctx).apply { text = error.message ?: error.javaClass.simpleName }
                    }
                },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        }
    }
}
