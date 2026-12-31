package dev.cluvex.strata.ui.expressive

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import dev.cluvex.strata.core.model.MotionStyle
import dev.cluvex.strata.ui.theme.LocalAppearance
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class PolygonMorph(val from: RoundedPolygon, val to: RoundedPolygon) {

    private val morph = Morph(from, to)
    private val bounds: FloatArray = run {
        val a = from.calculateMaxBounds()
        val b = to.calculateMaxBounds()
        floatArrayOf(min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3]))
    }

    fun fill(progress: Float, width: Float, height: Float, rotation: Float, scale: Float, path: android.graphics.Path, matrix: android.graphics.Matrix) {
        path.rewind()
        morph.toPath(progress.coerceIn(0f, 1f), path)
        val w = bounds[2] - bounds[0]
        val h = bounds[3] - bounds[1]
        val s = min(width / w, height / h) * scale
        matrix.setTranslate(-(bounds[0] + w / 2f), -(bounds[1] + h / 2f))
        matrix.postScale(s, s)
        matrix.postRotate(rotation)
        matrix.postTranslate(width / 2f, height / 2f)
        path.transform(matrix)
    }
}

@Composable
fun rememberPolygonMorph(from: RoundedPolygon, to: RoundedPolygon): PolygonMorph = remember(from, to) { PolygonMorph(from, to) }

class MorphShape(
    private val morph: PolygonMorph,
    private val progress: Float,
    private val rotation: Float = 0f,
    private val scale: Float = 1f,
) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = android.graphics.Path()
        morph.fill(progress, size.width, size.height, rotation, scale, path, android.graphics.Matrix())
        return Outline.Generic(path.asComposePath())
    }

    override fun equals(other: Any?): Boolean =
        other is MorphShape && other.morph === morph && other.progress == progress && other.rotation == rotation && other.scale == scale

    override fun hashCode(): Int = ((System.identityHashCode(morph) * 31 + progress.hashCode()) * 31 + rotation.hashCode()) * 31 + scale.hashCode()
}

class MorphPainter {
    private val path = android.graphics.Path()
    private val matrix = android.graphics.Matrix()

    fun DrawScope.draw(morph: PolygonMorph, progress: Float, color: Color, rotation: Float = 0f, scale: Float = 1f, alpha: Float = 1f) {
        morph.fill(progress, size.width, size.height, rotation, scale, path, matrix)
        drawPath(path.asComposePath(), color, alpha = alpha)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object LoaderShapes {
    val cycle: List<RoundedPolygon> by lazy {
        listOf(
            MaterialShapes.Cookie4Sided,
            MaterialShapes.Clover4Leaf,
            MaterialShapes.Cookie6Sided,
            MaterialShapes.SoftBurst,
            MaterialShapes.Cookie9Sided,
            MaterialShapes.Sunny,
            MaterialShapes.Flower,
        )
    }
}

private fun smooth(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphLoader(
    modifier: Modifier = Modifier,
    loaderSize: Dp = 64.dp,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    shapes: List<RoundedPolygon> = LoaderShapes.cycle,
) {
    val moving = LocalAppearance.current.motion != MotionStyle.REDUCED
    val morphs = remember(shapes) { shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) } }
    val bounds = remember(morphs) {
        val out = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (m in morphs) {
            val b = m.calculateMaxBounds()
            out[0] = min(out[0], b[0])
            out[1] = min(out[1], b[1])
            out[2] = max(out[2], b[2])
            out[3] = max(out[3], b[3])
        }
        out
    }
    val path = remember { android.graphics.Path() }
    val matrix = remember { android.graphics.Matrix() }
    val time = rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
    )
    Canvas(modifier.size(loaderSize)) {
        val t = if (moving) time.value else 0.5f
        val phase = t * morphs.size
        val index = floor(phase).toInt().mod(morphs.size)
        val progress = smooth(0.6f, 1f, phase - floor(phase))
        path.rewind()
        morphs[index].toPath(progress, path)
        val w = bounds[2] - bounds[0]
        val h = bounds[3] - bounds[1]
        val s = min(size.width / w, size.height / h) * 0.86f
        matrix.setTranslate(-(bounds[0] + w / 2f), -(bounds[1] + h / 2f))
        matrix.postScale(s, s)
        matrix.postRotate(t * 360f)
        matrix.postTranslate(size.width / 2f, size.height / 2f)
        path.transform(matrix)
        drawPath(path.asComposePath(), color)
    }
}

/**
 * Full-size loading cover with a fading scrim and the Material 3 shape-morph
 * loader. The scrim consumes pointer input while the cover is visible.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphLoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    scrim: Color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
    loaderSize: Dp = 72.dp,
    loaderColor: Color = MaterialTheme.colorScheme.primary,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(scrim)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
                },
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            MorphLoader(loaderSize = loaderSize, color = loaderColor)
        }
    }
}
