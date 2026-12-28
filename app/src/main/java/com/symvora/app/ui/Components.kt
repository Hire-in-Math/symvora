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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.symvora.app.R
import com.symvora.app.Tab
import com.symvora.app.data.Choice
import com.symvora.app.data.Urgency
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type

private val Edge = 22.dp
private val MaxWidth = 560.dp
val Rounded = RoundedCornerShape(12.dp)
val Card = RoundedCornerShape(14.dp)

/** True while the keyboard is open. */
private val LocalTyping = compositionLocalOf { false }

/** A screen: something fixed on top, a page that scrolls, and a painted band that stays put. */
@Composable
fun Page(
    band: @Composable ColumnScope.() -> Unit,
    top: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    headerColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit,
) {
    Frame(band) {
        Column(Modifier.fillMaxSize()) {
            // Keeps the page from sliding under the clock.
            Spacer(Modifier.fillMaxWidth().background(headerColor).statusBarsPadding())
            top?.invoke()
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                header?.invoke()
                Column(
                    Modifier.widthIn(max = MaxWidth).fillMaxWidth().padding(start = Edge, end = Edge, top = if (top == null) 24.dp else 12.dp, bottom = 34.dp),
                    content = content,
                )
            }
        }
    }
}

/** The painted band at the bottom, with whatever goes above it. */
@Composable
fun Frame(band: @Composable ColumnScope.() -> Unit, content: @Composable () -> Unit) {
    val paint = LocalPaint.current
    BoxWithConstraints(Modifier.fillMaxSize().background(paint.wall).imePadding()) {
        // Some phones report the keyboard and others just shrink the window. Losing height covers both.
        val typing = maxHeight < (LocalConfiguration.current.screenHeightDp * 0.8f).dp
        CompositionLocalProvider(LocalTyping provides typing) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                Stripe()
                Box(Modifier.fillMaxWidth().background(paint.paint).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = MaxWidth).fillMaxWidth().padding(horizontal = 12.dp), content = band)
                }
            }
        }
    }
}

@Composable
fun Stripe() = Box(Modifier.fillMaxWidth().height(5.dp).background(LocalPaint.current.stripe))

@Composable
fun TabBar(current: Tab, onOpen: (Tab) -> Unit) {
    // While typing, the keyboard needs the room more than the tabs do.
    if (LocalTyping.current) return Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).selectableGroup()) {
        TabItem(R.drawable.ic_check, "Check", current == Tab.Check) { onOpen(Tab.Check) }
        TabItem(R.drawable.ic_book, "Guides", current == Tab.Guides) { onOpen(Tab.Guides) }
        TabItem(R.drawable.ic_history, "History", current == Tab.History) { onOpen(Tab.History) }
        TabItem(R.drawable.ic_settings, "Settings", current == Tab.Settings) { onOpen(Tab.Settings) }
    }
}

@Composable
private fun RowScope.TabItem(@DrawableRes icon: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val paint = LocalPaint.current
    val color = if (selected) paint.onPaint else paint.onPaintSoft
    Column(
        Modifier.weight(1f).clip(Rounded).background(if (selected) paint.paintDeep else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 58.dp).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(icon), null, Modifier.size(25.dp), tint = color)
        Text(label, style = Type.small, color = color, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal, maxLines = 1)
    }
}

/** Back arrow, how far along the check is, and a way out. */
@Composable
fun TopBar(step: Int?, onBack: () -> Unit, onCancel: () -> Unit = {}) {
    val paint = LocalPaint.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(R.drawable.ic_back, "Back", paint.ink, onClick = onBack)
        if (step != null) {
            Row(Modifier.weight(1f).padding(horizontal = 12.dp).semantics { contentDescription = "Step $step of 3" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(if (it < step) paint.mark else paint.rule)) }
            }
            Box(Modifier.clip(Rounded).clickable(role = Role.Button, onClick = onCancel).heightIn(min = 48.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text("Cancel", style = Type.strong, color = paint.ink)
            }
        }
    }
}

@Composable
fun RoundButton(@DrawableRes icon: Int, label: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick, modifier.size(48.dp)) { Icon(painterResource(icon), label, Modifier.size(25.dp), tint = tint) }
}

/** The one main action, white on the painted band. */
@Composable
fun BandButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val paint = LocalPaint.current
    Box(Modifier.padding(start = 10.dp, end = 10.dp, top = 16.dp, bottom = 16.dp)) {
        BigButton(label, if (enabled) Color.White else paint.paintDeep, if (enabled) Color(0xFF17483F) else paint.onPaintSoft, enabled, onClick)
    }
}

@Composable
fun BigButton(label: String, color: Color = LocalPaint.current.paint, text: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(Rounded).background(color).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Type.button, color = text, textAlign = TextAlign.Center)
    }
}

