package dev.cluvex.strata.feature.explorer.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.model.Pane

/**
 * A compact ring-shaped transfer control modelled after MT Manager.
 *
 * The outer capsule is lighter than the inner track, and the circular thumb
 * sits higher than both: a layered look that stays visible in dark mode too.
 * The thumb is centred on the button that opened the control; dragging it to
 * either end transfers into that edge pane without springing back.
 */
@Composable
fun PaneTransferSlider(
    move: Boolean,
    anchorX: Float,
    onCancel: () -> Unit,
    onPick: (Pane) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var offset by remember { mutableFloatStateOf(0f) }
    val maxOffset = with(density) { 52.dp.toPx() }
    val trigger = maxOffset * 0.72f
    val label = stringResource(if (move) R.string.explorer_move_to_pane else R.string.explorer_copy_to_pane)
    val colors = MaterialTheme.colorScheme
    var containerCenter by remember { mutableFloatStateOf(0f) }
    var containerWidth by remember { mutableFloatStateOf(0f) }
    var picked by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    BackHandler { onCancel() }

    val cardWidth = with(density) { 160.dp.toPx() }
    val maxShift = (containerWidth / 2f - cardWidth / 2f).coerceAtLeast(0f)
    val shift = if (anchorX > 0f && containerWidth > 0f) {
        (anchorX - containerCenter).coerceIn(-maxShift, maxShift)
    } else {
        0f
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .onGloballyPositioned { coordinates ->
                containerCenter = coordinates.positionInWindow().x + coordinates.size.width / 2f
                containerWidth = coordinates.size.width.toFloat()
            }
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onCancel,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = colors.surfaceBright,
            tonalElevation = 3.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset(x = with(density) { shift.toDp() })
                .width(160.dp)
                .height(60.dp)
                .testTag("pane-transfer-slider"),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .background(colors.surfaceContainerHighest, RoundedCornerShape(percent = 50)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .offset(x = with(density) { offset.toDp() })
                        .shadow(8.dp, CircleShape)
                        .background(colors.surfaceBright, CircleShape)
                        .border(1.dp, colors.outlineVariant.copy(alpha = 0.7f), CircleShape)
                        .semantics { contentDescription = label }
                        .pointerInput(move) {
                            detectDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    dragging = false
                                    if (!picked && offset > -trigger && offset < trigger) offset = 0f
                                },
                                onDragCancel = { dragging = false },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset = (offset + amount.x).coerceIn(-maxOffset, maxOffset)
                                    when {
                                        offset <= -trigger && !picked -> {
                                            picked = true
                                            onPick(Pane.LEFT)
                                        }
                                        offset >= trigger && !picked -> {
                                            picked = true
                                            onPick(Pane.RIGHT)
                                        }
                                    }
                                },
                            )
                        },
                )
            }
        }
    }
}

