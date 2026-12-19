package com.vistaratech.bangerboy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Txt(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalPalette.current.ink,
    maxLines: Int = Int.MAX_VALUE, align: TextAlign = TextAlign.Unspecified,
) = BasicText(
    text, modifier, style.copy(color = color, textAlign = align),
    maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Ellipsis,
)

/** One line that gets smaller when it does not fit. */
@Composable
fun FitTxt(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalPalette.current.ink) =
    BasicText(
        text, modifier, style.copy(color = color, letterSpacing = 0.sp), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6f, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    )

@Composable
fun SectionTitle(text: String) = Txt(text, Type.display(44), Modifier.semantics { heading() })

@Composable
fun Rule() = Box(Modifier.fillMaxWidth().height(3.dp).background(LocalPalette.current.ink))

/** The strip at the top of every page. It also sits behind the phone's own clock and battery. */
@Composable
fun TopBar(text: String) = Box(
    Modifier.fillMaxWidth().background(LocalPalette.current.bar).statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 9.dp),
    contentAlignment = Alignment.Center,
) { Txt(text, Type.mono(13), color = Cream, align = TextAlign.Center) }

/** A round button. [quiet] draws only the outline. With [icon] it is a circle and [text] is read aloud. */
@Composable
fun Btn(
    text: String, modifier: Modifier = Modifier, quiet: Boolean = false, enabled: Boolean = true,
    label: String = text, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    Box(
        modifier
            .graphicsLayer {
                translationY = if (pressed) 2 * density else 0f
                alpha = if (enabled) 1f else 0.6f
            }
            .then(if (icon != null) Modifier.requiredSize(44.dp) else Modifier.heightIn(min = 44.dp))
            .clip(CircleShape)
            .then(
                if (quiet) Modifier.border(2.dp, p.ink, CircleShape)
                else Modifier.background(p.main).drawBehind {
                    // The darker lip at the bottom edge.
                    val whole = Path().apply {
                        addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(size.height / 2)))
                    }
                    val top = Path().apply {
                        addRoundRect(
                            RoundRect(Rect(Offset(0f, -3 * density), size), CornerRadius(size.height / 2))
                        )
                    }
                    drawPath(Path().apply { op(whole, top, androidx.compose.ui.graphics.PathOperation.Difference) },
                        Color.Black.copy(alpha = 0.18f))
                }
            )
            .clickable(touch, null, enabled, role = Role.Button, onClick = onClick)
            .then(if (label != text || icon != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = if (icon == null) 18.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) icon()
        else Txt(text, Type.sans(15, FontWeight.SemiBold), color = if (quiet) p.ink else p.onMain, maxLines = 1)
    }
}

@Composable
fun Message(text: String, bad: Boolean = false) {
    val p = LocalPalette.current
    Txt(
        text, Type.sans(15, FontWeight.SemiBold),
        Modifier.fillMaxWidth().background(p.paper2, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (bad) p.alert else p.ink,
    )
}

@Composable
fun ModePicker(gun: Gun, value: Mode, modifier: Modifier = Modifier, onPick: (Mode) -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.border(3.dp, p.ink, CircleShape).padding(6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Mode.entries.forEach { mode ->
            val on = mode == value
            val can = mode in gun.modes
            Box(
                Modifier.weight(1f).height(40.dp).clip(CircleShape)
                    .background(if (on) p.ink else Color.Transparent)
                    .selectable(
                        on, remember { MutableInteractionSource() }, null, can, Role.RadioButton
                    ) { onPick(mode) }
                    .graphicsLayer { alpha = if (can) 1f else 0.35f },
                contentAlignment = Alignment.Center,
            ) { FitTxt(mode.label, Type.sans(15, FontWeight.SemiBold), color = if (on) p.paper else p.ink) }
        }
    }
}

/** A slider from 0 to 1. */
@Composable
fun Slide(value: Float, fill: Color, label: String, text: String, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    val change by rememberUpdatedState(onChange)
    Canvas(
        Modifier.fillMaxWidth().height(36.dp)
            .semantics {
                contentDescription = label
                stateDescription = text
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                val thumb = THUMB.toPx()
                fun at(x: Float) = ((x - thumb / 2) / (size.width - thumb)).coerceIn(0f, 1f)
                detectTapGestures { change(at(it.x)) }
            }
            .pointerInput(Unit) {
                val thumb = THUMB.toPx()
                fun at(x: Float) = ((x - thumb / 2) / (size.width - thumb)).coerceIn(0f, 1f)
                detectHorizontalDragGestures(onDragStart = { change(at(it.x)) }) { move, _ ->
                    move.consume()
                    change(at(move.position.x))
                }
            }
    ) {
        val line = 2.5.dp.toPx()
        val track = 10.dp.toPx()
        val thumb = THUMB.toPx()
        val top = (size.height - track) / 2
        val x = value.coerceIn(0f, 1f) * (size.width - thumb)
        drawRoundRect(p.ink, Offset(0f, top), Size(size.width, track), CornerRadius(track))
        val inside = Path().apply {
            addRoundRect(
                RoundRect(line, top + line, size.width - line, top + track - line, CornerRadius(track))
            )
        }
        clipPath(inside) {
            drawRect(p.paper, Offset(0f, top), Size(size.width, track))
            drawRect(fill, Offset(0f, top), Size(x + thumb / 2, track))
        }
        val y = (size.height - thumb) / 2
        drawRoundRect(p.ink, Offset(x, y), Size(thumb, thumb), CornerRadius(9.dp.toPx()))
        val face = Path().apply {
            addRoundRect(RoundRect(x + line, y + line, x + thumb - line, y + thumb - line, CornerRadius(6.5.dp.toPx())))
        }
        clipPath(face) {
            drawRect(p.cap, Offset(x, y), Size(thumb, thumb))
            drawRect(p.capShade, Offset(x, y + thumb - line - 5.dp.toPx()), Size(thumb, 6.dp.toPx()))
        }
    }
}

private val THUMB = 28.dp

@Composable
fun SliderRow(
    label: String, text: String, value: Float, fill: Color, hint: String? = null, onChange: (Float) -> Unit,
) = Column {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Txt(label, Type.sans(16, FontWeight.Bold))
        Txt(text, Type.mono(14))
    }
    Slide(value, fill, label, text, onChange)
    if (hint != null) Txt(hint, Type.sans(14), color = LocalPalette.current.soft)
}

@Composable
fun Field(
    label: String, value: String, modifier: Modifier = Modifier, password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text, action: ImeAction = ImeAction.Done, autofill: ContentType? = null,
    onAction: (() -> Unit)? = null, onChange: (String) -> Unit,
) {
    val p = LocalPalette.current
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        Txt(label, Type.sans(16, FontWeight.Bold))
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                autofill?.let { contentType = it }
            },
            textStyle = Type.sans(17).copy(color = p.ink),
            cursorBrush = SolidColor(p.ink),
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = action, autoCorrectEnabled = false),
            keyboardActions = if (onAction == null) KeyboardActions.Default else KeyboardActions { onAction() },
            interactionSource = touch,
        ) { text ->
            Box(
                Modifier.fillMaxWidth().height(52.dp)
                    .background(p.field, RoundedCornerShape(14.dp))
                    .border(3.dp, if (focused) p.focus else p.ink, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) { text() }
        }
    }
}
