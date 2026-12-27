// Adapted from Duck-Detector (Apache-2.0, Copyright 2026 Duck Apps Contributor).
package dev.cluvex.strata.feature.settings

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** Keep two pixels past the opaque stop; overlapping strips use the full mask instead. */
internal fun wallFadeClipEdge(fade: Float, extent: Float): Float? {
    if (!fade.isFinite() || !extent.isFinite() || fade <= 0f || extent <= 0f) return null
    return (ceil(fade) + 2f).takeIf { it * 2f < extent }
}

internal fun Modifier.wallEdgeFade(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val fade = 36.dp.toPx().coerceAtMost(size.minDimension / 4)
            fun stops(fraction: Float) = arrayOf(
                0f to Color.Transparent,
                fraction * 0.4f to Color.Black.copy(alpha = 0.35f),
                fraction to Color.Black,
                1f - fraction to Color.Black,
                1f - fraction * 0.4f to Color.Black.copy(alpha = 0.35f),
                1f to Color.Transparent,
            )
            val horizontal = Brush.horizontalGradient(*stops(fade / size.width))
            val vertical = Brush.verticalGradient(*stops(fade / size.height))
            val edgeX = wallFadeClipEdge(fade, size.width)
            val edgeY = wallFadeClipEdge(fade, size.height)
            onDrawWithContent {
                drawContent()
                // Clip the full-size gradients so the stops and corner alpha stay unchanged.
                if (edgeX == null) {
                    drawRect(horizontal, blendMode = BlendMode.DstIn)
                } else {
                    clipRect(right = edgeX) { drawRect(horizontal, blendMode = BlendMode.DstIn) }
                    clipRect(left = size.width - edgeX) { drawRect(horizontal, blendMode = BlendMode.DstIn) }
                }
                if (edgeY == null) {
                    drawRect(vertical, blendMode = BlendMode.DstIn)
                } else {
                    clipRect(bottom = edgeY) { drawRect(vertical, blendMode = BlendMode.DstIn) }
                    clipRect(top = size.height - edgeY) { drawRect(vertical, blendMode = BlendMode.DstIn) }
                }
            }
        }
