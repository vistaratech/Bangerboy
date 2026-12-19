package com.vistaratech.bangerboy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Text on the top of a key. [baseline] and [size] are in the 260 x 260 drawing. */
class Legend(val text: String, val baseline: Float, val size: Float, val style: TextStyle)

fun legend(big: String, small: String) = when (big.length) {
    1 -> listOf(Legend(big, 128f, 96f, Type.display(96)), Legend(small, 159f, 19f, Type.mono(19, FontWeight.Bold)))
    else -> listOf(Legend(big, 118f, 64f, Type.display(64)), Legend(small, 150f, 19f, Type.mono(19, FontWeight.Bold)))
}

/** The top face inside the drawing, as a share of its size. The sign-in burst starts there. */
fun keyFace(key: Rect) =
    Rect(Offset(key.left + key.width * 0.487f, key.top + key.height * 0.408f), key.width * 0.3f)

/** The keycap drawing. The sides get shorter as the top goes down. */
@Composable
fun Keycap(pressed: Boolean, legends: List<Legend>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val text = rememberTextMeasurer()
    val down by animateFloatAsState(if (pressed) 22f else 0f, tween(70), label = "key")
    Canvas(modifier) {
        val u = size.minDimension / 260f
        fun path(vararg points: Float) = Path().apply {
            moveTo(points[0] * u, points[1] * u)
            for (i in 2 until points.size step 2) lineTo(points[i] * u, points[i + 1] * u)
            close()
        }

        val line = Stroke(8 * u, join = StrokeJoin.Round)
        rotate(-8f, Offset(130 * u, 130 * u)) {
            shadow(18 * u, 18 * u, 224 * u, 50 * u, u)
            val body = Path().apply {
                addRoundRect(RoundRect(18 * u, 18 * u, 242 * u, 242 * u, CornerRadius(50 * u)))
            }
            clipPath(body) {
                val top = 34 + down
                val low = 174 + down
                for ((side, color) in listOf(
                    path(0f, 0f, 260f, 0f, 206f, top, 54f, top) to p.cap,
                    path(0f, 0f, 54f, top, 54f, low, 0f, 260f) to p.red,
                    path(260f, 0f, 206f, top, 206f, low, 260f, 260f) to p.amber,
                    path(0f, 260f, 54f, low, 206f, low, 260f, 260f) to p.blue,
                )) {
                    drawPath(side, color)
                    drawPath(side, p.ink, style = line)
                }
            }
            drawPath(body, p.ink, style = line)
            val at = Offset(50 * u, (28 + down) * u)
            drawRoundRect(if (pressed) p.amber else p.cap, at, Size(160 * u, 156 * u), CornerRadius(34 * u))
            drawRoundRect(p.ink, at, Size(160 * u, 156 * u), CornerRadius(34 * u), line)
            for (l in legends) write(text, l, u, down, if (pressed) Dark else p.ink)
        }
    }
}

private fun DrawScope.write(text: TextMeasurer, l: Legend, u: Float, down: Float, color: Color) {
    val made = text.measure(l.text, l.style.copy(fontSize = (l.size * u).toSp(), lineHeight = (l.size * u).toSp()))
    drawText(
        made, color,
        Offset(130 * u - made.size.width / 2f, (l.baseline + down) * u - made.firstBaseline),
    )
}

private fun DrawScope.shadow(left: Float, top: Float, side: Float, radius: Float, u: Float) = drawIntoCanvas {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.Black.toArgb()
        setShadowLayer(22 * u, 0f, 16 * u, Color.Black.copy(alpha = 0.3f).toArgb())
    }
    it.nativeCanvas.drawRoundRect(left, top, left + side, top + side, radius, radius, paint)
}

/** The FIRE key. Fires for as long as it is held. */
@Composable
fun FireKey(
    gun: Gun, mode: Mode, size: Dp, pressed: Boolean, shots: Flow<Int>, modifier: Modifier = Modifier,
    onPull: () -> Unit, onRelease: () -> Unit,
) {
    val pull by rememberUpdatedState(onPull)
    val release by rememberUpdatedState(onRelease)
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shots) {
        shots.collect {
            launch {
                shake.snapTo(1f)
                shake.animateTo(0f, keyframes { durationMillis = 90; -0.6f at 45 })
            }
        }
    }
    val verb = if (mode == Mode.Auto) "Hold" else "Tap"
    Keycap(
        pressed, legend("FIRE", verb.uppercase()),
        modifier.size(size)
            .graphicsLayer {
                translationX = -3 * density * shake.value
                translationY = 2 * density * shake.value
                rotationZ = -0.6f * shake.value
            }
            .semantics {
                role = Role.Button
                contentDescription = "$verb to fire ${gun.name}"
                onClick { pull(); release(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val finger = awaitFirstDown()
                    // Taking every event keeps the page from scrolling under the thumb.
                    finger.consume()
                    pull()
                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.id == finger.id && it.pressed })
                    } finally {
                        release()
                    }
                }
            },
    )
}