@Composable
fun Title(text: String, style: TextStyle = Type.title, color: Color = LocalPaint.current.ink) {
    Text(text, Modifier.semantics { heading() }, style = style, color = color)
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 32.dp, bottom = 8.dp).semantics { heading() }, style = Type.heading, color = LocalPaint.current.ink)
}

@Composable
fun Soft(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = Type.body, color = LocalPaint.current.soft)
}

@Composable
fun Rule() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(LocalPaint.current.rule))
}

@Composable
fun Tick(on: Boolean, round: Boolean = false) {
    val paint = LocalPaint.current
    val shape = if (round) CircleShape else RoundedCornerShape(8.dp)
    Box(
        Modifier.size(29.dp).clip(shape).background(if (on) paint.mark else paint.chalk).border(2.dp, if (on) paint.mark else paint.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(painterResource(R.drawable.ic_tick), null, Modifier.size(18.dp), tint = paint.onMark)
    }
}

/** Big tappable cards. With [many], any number can be on. */
@Composable
fun Options(options: List<Choice>, chosen: List<String>, many: Boolean = false, onTap: (String) -> Unit) {
    val paint = LocalPaint.current
    Column(Modifier.padding(top = 16.dp).then(if (many) Modifier else Modifier.selectableGroup()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        options.forEach { option ->
            val on = option.id in chosen
            val tap = if (many) Modifier.toggleable(on, role = Role.Checkbox) { onTap(option.id) } else Modifier.selectable(on, role = Role.RadioButton) { onTap(option.id) }
            Row(
                Modifier.fillMaxWidth().clip(Card).background(if (on) paint.pick else paint.chalk).border(2.dp, if (on) paint.mark else paint.rule, Card)
                    .then(tap).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Tick(on, round = !many)
                Column {
                    Text(option.name, style = Type.strong, color = paint.ink)
                    option.hint?.let { Text(it, style = Type.small, color = paint.soft) }
                }
            }
        }
    }
}

/** A line in a list, with a divider above it. */
@Composable
fun ListRow(label: String, modifier: Modifier = Modifier, color: Color = LocalPaint.current.ink, start: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = null) {
    Rule()
    Row(modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        start?.invoke()
        Text(label, Modifier.weight(1f), style = Type.strong, color = color)
        end?.invoke()
    }
}

@Composable
fun Bullets(items: List<String>, dot: Color) {
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items.forEach {
            Row {
                Box(Modifier.padding(top = 8.dp, end = 13.dp).size(9.dp).background(dot, CircleShape))
                Text(it, style = Type.body, color = LocalPaint.current.ink)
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
                append("${signs.joinToString(", ")}. If it's happening now, call your local emergency number or go to the nearest hospital.")
            },
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = Type.body,
            color = paint.ink,
        )
    }
}

/** Shows how soon to get care, in white on a header of [color]. With no [urgency] it rises and falls while the AI answers. */
@Composable
fun Thermometer(urgency: Urgency?, color: Color, labels: List<String>) {
    val level: Float
    if (urgency == null) {
        val wave by rememberInfiniteTransition(label = "waiting").animateFloat(
            0.1f, 1f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "level",
        )
        level = wave
    } else {
        val rise = remember(urgency) { Animatable(0.05f) }
        LaunchedEffect(urgency) { rise.animateTo(urgency.fill, tween(1000, easing = FastOutSlowInEasing)) }
        level = rise.value
    }
    Column(Modifier.clearAndSetSemantics {}) {
        Canvas(Modifier.fillMaxWidth().height(50.dp)) {
            val mid = size.height / 2
            val bulb = Offset(mid, mid)
            val tube = 14.dp.toPx()
            val start = mid * 2
            val end = size.width - tube / 2
            drawCircle(Color.White, mid, bulb)
            drawRoundRect(Color.White, Offset(mid, mid - tube), Size(size.width - mid, tube * 2), CornerRadius(tube))
            Urgency.entries.forEach {
                val x = start + (end - start) * it.fill - 6.dp.toPx()
                drawLine(color, Offset(x, mid - tube), Offset(x, mid - tube + 5.dp.toPx()), 3.dp.toPx())
            }
            drawCircle(color, mid * 0.58f, bulb)
            drawLine(color, bulb, Offset(start + (end - start) * level - 10.dp.toPx(), mid), 11.dp.toPx(), StrokeCap.Round)
        }
        if (urgency != null) {
            Row(Modifier.fillMaxWidth().padding(start = 46.dp, top = 6.dp)) {
                Urgency.entries.forEachIndexed { i, it ->
                    val on = it == urgency
                    Text(
                        labels[i], Modifier.weight(1f), style = Type.small, color = Color.White, textAlign = TextAlign.End, maxLines = 1,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal,
                        textDecoration = if (on) TextDecoration.Underline else null,
                    )
                }
            }
        }
    }
}
