package com.vistaratech.bangerboy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.hypot
import kotlin.math.max

private val Spring = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f)
private val Glide = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val Grow = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)

private fun part(now: Float, delay: Int, duration: Int, easing: Easing) =
    easing.transform(((now - delay) / duration).coerceIn(0f, 1f))

/** Milliseconds since the page opened. Null when the page should simply be there. */
val LocalEntrance = compositionLocalOf<(() -> Float)?> { null }

const val ENTRANCE_MS = 1400

/** How each part of the main page arrives: bar, gun, name, fire key, then the 12 keys one by one. */
enum class Enter { Bar, Rise, Stage, Gun, Key, Pad }

@Composable
fun Modifier.enter(kind: Enter, index: Int = 0): Modifier {
    val clock = LocalEntrance.current ?: return this
    return graphicsLayer {
        val now = clock()
        when (kind) {
            Enter.Bar -> translationY = -size.height * (1 - part(now, 0, 360, Glide))
            Enter.Rise -> part(now, 60 + index * 60, 480, Glide).let {
                alpha = it
                translationY = (1 - it) * 28 * density
            }
            Enter.Stage -> part(now, 80, 420, Glide).let {
                alpha = it
                scaleX = 0.9f + 0.1f * it
                scaleY = scaleX
            }
            Enter.Gun -> translationX = -size.width * 1.1f * (1 - part(now, 180, 620, Glide))
            Enter.Key -> dropIn(part(now, 260, 560, Spring))
            Enter.Pad -> part(now, 380 + index * 40, 380, Spring).let {
                alpha = it.coerceIn(0f, 1f)
                scaleX = 0.6f + 0.4f * it
                scaleY = scaleX
                translationY = (1 - it) * 24 * density
            }
        }
    }
}

fun androidx.compose.ui.graphics.GraphicsLayerScope.dropIn(p: Float) {
    alpha = p.coerceIn(0f, 1f)
    translationY = (1 - p) * -70 * density
    rotationZ = (1 - p) * 14
    scaleX = 1.2f - 0.2f * p
    scaleY = scaleX
}

suspend fun Animatable<Float, *>.arrive() = animateTo(1f, tween(560, easing = Spring))

/** Wrong password: the key shakes its head. The value is a distance in dp. */
suspend fun Animatable<Float, *>.shakeNo() {
    snapTo(0f)
    animateTo(0f, keyframes {
        durationMillis = 420
        -14f at 70
        12f at 140
        -9f at 210
        6f at 280
        -3f at 350
    })
}

/** Both boxes are filled: the key hops once, to say it is ready to press. */
suspend fun Animatable<Float, *>.hop() {
    snapTo(0f)
    animateTo(0f, keyframes {
        durationMillis = 420
        1f at 170
    })
}

const val BURST_MS = 735

/**
 * Keycap colours burst out of the sign-in key until they fill the screen. The last one is the page
 * colour, so the app can appear underneath without a cut.
 */
@Composable
fun ColourBurst(from: Rect, onCovered: () -> Unit) {
    val p = LocalPalette.current
    val covered by rememberUpdatedState(onCovered)
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(BURST_MS.toFloat(), tween(BURST_MS, easing = LinearEasing))
        covered()
    }
    // Takes every touch until the app is open.
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}) {
        Canvas(Modifier.fillMaxSize()) {
            val farthest = hypot(
                max(from.center.x, size.width - from.center.x), max(from.center.y, size.height - from.center.y)
            )
            val side = from.width
            listOf(p.blue, p.red, p.amber, p.paper).forEachIndexed { i, color ->
                val grown = part(clock.value, i * 85, 480, Grow) * farthest * 2.1f / side
                if (grown > 0f) withTransform({
                    rotate(-8f, from.center)
                    scale(grown, grown, from.center)
                }) {
                    drawRoundRect(
                        color, from.center - Offset(side / 2, side / 2), Size(side, side), CornerRadius(side * 0.22f)
                    )
                }
            }
        }
    }
}
