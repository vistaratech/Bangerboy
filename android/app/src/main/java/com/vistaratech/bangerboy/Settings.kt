package com.vistaratech.bangerboy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Timing for each gun, named setups, the colour theme, and the account. */
@Composable
fun Settings(store: Store, fireKey: @Composable (Dp, Modifier) -> Unit, onLeave: () -> Unit) {
    val p = LocalPalette.current
    val gun = store.gun
    val builtIn = store.builtInGun
    val color = p[gun.color]
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        GunPad(gun) { store.pickGun(it) }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                Txt("${gun.name}.", Type.display(52), maxLines = 1)
                ModePicker(gun, store.mode) { store.pickMode(it) }
            }
            fireKey(124.dp, Modifier)
        }

        ShotStrip(gun, color)

        // A new gun starts with fresh boxes.
        key(gun.id) {
            if (gun.modes.size > 1) {
                NumberRow(
                    "Time between shots", "ms", gun.periodMs, PERIOD_RANGE, color,
                    "${(60000f / gun.periodMs).roundToInt()} shots a minute",
                ) { n -> store.changeTiming { it.copy(periodMs = n) } }
            }
            NumberRow(
                "ON time", "ms", gun.onMs, ON_RANGE, color,
                if (gun.modes.size > 1) "Then it is off for ${gun.periodMs - gun.onMs} ms"
                else "How long it stays on for each shot",
            ) { n -> store.changeTiming { it.withOn(builtIn, n) } }
            if (Mode.Auto in gun.modes) {
                NumberRow(
                    "Shots in one pull", null, gun.mag, MAG_RANGE, color,
                    "Auto stops after %.1f seconds".format(Locale.US, gun.mag * gun.periodMs / 1000f),
                ) { n -> store.changeTiming { it.copy(mag = n) } }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("Changes stay on this phone until you save them as a setup.", Type.sans(14), Modifier.weight(1f), p.soft)
            if (!gun.sameTiming(builtIn)) Btn("Reset ${gun.name}", quiet = true) { store.resetGun() }
        }

        Rule()
        Setups(store, onLeave)
        Rule()
        Themes(store)
        Rule()
        Account(store, onLeave)
    }
}

/** The first second of kit clicks, to scale. */
@Composable
private fun ShotStrip(gun: Gun, color: Color) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val p = LocalPalette.current
    val shots = gun.shots(gun.modes.first().takeIf { it == Mode.Auto } ?: gun.modes.last())
    val shape = RoundedCornerShape(12.dp)
    Canvas(Modifier.fillMaxWidth().height(40.dp).clip(shape).border(3.dp, p.ink, shape).padding(3.dp)) {
        for (i in 0 until shots) {
            val x = i * gun.periodMs / 1000f * size.width
            if (x >= size.width) break
            drawRect(color, Offset(x, 0f), Size(minOf(gun.onMs / 1000f * size.width, size.width - x), size.height))
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Txt("ON in the first second", Type.sans(14), color = p.soft)
        Txt("1 s", Type.sans(14), color = p.soft)
    }
}

/** One number: type it, change it by 1, or drag it. */
@Composable
private fun NumberRow(
    label: String, unit: String?, value: Int, range: IntRange, fill: Color, hint: String, onChange: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    // What is being typed. It may be out of range until the person is done.
    var draft by remember { mutableStateOf<String?>(null) }
    fun set(n: Int) {
        draft = null
        onChange(n.coerceIn(range))
    }
    // Equal drags change the number by equal ratios, so short times are as easy to set as long ones.
    val span = ln(range.last.toFloat() / range.first)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt(label, Type.sans(16, FontWeight.Bold), Modifier.weight(1f))
            Row(
                Modifier.border(3.dp, p.ink, RoundedCornerShape(14.dp)).padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Step("−", "$label: 1 less", value > range.first) { set(value - 1) }
                BasicTextField(
                    draft ?: value.toString(),
                    { text ->
                        val digits = text.filter { it.isDigit() }.take(4)
                        draft = digits
                        digits.toIntOrNull()?.takeIf { it in range }?.let(onChange)
                    },
                    Modifier.width(48.dp).semantics { contentDescription = label }
                        .onFocusChanged { if (!it.isFocused) draft?.let { d -> d.toIntOrNull()?.let(::set) ?: run { draft = null } } },
                    textStyle = Type.mono(18, FontWeight.Bold).copy(color = p.ink, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(p.ink),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions { focus.clearFocus() },
                )
                if (unit != null) Txt(unit, Type.mono(14), color = p.soft)
                Step("+", "$label: 1 more", value < range.last) { set(value + 1) }
            }
        }
        Slide(ln(value.toFloat() / range.first) / span, fill, "$label slider", "$value ${unit ?: ""}".trim()) {
            set((range.first * (range.last.toFloat() / range.first).pow(it)).roundToInt())
        }
        Txt(hint, Type.sans(14), color = p.soft)
    }
}

@Composable
private fun Step(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).clip(RoundedCornerShape(11.dp))
        .clickable(remember { MutableInteractionSource() }, null, enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }.alpha(if (enabled) 1f else 0.3f),
    contentAlignment = Alignment.Center,
) { Txt(sign, Type.mono(22, FontWeight.Bold)) }

