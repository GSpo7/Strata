package dev.cluvex.strata.feature.explorer.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val BAR_INSET = 8.dp
private const val BAR_MIN_THUMB = 0.08f

@Composable
fun ListScrollBar(
    state: LazyListState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val info = state.layoutInfo
    val scope = rememberCoroutineScope()
    ScrollBar(
        total = info.totalItemsCount,
        visible = info.visibleItemsInfo.size,
        first = info.visibleItemsInfo.firstOrNull()?.index ?: 0,
        enabled = enabled,
        onScrollTo = { index -> scope.launch { state.scrollToItem(index) } },
        modifier = modifier,
    )
}

@Composable
fun GridScrollBar(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val info = state.layoutInfo
    val scope = rememberCoroutineScope()
    ScrollBar(
        total = info.totalItemsCount,
        visible = info.visibleItemsInfo.size,
        first = info.visibleItemsInfo.firstOrNull()?.index ?: 0,
        enabled = enabled,
        onScrollTo = { index -> scope.launch { state.scrollToItem(index) } },
        modifier = modifier,
    )
}

@Composable
private fun ScrollBar(
    total: Int,
    visible: Int,
    first: Int,
    enabled: Boolean,
    onScrollTo: (Int) -> Unit,
    modifier: Modifier,
) {
    if (visible <= 0 || total <= visible) return
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentTotal by rememberUpdatedState(total)
    val currentVisible by rememberUpdatedState(visible)
    val currentScrollTo by rememberUpdatedState(onScrollTo)
    val thumbFraction = (visible.toFloat() / total).coerceAtLeast(BAR_MIN_THUMB)
    val maxFirst = (total - visible).coerceAtLeast(1)
    val fraction = (first.toFloat() / maxFirst).coerceIn(0f, 1f)
    Canvas(
        modifier
            .fillMaxHeight()
            .width(18.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    if (!currentEnabled) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun move(y: Float) {
                        if (!currentEnabled) return
                        val totalItems = currentTotal
                        val visibleItems = currentVisible
                        if (visibleItems <= 0 || totalItems <= visibleItems) return
                        val inset = BAR_INSET.toPx()
                        val height = size.height.toFloat()
                        val thumb = maxOf(height * (visibleItems.toFloat() / totalItems).coerceAtLeast(BAR_MIN_THUMB), 4.dp.toPx())
                        val usable = (height - inset * 2 - thumb).coerceAtLeast(1f)
                        val value = ((y - inset - thumb / 2f) / usable).coerceIn(0f, 1f)
                        currentScrollTo((value * (totalItems - visibleItems)).roundToInt())
                    }
                    move(down.position.y)
                    drag(down.id) { change ->
                        move(change.position.y)
                        change.consume()
                    }
                }
            },
    ) {
        val thickness = 3.dp.toPx()
        val inset = BAR_INSET.toPx()
        val x = (size.width - thickness) / 2f
        val trackHeight = size.height - inset * 2f
        drawRoundRect(trackColor, Offset(x, inset), Size(thickness, trackHeight), CornerRadius(thickness / 2f))
        val thumbHeight = maxOf(trackHeight * thumbFraction, thickness)
        drawRoundRect(
            thumbColor,
            Offset(x, inset + (trackHeight - thumbHeight) * fraction),
            Size(thickness, thumbHeight),
            CornerRadius(thickness / 2f),
        )
    }
}
