package com.symvora.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.symvora.app.R
import com.symvora.app.data.Urgency

/** A painted clinic wall: pale above, glossy green below, with a yellow line between them. */
class Paint(
    val dark: Boolean,
    val wall: Color,
    val chalk: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val rule: Color,
    val paint: Color,
    val paintDeep: Color,
    val stripe: Color,
    val alert: Color,
    val pick: Color,
    val danger: Color,
    private val emergency: Color,
    private val urgent: Color,
    private val routine: Color,
    private val selfCare: Color,
) {
    val onPaint = Color.White
    val onPaintSoft = Color(0xFFC9E0D7)

    /** What a tick or a filled dot is drawn in. */
    val mark get() = if (dark) stripe else paint
    val onMark get() = if (dark) Color(0xFF10302A) else Color.White

    /** Dark enough for white text on top, in both themes. */
    fun of(urgency: Urgency) = when (urgency) {
        Urgency.Emergency -> emergency
        Urgency.Urgent -> urgent
        Urgency.Routine -> routine
        Urgency.SelfCare -> selfCare
    }
}

private val Day = Paint(
    dark = false,
    wall = Color(0xFFE6F0E9), chalk = Color.White, ink = Color(0xFF10302A), soft = Color(0xFF456058),
    line = Color(0xFF9DB5AA), rule = Color(0xFFC9DACF),
    paint = Color(0xFF1F5D52), paintDeep = Color(0xFF17483F), stripe = Color(0xFFEBC45F), alert = Color(0xFFFBE4E1),
    pick = Color(0xFFF7E3A6), danger = Color(0xFFB3261E),
    emergency = Color(0xFFB3261E), urgent = Color(0xFFA84300), routine = Color(0xFF6F5800), selfCare = Color(0xFF1F6B45),
)

private val Night = Paint(
    dark = true,
    wall = Color(0xFF0D1B17), chalk = Color(0xFF152823), ink = Color(0xFFEAF4EE), soft = Color(0xFFA8C1B7),
    line = Color(0xFF55736A), rule = Color(0xFF26403A),
    paint = Color(0xFF1A4D44), paintDeep = Color(0xFF123A33), stripe = Color(0xFFD3AE55), alert = Color(0xFF40201D),
    pick = Color(0xFF4C4320), danger = Color(0xFFFF9A90),
    emergency = Color(0xFFB3261E), urgent = Color(0xFFA84300), routine = Color(0xFF6F5800), selfCare = Color(0xFF1F6B45),
)

val LocalPaint = staticCompositionLocalOf { Day }

/** Atkinson Hyperlegible Next, drawn by the Braille Institute for people with low vision. */
private val Hyper = FontFamily(
    Font(R.font.hyper_regular, FontWeight.Normal),
    Font(R.font.hyper_semibold, FontWeight.SemiBold),
    Font(R.font.hyper_extrabold, FontWeight.ExtraBold),
)

object Type {
    val hero = TextStyle(fontFamily = Hyper, fontWeight = FontWeight.ExtraBold, fontSize = 46.sp, lineHeight = 51.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = Hyper, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val headline = TextStyle(fontFamily = Hyper, fontWeight = FontWeight.ExtraBold, fontSize = 29.sp, lineHeight = 33.sp, letterSpacing = (-0.015).em)
    val heading = TextStyle(fontFamily = Hyper, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 26.sp)
    val body = TextStyle(fontFamily = Hyper, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp)
    val strong = body.copy(fontWeight = FontWeight.SemiBold)
    val button = body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
    val small = body.copy(fontSize = 15.sp, lineHeight = 20.sp)
}

@Composable
fun SymvoraTheme(dark: Boolean, textScale: Float, content: @Composable () -> Unit) {
    val paint = if (dark) Night else Day
    val scheme = if (dark) {
        darkColorScheme(primary = paint.stripe, surface = paint.wall, onSurface = paint.ink, background = paint.wall, onBackground = paint.ink)
    } else {
        lightColorScheme(primary = paint.paint, surface = paint.wall, onSurface = paint.ink, background = paint.wall, onBackground = paint.ink)
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPaint provides paint,
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography(bodyLarge = Type.body, bodyMedium = Type.body, labelLarge = Type.button), content = content)
    }
}