// ---------- Setups ----------

private enum class Ask { Load, Delete }

/** Saves the timing of all 12 guns under a name, and loads it back on any phone or on the website. */
@Composable
private fun Setups(store: Store, onLeave: () -> Unit) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var name by remember { mutableStateOf(store.setupName) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var asking by remember { mutableStateOf<Pair<Int, Ask>?>(null) }

    // Functions, so a press always uses the name as it is now.
    fun wanted() = name.trim().replace(Regex("\\s+"), " ")
    fun sameName() = wanted().let { w -> store.setups.firstOrNull { it.name.equals(w, ignoreCase = true) } }
    val same = sameName()
    val nothingToLose = store.current.changedGuns == 0 || store.setups.any { it.data.firesLike(store.current) }

    fun run(work: suspend () -> Unit) {
        busy = true
        message = null
        scope.launch {
            try {
                work()
            } catch (e: ApiError) {
                if (e.status == 401) onLeave() else message = e.message.orEmpty() to true
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) { run { store.refreshSetups() } }

    fun save() {
        focus.clearFocus()
        if (wanted().isEmpty()) {
            message = "Type a name for this setup first." to true
            return
        }
        run {
            try {
                val setup = store.save(wanted(), replace = sameName() != null)
                name = setup.name
                message = "Saved ${setup.name}." to false
            } catch (e: ApiError) {
                // The name was used on another device. Show that setup, so the button changes to Replace.
                if (e.status == 409) store.refreshSetups()
                throw e
            }
        }
    }

    fun load(setup: Setup) {
        store.load(setup)
        name = setup.name
        asking = null
        message = "${setup.name} is loaded." to false
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("SETUPS")
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Setup name", name, Modifier.weight(1f), onAction = { save() }) { name = it.take(40) }
            Btn(if (same != null) "Replace" else "Save", Modifier.padding(bottom = 4.dp), enabled = !busy) { save() }
        }
        Txt(
            if (same != null) "Replace changes ${same.name} to the timing you have now."
            else "Saves the timing of all 12 guns and the fire mode.",
            Type.sans(14), color = p.soft,
        )
        message?.let { (text, bad) -> Message(text, bad) }

        store.setups.forEach { setup ->
            val ask = asking?.takeIf { it.first == setup.id }?.second
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            Row(
                Modifier.defaultMinSize(minHeight = 52.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Txt(setup.name, Type.sans(17, FontWeight.Bold))
                    Txt(
                        when (ask) {
                            Ask.Delete -> "Delete this setup for good?"
                            Ask.Load -> "The timing you have now is not saved. Load anyway?"
                            null -> describe(setup.data)
                        },
                        Type.sans(14), color = p.soft,
                    )
                }
                if (ask != null) {
                    Btn(if (ask == Ask.Delete) "Delete" else "Load", enabled = !busy) {
                        if (ask == Ask.Load) load(setup) else run {
                            store.delete(setup)
                            asking = null
                            message = "Deleted ${setup.name}." to false
                        }
                    }
                    Btn("Cancel", quiet = true) { asking = null }
                } else {
                    if (setup.data.firesLike(store.current)) {
                        Txt("In use", Type.sans(15, FontWeight.SemiBold), color = p.good)
                    } else {
                        Btn("Load", quiet = true, label = "Load ${setup.name}") {
                            if (nothingToLose) load(setup) else asking = setup.id to Ask.Load
                        }
                    }
                    Btn("Delete", quiet = true, label = "Delete ${setup.name}") { asking = setup.id to Ask.Delete }
                }
            }
        }
    }
}

private fun describe(data: SetupData): String {
    val guns = when (val n = data.changedGuns) {
        0 -> "Built-in timing"
        1 -> "1 gun changed"
        else -> "$n guns changed"
    }
    return "$guns · ${data.mode.label}"
}

// ---------- Theme and account ----------

/** One key per theme, painted in that theme's own colours. */
@Composable
private fun Themes(store: Store) = Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    val p = LocalPalette.current
    SectionTitle("COLOUR THEME")
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(14.dp)) {
        THEMES.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { theme ->
                    val on = theme.id == p.id
                    Box(
                        Modifier.weight(1f)
                            .border(3.dp, if (on) p.main else Color.Transparent, RoundedCornerShape(23.dp))
                            .padding(5.dp).height(80.dp)
                            .selectable(on, remember { MutableInteractionSource() }, null, role = Role.RadioButton) {
                                store.pickTheme(theme)
                            }
                            .keyShape(if (theme.dark == p.dark || !theme.dark) theme.ink else theme.bar, theme.paper, theme.paper),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf(theme.main, theme.cap, theme.ink).forEach {
                                    Box(Modifier.size(16.dp).background(it, CircleShape).border(2.dp, theme.ink, CircleShape))
                                }
                            }
                            Txt(theme.name, Type.key(17), color = theme.ink, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Account(store: Store, onLeave: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    Txt("Signed in as ${store.email}", Type.sans(15))
    Btn("Sign out", quiet = true) {
        error = null
        scope.launch {
            try {
                store.api.signOut()
                onLeave()
            } catch (e: ApiError) {
                if (e.status == 401) onLeave() else error = e.message
            }
        }
    }
    error?.let { Message(it, bad = true) }
}
