package dev.cluvex.strata.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.model.DrawerBoxEntry
import dev.cluvex.strata.core.model.DrawerComponent
import dev.cluvex.strata.core.model.Zoned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val ZONE_RELEASED = 0
private const val ZONE_STOWED = 1

private fun List<DrawerBoxEntry>.toZoned(): Zoned<DrawerComponent> = Zoned(
    listOf(
        filter { !it.stowed }.map { it.component },
        filter { it.stowed }.map { it.component },
    ),
)

private fun Zoned<DrawerComponent>.toEntries(): List<DrawerBoxEntry> = buildList {
    zones.getOrNull(ZONE_RELEASED).orEmpty().forEach { add(DrawerBoxEntry(it, stowed = false)) }
    zones.getOrNull(ZONE_STOWED).orEmpty().forEach { add(DrawerBoxEntry(it, stowed = true)) }
}

private fun iconFor(c: DrawerComponent): ImageVector = when (c) {
    DrawerComponent.LANGUAGES -> Icons.Rounded.Terminal
    DrawerComponent.RUN_COMMAND -> Icons.Rounded.Code
    DrawerComponent.APPS -> Icons.Rounded.Apps
    DrawerComponent.COLOR_PICKER -> Icons.Rounded.Palette
    DrawerComponent.SIGNING_KEYS -> Icons.Rounded.Key
    DrawerComponent.PLUGINS -> Icons.Rounded.Extension
    DrawerComponent.GRAMMAR -> Icons.Rounded.Style
    DrawerComponent.DRAWER_BOX -> Icons.Rounded.Inbox
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DrawerBoxPage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    val persistentScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    var layout by remember { mutableStateOf(settings.drawerBox.toZoned()) }
    var pending by remember { mutableStateOf<Zoned<DrawerComponent>?>(null) }
    
    LaunchedEffect(settings.drawerBox) {
        val waiting = pending
        val incoming = settings.drawerBox.toZoned()
        if (waiting == null || waiting == incoming) {
            layout = incoming
            pending = null
        }
    }

    fun commit(next: Zoned<DrawerComponent>) {
        layout = next
        pending = next
        persistentScope.launch {
            act.repo.setDrawerBox(next.toEntries())
        }
    }

    val caps = listOf(Int.MAX_VALUE, Int.MAX_VALUE)
    val labels: Map<DrawerComponent, String> = DrawerComponent.entries.associateWith { stringResource(it.label) }

    val releasedLabel = stringResource(R.string.drawer_box_zone_released)
    val stowedLabel = stringResource(R.string.drawer_box_zone_stowed)
    val releasedEmpty = stringResource(R.string.settings_drawer_box_released_empty)
    val stowedEmpty = stringResource(R.string.settings_drawer_box_stowed_empty)
    val toStowedFmt = stringResource(R.string.drawer_box_to_stowed)
    val toReleasedFmt = stringResource(R.string.drawer_box_to_released)

    SettingsPageScaffold(
        stringResource(R.string.settings_page_drawer_box),
        onBack,
        subtitle = stringResource(R.string.settings_drawer_box_subtitle),
        scrollState = scroll,
    ) {
        SettingNote(stringResource(R.string.settings_drawer_box_note))

        ZoneEditor(
            zoned = layout,
            caps = caps,
            styles = listOf(
                ZoneStyle(releasedLabel, releasedEmpty, MaterialShapes.Cookie9Sided, Tint.SECONDARY),
                ZoneStyle(stowedLabel, stowedEmpty, MaterialShapes.Cookie6Sided, Tint.TERTIARY),
            ),
            buttons = { zone ->
                if (zone == ZONE_RELEASED) {
                    listOf(
                        ZoneButton(
                            icon = Icons.Rounded.MoveToInbox,
                            description = { name -> toStowedFmt.replace("%1\$s", name) },
                            zone = ZONE_STOWED,
                            atEnd = true,
                        ),
                    )
                } else {
                    listOf(
                        ZoneButton(
                            icon = Icons.Rounded.Outbox,
                            description = { name -> toReleasedFmt.replace("%1\$s", name) },
                            zone = ZONE_RELEASED,
                            atEnd = true,
                        ),
                    )
                }
            },
            label = { labels[it] ?: it.name },
            icon = { iconFor(it) },
            scroll = scroll,
            onPreview = {},
            onChange = { next -> commit(next) },
            onSpill = { /* caps unlimited */ },
        )

        OutlinedButton(
            onClick = {
                val defaults = DrawerBoxEntry.defaults().toZoned()
                commit(defaults)
            },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 16.dp, end = 16.dp),
        ) {
            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.settings_drawer_box_reset))
        }
    }
}
