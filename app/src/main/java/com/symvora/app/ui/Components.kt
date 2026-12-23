package com.symvora.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.symvora.app.R
import com.symvora.app.Tab
import com.symvora.app.data.Urgency
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type

private val Edge = 22.dp
private val Rounded = RoundedCornerShape(10.dp)

/** True while the keyboard is open. */
private val LocalTyping = compositionLocalOf { false }

/** The pale wall, which scrolls, above the painted band, which stays put. */
@Composable
fun Wall(band: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val paint = LocalPaint.current
    BoxWithConstraints(Modifier.fillMaxSize().background(paint.wall).imePadding()) {
        // Some phones report the keyboard and others just shrink the window. Losing height covers both.
        val typing = maxHeight < (LocalConfiguration.current.screenHeightDp * 0.8f).dp
        CompositionLocalProvider(LocalTyping provides typing) { WallContent(band, content) }
    }
}

@Composable
private fun WallContent(band: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val paint = LocalPaint.current
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = Edge, end = Edge, top = 26.dp, bottom = 32.dp),
                content = content,
            )
        }
        Box(Modifier.fillMaxWidth().height(5.dp).background(paint.stripe))
        Box(Modifier.fillMaxWidth().background(paint.paint).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = Edge), content = band)
        }
    }
}

@Composable
fun TabBar(current: Tab, onOpen: (Tab) -> Unit) {
    // While typing, the keyboard needs the room more than the tabs do.
    if (LocalTyping.current) {
        Spacer(Modifier.height(12.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).selectableGroup()) {
        TabItem(R.drawable.ic_check, "Check", current == Tab.Check, Modifier.weight(1f)) { onOpen(Tab.Check) }
        TabItem(R.drawable.ic_history, "History", current == Tab.History, Modifier.weight(1f)) { onOpen(Tab.History) }
        TabItem(R.drawable.ic_settings, "Settings", current == Tab.Settings, Modifier.weight(1f)) { onOpen(Tab.Settings) }
    }
}

@Composable
private fun TabItem(@DrawableRes icon: Int, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val paint = LocalPaint.current
    val color = if (selected) paint.onPaint else paint.onPaintSoft
    Column(
        modifier.clip(Rounded).selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 56.dp).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(icon), null, Modifier.size(25.dp), tint = color)
        Text(label, style = Type.small, color = color, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal, maxLines = 1)
    }
}

/** The one main action, white on the painted band. */
@Composable
fun BandButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val paint = LocalPaint.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(Rounded)
            .background(if (enabled) Color.White else paint.paintDeep)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Type.button, color = if (enabled) Color(0xFF184A41) else paint.onPaintSoft, textAlign = TextAlign.Center)
    }
}

@Composable
fun Title(text: String, style: androidx.compose.ui.text.TextStyle = Type.title) {
    Text(text, Modifier.semantics { heading() }, style = style, color = LocalPaint.current.ink)
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 30.dp, bottom = 8.dp).semantics { heading() }, style = Type.heading, color = LocalPaint.current.ink)
}

@Composable
fun Soft(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = Type.body, color = LocalPaint.current.soft)
}

@Composable
fun Rule() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(LocalPaint.current.rule))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(options: List<String>, chosen: Set<String>, onChange: (Set<String>) -> Unit) {
    val paint = LocalPaint.current
    val shape = RoundedCornerShape(50)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        options.forEach { name ->
            val on = name in chosen
            Box(
                Modifier
                    .clip(shape)
                    .background(if (on) paint.ink else Color.Transparent)
                    .border(2.dp, if (on) paint.ink else paint.line, shape)
                    .toggleable(on, role = Role.Checkbox) { onChange(if (on) chosen - name else chosen + name) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 17.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, style = Type.strong, color = if (on) paint.wall else paint.ink)
            }
        }
    }
}

@Composable
fun <T> Segments(legend: String, options: List<T>, chosen: T?, label: (T) -> String, onChoose: (T) -> Unit) {
    val paint = LocalPaint.current
    Text(legend, Modifier.padding(top = 28.dp, bottom = 9.dp), style = Type.strong, color = paint.ink)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(Rounded).background(paint.chalk).border(2.dp, paint.line, Rounded).selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            if (i > 0) Box(Modifier.width(2.dp).fillMaxHeight().background(paint.rule))
            val on = option == chosen
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (on) paint.ink else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onChoose(option) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 3.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = Type.small.copy(fontSize = Type.small.fontSize * 1.05f),
                    color = if (on) paint.wall else paint.ink,
                    fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun EmergencyNote(signs: List<String>) {
    if (signs.isEmpty()) return
    val paint = LocalPaint.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(paint.alert)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(paint.danger))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = paint.danger, fontWeight = FontWeight.ExtraBold)) { append("This can be an emergency: ") }
                append("${signs.joinToString(", ")}. If it's happening now, call your local emergency number or go to the nearest hospital. Don't wait for an answer here.")
            },
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = Type.body,
            color = paint.ink,
        )
    }
}

/** Shows how soon to get care. With no [urgency] it rises and falls while an answer is on its way. */
@Composable
fun Thermometer(urgency: Urgency?) {
    val paint = LocalPaint.current
    val color = urgency?.let(paint::of) ?: paint.of(Urgency.SelfCare)
    val level: Float
    if (urgency == null) {
        val wave by rememberInfiniteTransition(label = "waiting").animateFloat(
            0.1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "level",
        )
        level = wave
    } else {
        val rise = remember(urgency) { Animatable(0.05f) }
        LaunchedEffect(urgency) { rise.animateTo(urgency.fill, tween(900, easing = FastOutSlowInEasing)) }
        level = rise.value
    }
    Column(Modifier.clearAndSetSemantics {}) {
        Canvas(Modifier.fillMaxWidth().height(54.dp)) {
            val line = 3.dp.toPx()
            val r = size.height / 2 - line
            val mid = size.height / 2
            val bulb = Offset(r + line, mid)
            val tube = 14.dp.toPx()
            val start = bulb.x + r
            val end = size.width - line - tube / 2
            val glass = Path().apply {
                op(
                    Path().apply { addOval(Rect(bulb, r)) },
                    Path().apply { addRoundRect(RoundRect(bulb.x, mid - tube, size.width - line, mid + tube, CornerRadius(tube))) },
                    PathOperation.Union,
                )
            }
            drawPath(glass, paint.chalk)
            drawPath(glass, paint.ink, style = Stroke(line))
            Urgency.entries.forEach {
                val x = start + (end - start) * it.fill - 2.dp.toPx()
                drawLine(paint.ink, Offset(x, mid - tube - 4.dp.toPx()), Offset(x, mid - tube + 5.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
            }
            drawCircle(color, r * 0.58f, bulb)
            drawLine(color, bulb, Offset(start + (end - start) * level - 6.dp.toPx(), mid), 10.dp.toPx(), StrokeCap.Round)
        }
        if (urgency != null) {
            Row(Modifier.fillMaxWidth().padding(start = 46.dp, top = 4.dp)) {
                Urgency.entries.forEach {
                    val on = it == urgency
                    Text(
                        it.short,
                        Modifier.weight(1f),
                        style = Type.small,
                        color = if (on) color else paint.soft,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
