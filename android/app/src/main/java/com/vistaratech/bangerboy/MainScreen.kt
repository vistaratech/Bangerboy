package com.vistaratech.bangerboy

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

private class Entering(val session: Api.Session, val from: Rect)

/** Sign-in first. After that, the app. */
@Composable
fun Root(store: Store, kit: KitLink, blaster: Blaster, onConnect: () -> Unit) {
    val system = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides store.theme,
        // Very large phone text would push the keys apart, so it stops growing here.
        LocalDensity provides Density(system.density, system.fontScale.coerceAtMost(1.15f)),
    ) {
        var entering by remember { mutableStateOf<Entering?>(null) }
        fun leave() {
            blaster.ceaseFire()
            kit.disconnect()
            store.forget()
        }
        LaunchedEffect(Unit) {
            if (store.email == null) return@LaunchedEffect
            try {
                store.api.checkSession()
            } catch (e: ApiError) {
                if (e.status == 401) leave()
            }
        }
        Box(Modifier.fillMaxSize().background(LocalPalette.current.paper)) {
            if (store.email == null) {
                Login(store.api) { session, from -> entering = Entering(session, from) }
            } else {
                Pages(store, kit, blaster, onConnect, ::leave)
            }
            entering?.let {
                ColourBurst(it.from) {
                    store.enter(it.session)
                    entering = null
                }
            }
        }
    }
}

@Composable
private fun Pages(store: Store, kit: KitLink, blaster: Blaster, onConnect: () -> Unit, onLeave: () -> Unit) {
    var settings by rememberSaveable { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(ENTRANCE_MS.toFloat(), tween(ENTRANCE_MS, easing = LinearEasing)) }
    LaunchedEffect(store.volume) { blaster.sound.mixer.volume = store.volume }
    LaunchedEffect(store.trimMs) { blaster.trimMs = store.trimMs }
    // Leaving a page with a finger on the key must not leave it firing.
    DisposableEffect(settings) {
        onDispose {
            pressed = false
            blaster.release()
        }
    }
    BackHandler(settings) { settings = false }

    val fireKey: @Composable (Dp, Modifier) -> Unit = { size, modifier ->
        FireKey(
            store.gun, store.mode, size, pressed, blaster.shots, modifier,
            onPull = {
                pressed = true
                blaster.pull(store.gun, store.mode)
            },
            onRelease = {
                pressed = false
                blaster.release()
            },
        )
    }
    val status = when (kit.status) {
        KitLink.Status.Idle -> "Sound only. $KIT not connected."
        KitLink.Status.Searching -> "Looking for $KIT…"
        KitLink.Status.Connecting -> "Connecting to $KIT…"
        KitLink.Status.Reconnecting -> "$KIT lost. Reconnecting…"
        KitLink.Status.Connected -> "$KIT connected" + (kit.latencyMs?.let { " · ${it.roundToInt()} ms" } ?: "")
    }
    val page: @Composable (@Composable ColumnScope.() -> Unit) -> Unit = { content ->
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.enter(Enter.Bar)) { TopBar(status) }
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 32.dp),
                    content = content,
                )
            }
        }
    }

    if (settings) {
        page {
            Header("SETTINGS", kit, 30) { Btn("Done") { settings = false } }
            Settings(store, fireKey, onLeave)
        }
    } else {
        CompositionLocalProvider(LocalEntrance provides { clock.value }) {
            page {
                Header("BANGERBOY", kit, 26, Modifier.enter(Enter.Rise)) {
                    ConnectButton(kit, onConnect)
                    Btn("Settings", quiet = true, icon = { SettingsIcon() }) { settings = true }
                }
                FirePage(store, kit, blaster, fireKey)
            }
        }
    }
}

@Composable
private fun Header(
    title: String, kit: KitLink, size: Int, modifier: Modifier = Modifier, buttons: @Composable () -> Unit,
) = Row(modifier.fillMaxWidth().height(68.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FitTxt(title, Type.display(size), Modifier.weight(1f, fill = false))
        Lamp(kit)
    }
    buttons()
}

