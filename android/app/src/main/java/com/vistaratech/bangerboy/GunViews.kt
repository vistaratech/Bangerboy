package com.vistaratech.bangerboy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.min

/** A row of equal pixels. */
private class Run(val x: Int, val y: Int, val length: Int, val char: Char)

private fun runs(art: List<String>) = art.flatMapIndexed { y, row ->
    Regex("#+|a+|f+").findAll(row).map { Run(it.range.first, y, it.value.length, it.value[0]) }
}

private val FLASH = runs(listOf("..f....", "f..f...", ".fff.f.", "fffffff", ".fff.f.", "f..f...", "..f...."))

private fun DrawScope.draw(runs: List<Run>, left: Float, top: Float, px: Float, color: (Char) -> Color) {
    for (r in runs) drawRect(color(r.char), Offset(left + r.x * px, top + r.y * px), Size(r.length * px, px))
}

/** A small pixel gun. Whole-number pixels keep it sharp. */
@Composable
fun GunArt(gun: Gun, ink: Color, accent: Color, modifier: Modifier = Modifier) {
    val art = remember(gun.id) { runs(gun.art) }
    Canvas(modifier) {
        val px = floor(min(size.width / gun.art[0].length, size.height / gun.art.size)).coerceAtLeast(1f)
        val left = floor((size.width - px * gun.art[0].length) / 2)
        val top = floor((size.height - px * gun.art.size) / 2)
        draw(art, left, top, px) { if (it == '#') ink else accent }
    }
}

/** The large pixel gun. It kicks back and flashes on every shot. */
@Composable
fun GunStage(gun: Gun, shots: Flow<Int>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val art = remember(gun.id) { runs(gun.art) }
    val kick = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(gun.id, gun.periodMs) {
        shots.collect {
            launch {
                kick.snapTo(1f)
                kick.animateTo(0f, tween(min(gun.periodMs, 160)))
            }
            launch {
                val show = min((gun.periodMs * 0.8f).toInt(), 90)
                flash.snapTo(1f)
                flash.animateTo(0f, tween(show * 4 / 10, delayMillis = show * 6 / 10))
            }
        }
    }
    Canvas(modifier) {
        val columns = gun.art[0].length + 11
        val px = floor(min(size.width / columns, size.height / (gun.art.size + 3)))
        val left = floor((size.width - px * columns) / 2) + 2 * px
        val top = floor((size.height - px * gun.art.size) / 2)
        draw(art, left - px * kick.value, top, px) { if (it == '#') gun.color.on else gun.color.on2 }
        if (flash.value > 0f) {
            val light = if (gun.color == GunColor.Amber) p.red else p.amber
            draw(FLASH, left + (gun.art[0].length + 1) * px, top + (gun.muzzle - 3) * px, px) {
                light.copy(alpha = flash.value)
            }
        }
    }
}

@Composable
fun GunPad(selected: Gun, onPick: (String) -> Unit) = Column(
    Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)
) {
    GUNS.chunked(4).forEachIndexed { row, guns ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            guns.forEachIndexed { column, gun ->
                GunKey(gun, gun.id == selected.id, Modifier.weight(1f).enter(Enter.Pad, row * 4 + column)) {
                    onPick(gun.id)
                }
            }
        }
    }
}

/** The chosen gun's key stays down. */
@Composable
private fun GunKey(gun: Gun, on: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val p = LocalPalette.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val down = on || pressed
    val text = if (on) gun.color.on else p.ink
    Box(
        modifier.height(78.dp)
            .selectable(on, touch, null, role = Role.RadioButton, onClick = onPick)
            .padding(top = if (down) 4.dp else 0.dp)
            .keyShape(p.ink, if (on) p[gun.color] else p.cap, if (on) Color.Black.copy(0.2f) else p.capShade, down)
            .padding(start = 7.dp, end = 7.dp, top = 10.dp, bottom = if (down) 11.dp else 15.dp)
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            GunArt(
                gun, text, if (on) gun.color.on2 else p[gun.color],
                Modifier.weight(1f).fillMaxWidth().padding(bottom = 4.dp),
            )
            FitTxt(gun.name, Type.key(15), color = text)
        }
    }
}

/** A key seen from the front: outline, coloured top, a shaded lip, and a thick edge below. */
fun Modifier.keyShape(ink: Color, fill: Color, shade: Color, down: Boolean = false) = drawBehind {
    val line = 3.dp.toPx()
    val edge = if (down) 4.dp.toPx() else 8.dp.toPx()
    drawRoundRect(ink, cornerRadius = CornerRadius(18.dp.toPx()))
    val bottom = size.height - edge
    val top = Path().apply {
        addRoundRect(RoundRect(line, line, size.width - line, bottom, CornerRadius(15.dp.toPx())))
    }
    clipPath(top) {
        drawRect(fill)
        drawRect(shade, Offset(0f, bottom - 6.dp.toPx()), Size(size.width, 6.dp.toPx()))
    }
}
