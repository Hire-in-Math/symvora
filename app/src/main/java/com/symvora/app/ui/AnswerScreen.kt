package com.symvora.app.ui

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.symvora.app.R
import com.symvora.app.SymvoraViewModel
import com.symvora.app.data.Choice
import com.symvora.app.data.Entry
import com.symvora.app.data.Feeling
import com.symvora.app.data.Guide
import com.symvora.app.data.Urgency
import com.symvora.app.data.nameOf
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type
import kotlinx.coroutines.launch

@Composable
fun Result(model: SymvoraViewModel, id: String) {
    val entry = model.history.find { it.id == id } ?: return
    val answer = entry.answer
    val guide = model.guide
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    var summary by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    Page(header = { ResultHeader(model, entry) }, band = { BandButton("Done", onClick = model::home) }) {
        if (answer.steps.isNotEmpty()) {
            Text("What to do now", style = Type.heading, color = paint.ink)
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                answer.steps.forEachIndexed { i, step ->
                    val on = i in entry.done
                    Row(
                        Modifier.fillMaxWidth().clip(Card).background(if (on) Color.Transparent else paint.chalk).border(2.dp, if (on) paint.rule else Color.Transparent, Card)
                            .toggleable(on, role = Role.Checkbox) { model.toggleStep(entry, i) }.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Tick(on)
                        Text(step, style = Type.body, color = if (on) paint.soft else paint.ink)
                    }
                }
            }
        }
        if (answer.watch.isNotEmpty()) {
            Heading(if (answer.urgency == Urgency.Urgent) "Get emergency help if you notice" else "Get care within a day if you notice")
            Bullets(answer.watch, paint.danger)
        }
        if (answer.causes.isNotEmpty()) {
            Heading("What it could be")
            answer.causes.forEach { cause ->
                var open by remember { mutableStateOf(false) }
                ListRow(cause.name, Modifier.clickable(onClickLabel = if (open) "Hide" else "Explain") { open = !open }, end = {
                    Icon(painterResource(R.drawable.ic_next), null, Modifier.size(24.dp).rotate(if (open) 90f else 0f), tint = paint.soft)
                })
                if (open) Soft(cause.why, Modifier.padding(bottom = 14.dp))
            }
            Rule()
        }
        Heading("How is it now?")
        Feelings(model, entry)
        entry.updates.forEach { update ->
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(update.feeling.icon), null, Modifier.size(24.dp), tint = if (update.feeling == Feeling.Worse) paint.danger else paint.ink)
                Text(update.feeling.label, Modifier.weight(1f), style = Type.strong, color = paint.ink)
                Soft(LocalContext.current.timeOf(update.at))
            }
        }
        Heading("What you told us")
        Text(entry.title, style = Type.body, color = paint.ink)
        if (entry.note.isNotEmpty() && entry.note != entry.title) Text("\u201C${entry.note}\u201D", Modifier.padding(top = 4.dp), style = Type.body, color = paint.ink)
        entry.input?.let { input ->
            Soft(listOfNotNull(guide.ages.nameOf(input.age), guide.durations.nameOf(input.duration), guide.severities.nameOf(input.severity)).joinToString(", "), Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(14.dp))
        ListRow("Show this to a health worker", Modifier.clickable(role = Role.Button) { summary = true }, start = { RowIcon(R.drawable.ic_share) })
        ListRow("Report a problem with this answer", Modifier.clickable(role = Role.Button) { reporting = true }, start = { RowIcon(R.drawable.ic_alert) })
        Rule()
        Soft(
            (if (answer.ai) "Written with an AI, checked against Symvora's built-in guide. " else "From Symvora's built-in guide. ") +
                "This is general information, not a diagnosis, and it can be wrong. Talk to a doctor or health worker.",
            Modifier.padding(top = 20.dp),
        )
        answer.sources.forEach { source -> LinkText(source.name, paint.ink) { links.openUri(source.url) } }
    }
    if (summary) SummarySheet(guide, entry) { summary = false }
    if (reporting) ReportSheet(model, entry) { reporting = false }
}