@Composable
private fun Lamp(kit: KitLink) {
    val p = LocalPalette.current
    // Follows the real kit: it reports every on and off.
    val lamp = if (kit.isOn) p.amber else if (kit.status == KitLink.Status.Connected) p.green else p.red
    Box(
        Modifier.size(12.dp).drawBehind {
            if (kit.isOn) drawCircle(p.amber.copy(alpha = 0.45f), radius = 11.dp.toPx())
        }.background(lamp, CircleShape)
    )
}

@Composable
private fun ConnectButton(kit: KitLink, onConnect: () -> Unit) = when (kit.status) {
    KitLink.Status.Idle -> Btn("Connect", label = "Connect $KIT", onClick = onConnect)
    KitLink.Status.Connected -> Btn("Disconnect", quiet = true) { kit.disconnect() }
    else -> Btn("Cancel", quiet = true) { kit.disconnect() }
}

@Composable
private fun SettingsIcon() {
    val p = LocalPalette.current
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 22
        for ((y, x) in listOf(6f to 14f, 16f to 8f)) {
            drawLine(p.ink, Offset(2 * u, y * u), Offset(20 * u, y * u), 2.5f * u, StrokeCap.Round)
            drawCircle(p.ink, 4.2f * u, Offset(x * u, y * u))
            drawCircle(p.paper, 1.8f * u, Offset(x * u, y * u))
        }
    }
}

@Composable
private fun ColumnScope.FirePage(
    store: Store, kit: KitLink, blaster: Blaster, fireKey: @Composable (Dp, Modifier) -> Unit,
) {
    val p = LocalPalette.current
    val gun = store.gun
    val mode = store.mode
    kit.error?.let {
        Message(it)
        Spacer(Modifier.height(12.dp))
    }
    Box(
        Modifier.fillMaxWidth().height(124.dp).enter(Enter.Stage).clip(RoundedCornerShape(24.dp))
            .background(p[gun.color]).padding(12.dp)
    ) { GunStage(gun, blaster.shots, Modifier.fillMaxSize().enter(Enter.Gun)) }
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).enter(Enter.Rise, 1),
        Arrangement.SpaceBetween, Alignment.Bottom,
    ) {
        Txt("${gun.name}.", Type.display(60), maxLines = 1)
        Txt(gun.kind, Type.sans(17), Modifier.padding(bottom = 6.dp), color = p.soft, maxLines = 1)
    }
    fireKey(196.dp, Modifier.align(Alignment.CenterHorizontally).enter(Enter.Key))
    ModePicker(gun, mode, Modifier.padding(top = 8.dp, bottom = 14.dp).enter(Enter.Rise, 2)) { store.pickMode(it) }
    GunPad(gun) {
        blaster.release()
        store.pickGun(it)
    }
    Column(Modifier.padding(top = 28.dp).enter(Enter.Rise, 3), Arrangement.spacedBy(24.dp)) {
        Stats(gun, mode, blaster.shot)
        SliderRow("Volume", "${(store.volume * 100).roundToInt()}%", store.volume, p.main) { store.pickVolume(it) }
        val trim = store.trimMs
        SliderRow(
            "Sync", if (trim == 0) "Automatic" else "${abs(trim)} ms ${if (trim > 0) "later" else "earlier"}",
            (trim + TRIM_MS) / (2f * TRIM_MS), p.blue,
            "If $KIT clicks before the bang, move this right. If it clicks after, move it left.",
        ) { store.pickTrim(((it * 2 - 1) * TRIM_MS / 5).roundToInt() * 5) }
    }
}

private const val TRIM_MS = 300

@Composable
private fun Stats(gun: Gun, mode: Mode, shot: Int) = Row(Modifier.fillMaxWidth()) {
    val p = LocalPalette.current
    val total = gun.shots(mode)
    listOf(
        "${(60000f / gun.periodMs).roundToInt()}" to "shots a minute",
        "${gun.onMs} ms" to "on time per shot",
        (if (shot > 0) "$shot/$total" else "$total") to if (total == 1) "shot per pull" else "shots per pull",
    ).forEachIndexed { i, (value, label) ->
        if (i > 0) Box(Modifier.width(1.dp).height(56.dp).background(p.line))
        Column(Modifier.weight(1f).padding(start = if (i > 0) 12.dp else 0.dp)) {
            Txt(value, Type.display(32), maxLines = 1)
            Txt(label, Type.sans(13), color = p.soft)
        }
    }
}
