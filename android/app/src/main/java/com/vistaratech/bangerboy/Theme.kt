package com.vistaratech.bangerboy

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Cream = Color(0xFFFEF5E1)
val Dark = Color(0xFF141414)

/**
 * paper: page. cap: top of a key. ink: text and outlines. bar: strip at the top. main: main buttons.
 * The same themes are in app/src/theme.js for the website.
 */
@Immutable
data class Palette(
    val id: String, val name: String,
    val paper: Color, val paper2: Color, val cap: Color, val capShade: Color,
    val ink: Color, val bar: Color, val main: Color,
    val onMain: Color = Cream,
    val softAlpha: Float = 0.72f,
    val dark: Boolean = false,
    val field: Color = Color.White,
    val alert: Color = Color(0xFFA82512),
    val good: Color = Color(0xFF1B6E45),
    val red: Color = Color(0xFFED4027),
    val amber: Color = Color(0xFFFEB31D),
    val blue: Color = Color(0xFF154586),
    val green: Color = Color(0xFF1F7A4D),
    val focus: Color = blue,
) {
    val soft = ink.copy(alpha = softAlpha)
    val line = ink.copy(alpha = if (dark) 0.2f else 0.15f)

    operator fun get(color: GunColor) = when (color) {
        GunColor.Red -> red
        GunColor.Amber -> amber
        GunColor.Blue -> blue
        GunColor.Green -> green
    }
}

/** What to draw on top of a gun colour, and the second colour next to it. */
val GunColor.on get() = if (this == GunColor.Amber) Dark else Cream
val GunColor.on2 get() = if (this == GunColor.Amber) Cream else Dark

// Brighter blue and green, so the guns stay easy to see on a dark page.
private fun night(
    id: String, name: String, paper: Color, paper2: Color, field: Color, ink: Color, bar: Color, main: Color,
    onMain: Color,
) = Palette(
    id, name, paper, paper2, cap = paper2, capShade = Color.Black.copy(alpha = 0.38f), ink, bar, main, onMain,
    dark = true, field = field, alert = Color(0xFFFF8E78), good = Color(0xFF62C994),
    red = Color(0xFFE03A22), blue = Color(0xFF2F6FD0), green = Color(0xFF267F51), focus = Color(0xFFFEB31D),
)

val THEMES = listOf(
    Palette(
        "ivory", "Ivory", paper = Cream, paper2 = Color(0xFFF4E9D0), cap = Cream, capShade = Color(0xFFF4E9D0),
        ink = Dark, bar = Dark, main = Color(0xFFED4027),
    ),
    Palette(
        "ocean", "Ocean", paper = Color(0xFFE2F0F7), paper2 = Color(0xFFCCE2EE), cap = Color(0xFFF5FBFE),
        capShade = Color(0xFFCCE2EE), ink = Color(0xFF0B2234), bar = Color(0xFF0B2234), main = Color(0xFF1463B0),
    ),
    Palette(
        "army", "Army", paper = Color(0xFFE9E7D2), paper2 = Color(0xFFD8D5B8), cap = Color(0xFFF6F5E8),
        capShade = Color(0xFFD8D5B8), ink = Color(0xFF1F2519), bar = Color(0xFF1F2519), main = Color(0xFF4C692B),
    ),
    Palette(
        "rose", "Rose", paper = Color(0xFFFFE9EF), paper2 = Color(0xFFF9D2DD), cap = Color(0xFFFFF7F9),
        capShade = Color(0xFFF9D2DD), ink = Color(0xFF2B0F1A), bar = Color(0xFF2B0F1A), main = Color(0xFFC81E5B),
    ),
    night(
        "night", "Night", paper = Color(0xFF191816), paper2 = Color(0xFF2B2925), field = Color(0xFF24221F),
        ink = Cream, bar = Color.Black, main = Color(0xFFCF3019), onMain = Cream,
    ),
    night(
        "midnight", "Midnight", paper = Color(0xFF101930), paper2 = Color(0xFF1E2B4B), field = Color(0xFF18233F),
        ink = Color(0xFFF3EFE2), bar = Color(0xFF070C18), main = Color(0xFFFEB31D), onMain = Dark,
    ),
)

fun themeOf(id: String?) = THEMES.firstOrNull { it.id == id } ?: THEMES.first()

val LocalPalette = staticCompositionLocalOf { THEMES.first() }

object Type {
    private val black = FontFamily(Font(R.font.archivo_black))
    private val bold = FontFamily(Font(R.font.archivo_bold))
    private val inter = FontFamily(
        Font(R.font.inter_regular),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )
    private val mono = FontFamily(
        Font(R.font.mono_medium),
        Font(R.font.mono_bold, FontWeight.Bold),
    )
    private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

    /** The thick, narrow headings. */
    fun display(size: Int) = TextStyle(
        fontFamily = black, fontSize = size.sp, lineHeight = (size * 0.95f).sp, letterSpacing = (-0.01).em,
        lineHeightStyle = tight,
    )

    fun key(size: Int) = TextStyle(fontFamily = bold, fontSize = size.sp)

    fun sans(size: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = inter, fontSize = size.sp, lineHeight = (size * 1.42f).sp, fontWeight = weight)

    fun mono(size: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = mono, fontSize = size.sp, fontWeight = weight)
}
