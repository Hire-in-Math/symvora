package com.symvora.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symvora.app.R
import com.symvora.app.Screen
import com.symvora.app.SymvoraViewModel
import com.symvora.app.Tab
import com.symvora.app.data.Engine
import com.symvora.app.data.Symptom
import com.symvora.app.data.nameOf
import com.symvora.app.toggle
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type

private val Ink = Color(0xFF10302A)

/** Room the title, search box and status bar take above the body map. */
private val ABOVE_MAP = 180.dp

@Composable
fun Home(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val guide = model.guide
    val draft = model.draft
    var area by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    fun count(id: String) = guide.symptoms.count { id in it.areas && it.id in draft.symptoms }

    Frame(band = { TabBar(Tab.Check, model::open) }) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().drawBehind {
                    // The clinic wall: pale above, painted below, with the yellow line between.
                    val line = size.height * 0.62f
                    drawRect(paint.stripe, Offset(0f, line), Size(size.width, 5.dp.toPx()))
                    drawRect(paint.paint, Offset(0f, line + 5.dp.toPx()), Size(size.width, size.height))
                },
            ) {
                // The map grows to fill tall phones and scrolls on short ones.
                val tall = maxHeight
                Column(Modifier.fillMaxWidth().statusBarsPadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 22.dp)) {
                        Spacer(Modifier.height(20.dp))
                        Title("Where does it hurt?")
                        SearchButton { searching = true }
                        model.followUp()?.let { last ->
                            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(Card).background(paint.chalk).padding(16.dp)) {
                                Text("How is it now?", style = Type.button, color = paint.ink)
                                Text(last.title, Modifier.padding(bottom = 12.dp), style = Type.body, color = paint.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Feelings(model, last)
                            }
                        }
                    }
                    Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().height((tall - ABOVE_MAP).coerceIn(400.dp, 560.dp)).padding(horizontal = 12.dp, vertical = 14.dp)) {
                        val chosen = guide.areas.map { it.id }.filter { it != "whole" && it != "skin" && count(it) > 0 }.toSet()
                        BodyFigure(
                            if (chosen.isEmpty() && draft.symptoms.isNotEmpty()) setOf("unwell") else chosen,
                            Modifier.align(Alignment.Center).width(190.dp).fillMaxHeight(),
                        ) { area = it }
                        Column(Modifier.align(Alignment.CenterStart).widthIn(max = 118.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
                            listOf("head", "chest", "limbs", "whole").forEach { id -> AreaPill(model, id, count(id)) { area = id } }
                        }
                        Column(
                            Modifier.align(Alignment.CenterEnd).widthIn(max = 118.dp).fillMaxHeight().padding(bottom = 60.dp),
                            verticalArrangement = Arrangement.SpaceAround,
                            horizontalAlignment = Alignment.End,
                        ) {
                            listOf("throat", "belly", "skin").forEach { id -> AreaPill(model, id, count(id)) { area = id } }
                        }
                    }
                }
            }
            if (draft.hasSomething) Tray(model)
        }
    }

    area?.let { id ->
        Sheet({ area = null }) {
            Text(guide.areas.nameOf(id).orEmpty(), style = Type.title.copy(fontSize = Type.heading.fontSize * 1.2f), color = paint.ink)
            SymptomRows(model, guide.symptoms.filter { id in it.areas })
            BigButton("Done") { area = null }
        }
    }
    if (searching) SearchSheet(model) { searching = false }
}

@Composable
private fun SearchButton(onClick: () -> Unit) {
    val paint = LocalPaint.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(shape).background(paint.chalk).border(2.dp, paint.line, shape)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(24.dp), tint = paint.ink)
        Soft("Or type it in your own words")
    }
}

@Composable
private fun AreaPill(model: SymvoraViewModel, id: String, count: Int, onClick: () -> Unit) {
    val area = model.guide.areas.first { it.id == id }
    val shape = RoundedCornerShape(25.dp)
    Row(
        Modifier.clip(shape).background(if (count > 0) LocalPaint.current.stripe else Color.White).border(2.dp, Ink, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (count > 0) "${area.name}, $count chosen" else area.name }
            .heightIn(min = 49.dp).padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(area.short.replace(", ", ",\n"), Modifier.weight(1f, fill = false), style = Type.small.copy(lineHeight = Type.small.fontSize * 1.15f), color = Ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (count > 0) {
            Box(Modifier.size(23.dp).background(Ink, CircleShape), contentAlignment = Alignment.Center) {
                Text("$count", style = Type.small.copy(lineHeight = Type.small.fontSize), color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** What has been chosen so far, with the way on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tray(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val draft = model.draft
    Stripe()
    Column(
        Modifier.fillMaxWidth().heightIn(max = 300.dp).background(paint.wall).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.symptoms.forEach { id ->
                val name = model.guide.symptom(id)?.name.orEmpty()
                RemoveChip(name, "Remove $name") { model.draft = draft.copy(symptoms = draft.symptoms - id) }
            }
            if (draft.note.isNotEmpty()) RemoveChip("\u201C${draft.note}\u201D", "Remove your note") { model.draft = draft.copy(note = "") }
        }
        EmergencyNote(model.redFlags.emergencies(draft.note))
        BigButton("Continue") { model.go(Screen.Who) }
    }
}

@Composable
private fun RemoveChip(text: String, label: String, onClick: () -> Unit) {
    val paint = LocalPaint.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(paint.chalk).border(2.dp, paint.line, shape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }.heightIn(min = 44.dp).padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, Modifier.weight(1f, fill = false), style = Type.strong, color = paint.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(painterResource(R.drawable.ic_close), null, Modifier.size(17.dp), tint = paint.ink)
    }
}

@Composable
private fun SymptomRows(model: SymvoraViewModel, symptoms: List<Symptom>) {
    Column {
        symptoms.forEach { s ->
            val on = s.id in model.draft.symptoms
            ListRow(
                s.name,
                Modifier.toggleable(on, role = Role.Checkbox) { model.draft = model.draft.copy(symptoms = model.draft.symptoms.toggle(s.id)) },
                start = { Tick(on) },
            )
        }
        if (symptoms.isNotEmpty()) Rule()
    }
}

private val Common = listOf("fever", "cough", "headache", "sore_throat", "stomach_pain", "tired")

@Composable
private fun SearchSheet(model: SymvoraViewModel, onClose: () -> Unit) {
    val guide = model.guide
    var text by rememberSaveable { mutableStateOf("") }
    val query = text.trim()
    val found = remember(query) {
        if (query.length < 2) {
            guide.symptoms.filter { it.id in Common }
        } else {
            val said = Engine.detect(guide, query)
            guide.symptoms.filter { it.id in said || it.name.contains(query, ignoreCase = true) }
        }
    }
    Sheet(onClose) {
        // Inside the sheet, so the text box exists by the time it is asked to take the keyboard.
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        TextBox(text, "Describe your symptoms", "For example: my throat hurts", Modifier.focusRequester(focus)) { text = it.take(300) }
        EmergencyNote(model.redFlags.emergencies(query))
        Soft(if (query.length < 2) "Common symptoms" else if (found.isEmpty()) "No match in the guide. You can still add your words." else "Tap what matches")
        SymptomRows(model, found)
        if (query.length >= 3) {
            BigButton("Add what I wrote") {
                onClose()
                model.addNote(query)
            }
        } else {
            BigButton("Done", onClick = onClose)
        }
    }
}
