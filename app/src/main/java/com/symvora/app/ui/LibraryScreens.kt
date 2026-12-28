package com.symvora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symvora.app.BuildConfig
import com.symvora.app.R
import com.symvora.app.Screen
import com.symvora.app.SymvoraViewModel
import com.symvora.app.Tab
import com.symvora.app.data.Entry
import com.symvora.app.data.Look
import com.symvora.app.data.TextSize
import com.symvora.app.data.Urgency
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type

@Composable
fun Guides(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    Page(band = { TabBar(Tab.Guides, model::open) }) {
        Title("Guides")
        Soft("What helps at home, and when to get care. They work without internet.", Modifier.padding(top = 8.dp))
        model.guide.areas.forEach { area ->
            val list = model.guide.symptoms.filter { !it.alarm && it.areas.first() == area.id }
            if (list.isNotEmpty()) {
                Heading(area.name)
                list.forEach { s -> ListRow(s.name, Modifier.clickable(role = Role.Button) { model.go(Screen.GuidePage(s.id)) }, end = { RowIcon(R.drawable.ic_next, paint.soft) }) }
                Rule()
            }
        }
    }
}

@Composable
fun GuidePage(model: SymvoraViewModel, id: String) {
    val guide = model.guide
    val symptom = guide.symptom(id) ?: return
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    val home = symptom.care.map { guide.care.getValue(it) }
        .filter { it.signs == null && (it.ages == null || "adult" in it.ages) && "adult" !in it.notAges }.map { it.text }
    fun signs(level: Urgency) = symptom.signs.map { guide.signs.getValue(it) }.filter { it.level == level }.map { it.text }
    Page(top = { TopBar(null, model::back) }, band = { BandButton("Check my ${symptom.name.lowercase()}") { model.startWith(listOf(id)) } }) {
        Title(symptom.name)
        Soft(symptom.usual, Modifier.padding(top = 8.dp))
        When(Urgency.SelfCare, "At home", home)
        When(Urgency.Routine, "Book a visit if", symptom.visit)
        When(Urgency.Urgent, "Get care within a day if", (symptom.urgent + signs(Urgency.Urgent)).distinct())
        When(Urgency.Emergency, "Get emergency help now if", guide.everyone.map { guide.signs.getValue(it).text } + signs(Urgency.Emergency))
        Soft("This page is for adults. For a child, someone pregnant or someone with a long-term illness, use Check.", Modifier.padding(top = 28.dp))
        symptom.source?.let { source -> LinkText(source.name, paint.ink) { links.openUri(source.url) } }
    }
}

@Composable
private fun When(level: Urgency, heading: String, items: List<String>) {
    val paint = LocalPaint.current
    Row(Modifier.padding(top = 28.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(paint.of(level)))
        Column {
            Text(heading, style = Type.heading, color = paint.ink)
            Bullets(items, paint.line)
        }
    }
}

@Composable
fun History(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    var before by remember { mutableStateOf<List<Entry>?>(null) }
    Page(band = {
        before?.let { entries ->
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Check deleted", Modifier.weight(1f), style = Type.body, color = paint.onPaint)
                LinkText("Undo", paint.onPaint) {
                    model.restore(entries)
                    before = null
                }
            }
        }
        TabBar(Tab.History, model::open)
    }) {
        Title("History")
        if (model.history.isEmpty()) {
            Soft("Your checks will be listed here, so you can track how you feel and show a health worker. They're saved only on this phone.", Modifier.padding(top = 8.dp))
            return@Page
        }
        Spacer(Modifier.height(18.dp))
        model.history.forEach { entry ->
            Rule()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable { model.go(Screen.Result(entry.id)) }.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.padding(top = 5.dp).size(16.dp).background(paint.of(entry.answer.urgency), CircleShape))
                    Column {
                        Text(entry.title, style = Type.strong, color = paint.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(LocalContext.current.timeOf(entry.at), style = Type.small, color = paint.soft)
                        val now = entry.updates.firstOrNull()?.let { ", now ${it.feeling.label.lowercase()}" }.orEmpty()
                        Text(model.guide.level(entry.answer.urgency).label + now, style = Type.small, color = paint.soft)
                    }
                }
                RoundButton(R.drawable.ic_trash, "Delete this check", paint.soft) {
                    before = model.history
                    model.delete(entry)
                }
            }
        }
        Rule()
    }
}

@Composable
fun Settings(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    var deleting by remember { mutableStateOf(false) }
    Page(band = { TabBar(Tab.Settings, model::open) }) {
        Title("Settings")
        Segments("Text size", TextSize.entries, model.textSize, TextSize::label, model::choose)
        Segments("Appearance", Look.entries, model.look, Look::label, model::choose)
        Row(
            Modifier.padding(top = 26.dp, bottom = 18.dp).clip(Rounded).toggleable(model.useAi && model.hasAi, enabled = model.hasAi, role = Role.Switch, onValueChange = model::chooseAi),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Use AI for more detail", style = Type.strong, color = paint.ink)
                Text(
                    if (model.hasAi) "Sends what you type to an AI service. The built-in guide always sets the lowest safe level."
                    else "Not available right now. The built-in guide answers on this phone, and nothing you type is sent.",
                    style = Type.small, color = paint.soft,
                )
            }
            Switch(model.useAi && model.hasAi, null, enabled = model.hasAi, colors = SwitchDefaults.colors(checkedTrackColor = paint.paint, checkedThumbColor = Color.White))
        }
        ListRow("Privacy policy", Modifier.clickable(role = Role.Button) { links.openUri(PRIVACY) }, start = { RowIcon(R.drawable.ic_lock) })
        ListRow("Delete all history", Modifier.clickable(role = Role.Button) { deleting = true }, paint.danger, start = { RowIcon(R.drawable.ic_trash, paint.danger) })
        Rule()
        Soft(
            "Symvora is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Always consult a healthcare professional.",
            Modifier.padding(top = 24.dp),
        )
        Soft("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 14.dp))
    }
    if (deleting) {
        Sheet({ deleting = false }) {
            Text("Delete all history?", style = Type.heading, color = paint.ink)
            Text("Every saved check on this phone will be removed. This can't be undone.", style = Type.body, color = paint.ink)
            BigButton("Delete all", Color(0xFFB3261E)) {
                deleting = false
                model.deleteAll()
                model.open(Tab.History)
            }
            BigButton("Keep", Color.Transparent, paint.ink) { deleting = false }
        }
    }
}
