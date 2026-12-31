@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.cluvex.strata.feature.ffmpeg

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.core.media.FfmpegFormat
import dev.cluvex.strata.core.media.FfmpegRequest
import dev.cluvex.strata.ui.expressive.MorphLoader

@Composable
fun FfmpegScreen(
    paths: List<String>,
    onBack: () -> Unit,
    vm: FfmpegViewModel = viewModel(),
) {
    LaunchedEffect(paths) { vm.load(paths) }
    BackHandler(onBack = onBack)
    val ui by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    var format by remember { mutableStateOf(FfmpegFormat.KEEP) }
    var streamCopy by remember { mutableStateOf(false) }
    var resolution by remember { mutableStateOf(0) }
    var quality by remember { mutableStateOf(23) }
    var speed by remember { mutableStateOf(1f) }
    var rotate by remember { mutableStateOf(0) }
    var hflip by remember { mutableStateOf(false) }
    var vflip by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf("") }
    var fps by remember { mutableStateOf("") }
    var mute by remember { mutableStateOf(false) }
    var audioBitrate by remember { mutableStateOf("128k") }
    var audioChannels by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var frameTimestamp by remember { mutableStateOf("") }
    var frameFps by remember { mutableStateOf("") }
    var gifFps by remember { mutableStateOf("10") }
    var gifWidth by remember { mutableStateOf("320") }
    var merge by remember { mutableStateOf(false) }
    var outputName by remember { mutableStateOf("") }
    var customArgs by remember { mutableStateOf("") }

    val audioOnlyInput = ui.audioOnlyInput
    val imageInput = ui.imageInput
    val isFrames = format.isImage && !imageInput && !merge
    val isGif = format == FfmpegFormat.GIF
    val isSubtitle = format.isSubtitle
    val showTransform = format.hasVideo && !isGif && !merge && !audioOnlyInput && !isFrames
    val showVideoOnly = showTransform && !imageInput
    val showAudio = format.hasAudio && !format.isImage && !isGif && !merge && !imageInput
    val showSpeed = (showVideoOnly || showAudio) && !merge && !imageInput
    val showTrim = !merge && !isSubtitle && !imageInput

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.ffmpeg_title))
                        ui.inputs.firstOrNull()?.let { first ->
                            val extra = ui.inputs.size - 1
                            Text(
                                if (extra > 0) "${first.name} +$extra" else first.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(onClick = vm::probe, enabled = !ui.loading && ui.inputs.isNotEmpty()) {
                        Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.ffmpeg_probe))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MorphLoader(loaderSize = 64.dp)
                }
                ui.error != null -> Text(
                    ui.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp),
                )
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChoiceRow(
                        label = stringResource(R.string.ffmpeg_format),
                        options = FfmpegFormat.entries,
                        selected = format,
                        labelOf = { if (it == FfmpegFormat.KEEP) stringResource(R.string.ffmpeg_keep_format) else it.name.lowercase() },
                        onSelect = { format = it },
                    )
                    if (ui.inputs.size > 1) {
                        SwitchRow(
                            label = stringResource(R.string.ffmpeg_merge),
                            checked = merge,
                            onChange = { merge = it },
                        )
                        if (merge) {
                            Text(
                                stringResource(R.string.ffmpeg_merge_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (showVideoOnly) {
                        SwitchRow(
                            label = stringResource(R.string.ffmpeg_stream_copy),
                            checked = streamCopy,
                            onChange = { streamCopy = it },
                        )
                        ChoiceRow(
                            label = stringResource(R.string.ffmpeg_quality),
                            options = listOf(18, 23, 28),
                            selected = quality,
                            labelOf = {
                                when (it) {
                                    18 -> stringResource(R.string.ffmpeg_quality_high)
                                    23 -> stringResource(R.string.ffmpeg_quality_medium)
                                    else -> stringResource(R.string.ffmpeg_quality_low)
                                }
                            },
                            onSelect = { quality = it },
                            enabled = !streamCopy,
                        )
                        OutlinedTextField(
                            value = fps,
                            onValueChange = { fps = it },
                            label = { Text(stringResource(R.string.ffmpeg_fps)) },
                            singleLine = true,
                            enabled = !streamCopy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SwitchRow(
                            label = stringResource(R.string.ffmpeg_mute),
                            checked = mute,
                            onChange = { mute = it },
                        )
                    }
                    if (showTransform) {
                        ChoiceRow(
                            label = stringResource(R.string.ffmpeg_resolution),
                            options = listOf(0, 2160, 1440, 1080, 720, 480),
                            selected = resolution,
                            labelOf = { if (it == 0) stringResource(R.string.ffmpeg_keep_resolution) else "${it}p" },
                            onSelect = { resolution = it },
                            enabled = !(showVideoOnly && streamCopy),
                        )
                        ChoiceRow(
                            label = stringResource(R.string.ffmpeg_rotate),
                            options = listOf(0, 90, 180, 270),
                            selected = rotate,
                            labelOf = { if (it == 0) "0°" else "${it}°" },
                            onSelect = { rotate = it },
                            enabled = !(showVideoOnly && streamCopy),
                        )
                        SwitchRow(
                            label = stringResource(R.string.ffmpeg_hflip),
                            checked = hflip,
                            onChange = { hflip = it },
                        )
                        SwitchRow(
                            label = stringResource(R.string.ffmpeg_vflip),
                            checked = vflip,
                            onChange = { vflip = it },
                        )
                        OutlinedTextField(
                            value = crop,
                            onValueChange = { crop = it },
                            label = { Text(stringResource(R.string.ffmpeg_crop)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (showSpeed) {
                        ChoiceRow(
                            label = stringResource(R.string.ffmpeg_speed),
                            options = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f),
                            selected = speed,
                            labelOf = { "${it}×" },
                            onSelect = { speed = it },
                            enabled = !(showVideoOnly && streamCopy),
                        )
                    }
                    if (showAudio) {
                        if (format != FfmpegFormat.KEEP) {
                            ChoiceRow(
                                label = stringResource(R.string.ffmpeg_audio_bitrate),
                                options = listOf("64k", "96k", "128k", "192k", "256k", "320k"),
                                selected = audioBitrate,
                                labelOf = { it },
                                onSelect = { audioBitrate = it },
                            )
                            ChoiceRow(
                                label = stringResource(R.string.ffmpeg_audio_channels),
                                options = listOf("", "1", "2"),
                                selected = audioChannels,
                                labelOf = {
                                    when (it) {
                                        "1" -> stringResource(R.string.ffmpeg_channels_mono)
                                        "2" -> stringResource(R.string.ffmpeg_channels_stereo)
                                        else -> stringResource(R.string.ffmpeg_channels_keep)
                                    }
                                },
                                onSelect = { audioChannels = it },
                            )
                        }
                        OutlinedTextField(
                            value = volume,
                            onValueChange = { volume = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text(stringResource(R.string.ffmpeg_volume)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (showTrim) {
                        Text(stringResource(R.string.ffmpeg_trim), style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = start,
                            onValueChange = { start = it },
                            label = { Text(stringResource(R.string.ffmpeg_start)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = end,
                            onValueChange = { end = it },
                            label = { Text(stringResource(R.string.ffmpeg_end)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { duration = it },
                            label = { Text(stringResource(R.string.ffmpeg_duration)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (isFrames) {
                        OutlinedTextField(
                            value = frameTimestamp,
                            onValueChange = { frameTimestamp = it },
                            label = { Text(stringResource(R.string.ffmpeg_frame_time)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = frameFps,
                            onValueChange = { frameFps = it },
                            label = { Text(stringResource(R.string.ffmpeg_frame_fps)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (isGif) {
                        OutlinedTextField(
                            value = gifFps,
                            onValueChange = { gifFps = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.ffmpeg_gif_fps)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = gifWidth,
                            onValueChange = { gifWidth = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.ffmpeg_gif_width)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text(stringResource(R.string.ffmpeg_output_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = customArgs,
                        onValueChange = { customArgs = it },
                        label = { Text(stringResource(R.string.ffmpeg_custom)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            vm.run(
                                FfmpegRequest(
                                    format = format,
                                    streamCopy = streamCopy,
                                    resolution = resolution,
                                    quality = quality,
                                    speed = speed,
                                    rotate = rotate,
                                    hflip = hflip,
                                    vflip = vflip,
                                    crop = crop,
                                    fps = fps,
                                    mute = mute,
                                    audioBitrate = audioBitrate,
                                    audioChannels = audioChannels,
                                    volume = volume,
                                    start = start,
                                    end = end,
                                    duration = duration,
                                    frameTimestamp = frameTimestamp,
                                    frameFps = frameFps,
                                    gifFps = gifFps.toIntOrNull() ?: 10,
                                    gifWidth = gifWidth.toIntOrNull() ?: 320,
                                    merge = merge,
                                    customArgs = customArgs,
                                    outputName = outputName,
                                    audioOnlyInput = audioOnlyInput,
                                    imageInput = imageInput,
                                ),
                            )
                        },
                        enabled = !ui.running && ui.inputs.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(if (ui.running) R.string.ffmpeg_running else R.string.ffmpeg_run))
                    }
                    if (ui.running) {
                        TextButton(onClick = vm::cancel, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                    ui.output?.let { output ->
                        Card(Modifier.fillMaxWidth()) {
                            SelectionContainer {
                                Text(
                                    stringResource(R.string.ffmpeg_output, output),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                    ui.info?.let { info ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    stringResource(R.string.ffmpeg_info_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                SelectionContainer {
                                    Text(
                                        info,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    enabled = enabled,
                    label = { Text(labelOf(option)) },
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, modifier = Modifier.padding(top = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