/** The level in one look: colour, headline and thermometer. */
@Composable
private fun ResultHeader(model: SymvoraViewModel, entry: Entry) {
    val answer = entry.answer
    val color = LocalPaint.current.of(answer.urgency)
    Box(Modifier.fillMaxWidth().background(color), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 26.dp)) {
            Row(Modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(R.drawable.ic_back, "Back", Color.White, onClick = model::back)
                Text(model.guide.level(answer.urgency).label, style = Type.strong, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Title(answer.headline, Type.title.copy(color = Color.White), Color.White)
            Spacer(Modifier.height(22.dp))
            Thermometer(answer.urgency, color, Urgency.entries.map { model.guide.level(it).short })
            if (answer.because.isNotEmpty()) {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    answer.because.forEach {
                        Row {
                            Box(Modifier.padding(top = 9.dp, end = 11.dp).size(8.dp).background(Color.White, CircleShape))
                            Text(it, style = Type.body, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RowIcon(@DrawableRes icon: Int, tint: Color = LocalPaint.current.ink) = Icon(painterResource(icon), null, Modifier.size(24.dp), tint = tint)

private val Feeling.icon
    get() = when (this) {
        Feeling.Better -> R.drawable.ic_better
        Feeling.Same -> R.drawable.ic_same
        Feeling.Worse -> R.drawable.ic_worse
    }

@Composable
fun Feelings(model: SymvoraViewModel, entry: Entry) {
    val paint = LocalPaint.current
    var worse by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Feeling.entries.forEach { feeling ->
            Column(
                Modifier.weight(1f).clip(Card).background(paint.chalk).border(2.dp, paint.line, Card).clickable(role = Role.Button) {
                    model.feels(entry, feeling)
                    worse = feeling == Feeling.Worse
                }.heightIn(min = 70.dp).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Icon(painterResource(feeling.icon), null, Modifier.size(25.dp), tint = paint.ink)
                Text(feeling.label, style = Type.small, color = paint.ink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (worse) {
        Sheet({ worse = false }) {
            Text("Sorry it's getting worse", style = Type.heading, color = paint.ink)
            Text("Getting worse is a reason to see a doctor or health worker, today if you can. Check again to see if anything has become urgent.", style = Type.body, color = paint.ink)
            BigButton("Check again") {
                worse = false
                model.checkAgain(entry)
            }
            BigButton("Not now", Color.Transparent, paint.ink) { worse = false }
        }
    }
}

fun Context.timeOf(at: Long): String =
    DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME)

@Composable
private fun SummarySheet(guide: Guide, entry: Entry, onClose: () -> Unit) {
    val paint = LocalPaint.current
    val context = LocalContext.current
    val input = entry.input
    val rows = listOf(
        "When" to context.timeOf(entry.at),
        "Symptoms" to entry.title,
        "Their words" to entry.note.takeIf { it != entry.title },
        "Person" to input?.let { (listOf(guide.ages.nameOf(it.age)) + it.extras.map(guide.extras::nameOf)).filterNotNull().joinToString(", ") },
        "How long" to guide.durations.nameOf(input?.duration),
        "How bad" to guide.severities.nameOf(input?.severity),
        "Warning signs" to input?.let { i -> i.signs.joinToString("; ") { guide.signs.getValue(it).text }.ifEmpty { "None chosen" } },
        "Since then" to entry.updates.joinToString(", ") { "${it.feeling.label} (${context.timeOf(it.at)})" },
        "Symvora's level" to guide.level(entry.answer.urgency).label,
    ).filter { !it.second.isNullOrEmpty() }
    Sheet(onClose) {
        Text("For your health worker", style = Type.heading, color = paint.ink)
        rows.forEach { (name, value) ->
            Row {
                Soft(name, Modifier.width(126.dp))
                Text(value.orEmpty(), Modifier.weight(1f), style = Type.strong, color = paint.ink)
            }
        }
        BigButton("Share") {
            val text = "Symvora summary\n" + rows.joinToString("\n") { "${it.first}: ${it.second}" } + "\nSelf-reported. Not a diagnosis."
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
        }
        BigButton("Close", Color.Transparent, paint.ink, onClick = onClose)
    }
}

private val Reasons = listOf(Choice("wrong", "It seems wrong"), Choice("unsafe", "It could be unsafe"), Choice("offensive", "It's offensive"), Choice("other", "Something else"))

@Composable
private fun ReportSheet(model: SymvoraViewModel, entry: Entry, onClose: () -> Unit) {
    val paint = LocalPaint.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("The answer is sent to the Symvora team without your symptoms.") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    Sheet(onClose) {
        Text(if (sent) "Report sent" else "What's wrong with this answer?", style = Type.heading, color = paint.ink)
        if (sent) {
            Text("Thanks. This helps make Symvora safer.", style = Type.body, color = paint.ink)
            BigButton("Close", onClick = onClose)
            return@Sheet
        }
        Options(Reasons, listOfNotNull(reason)) { reason = it }
        Soft(note)
        BigButton("Send report", enabled = !sending) {
            val chosen = reason
            if (chosen == null) {
                note = "Choose a reason first."
            } else {
                scope.launch {
                    sending = true
                    sent = model.report(chosen, entry)
                    if (!sent) note = "The report did not go through. Check your connection and try again."
                    sending = false
                }
            }
        }
        BigButton("Cancel", Color.Transparent, paint.ink, onClick = onClose)
    }
}
