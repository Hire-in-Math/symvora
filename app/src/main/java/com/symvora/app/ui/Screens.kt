package com.symvora.app.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symvora.app.BuildConfig
import com.symvora.app.R
import com.symvora.app.Screen
import com.symvora.app.SymvoraViewModel
import com.symvora.app.Tab
import com.symvora.app.data.Age
import com.symvora.app.data.Duration
import com.symvora.app.data.Entry
import com.symvora.app.data.Look
import com.symvora.app.data.Severity
import com.symvora.app.data.TextSize
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type
import kotlinx.coroutines.launch

private const val PRIVACY = BuildConfig.SERVER + "/privacy.html"
private const val MAX_TEXT = 900
private val Common = listOf("Fever", "Cough", "Headache", "Sore throat", "Stomach pain", "Vomiting", "Diarrhea", "Rash", "Dizziness", "Tiredness")

@Composable
fun SymvoraScreens(model: SymvoraViewModel) {
    // A new key per screen, so each one opens scrolled to the top.
    key(model.screen) {
        when (val screen = model.screen) {
            Screen.Welcome -> Welcome(model)
            Screen.Check -> Check(model)
            Screen.Waiting -> Waiting(model)
            Screen.Crisis -> Crisis(model)
            Screen.History -> History(model)
            Screen.Settings -> Settings(model)
            is Screen.Result -> Result(model, screen)
        }
    }
}

@Composable
private fun Welcome(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    Wall(band = {
        Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Fact(R.drawable.ic_check, "Symvora gives general information from an AI, which can be wrong. It isn't a doctor and doesn't diagnose.")
            Fact(R.drawable.ic_phone, "In an emergency, call your local emergency number.")
            Fact(R.drawable.ic_lock, "What you type is sent to an AI service to get an answer. Your history stays on this phone.")
        }
        LinkText("Read the privacy policy", paint.onPaint, Modifier.padding(start = 38.dp)) { links.openUri(PRIVACY) }
        BandButton("I understand, continue", onClick = model::agree)
        Spacer(Modifier.height(22.dp))
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.size(44.dp))
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(44.dp))
            }
            Text("Symvora", style = Type.heading, color = paint.ink)
        }
        Spacer(Modifier.height(44.dp))
        Title("Not feeling well?", Type.hero)
        Soft("Describe your symptoms. You'll see what it could be, how urgent it is and what to do next.", Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Fact(@DrawableRes icon: Int, text: String) {
    val paint = LocalPaint.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = paint.stripe)
        Text(text, style = Type.body, color = paint.onPaint)
    }
}

@Composable
private fun Check(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val draft = model.draft
    val symptoms = draft.symptoms
    Wall(band = {
        BandButton("Check symptoms", enabled = symptoms.length >= 3, onClick = model::check)
        TabBar(Tab.Check, model::open)
    }) {
        Title("What's bothering you?")
        Soft("Tap what fits, or write it in your own words and language.", Modifier.padding(top = 8.dp, bottom = 20.dp))
        OutlinedTextField(
            value = draft.text,
            onValueChange = { model.draft = draft.copy(text = it.take(MAX_TEXT)) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Describe your symptoms" },
            textStyle = Type.body,
            placeholder = { Soft("For example: burning stomach pain after meals since Monday. I take medicine for blood pressure.") },
            minLines = 4,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = paint.ink,
                unfocusedTextColor = paint.ink,
                focusedContainerColor = paint.chalk,
                unfocusedContainerColor = paint.chalk,
                focusedBorderColor = paint.ink,
                unfocusedBorderColor = paint.line,
                cursorColor = paint.ink,
            ),
        )
        // Right under the text box, so it stays in view while typing.
        if (!model.redFlags.isCrisis(symptoms)) EmergencyNote(model.redFlags.emergencies(symptoms))
        Spacer(Modifier.height(14.dp))
        Chips(Common, draft.chips) { model.draft = draft.copy(chips = it) }
        model.error?.let { Text(it, Modifier.padding(top = 18.dp), style = Type.strong, color = paint.danger) }
        Segments("Who is it for?", Age.entries, draft.age, Age::label) { model.draft = draft.copy(age = it) }
        Segments("How long has it lasted?", Duration.entries, draft.duration, Duration::label) { model.draft = draft.copy(duration = it) }
        Segments("How bad is it?", Severity.entries, draft.severity, Severity::label) { model.draft = draft.copy(severity = it) }
    }
}

@Composable
private fun Waiting(model: SymvoraViewModel) {
    BackHandler(onBack = model::cancel)
    Wall(band = {
        BandButton("Cancel", onClick = model::cancel)
        Spacer(Modifier.height(18.dp))
    }) {
        Thermometer(null)
        Spacer(Modifier.height(24.dp))
        Title("Checking your symptoms")
        Soft("This can take up to a minute.", Modifier.padding(top = 8.dp))
        EmergencyNote(model.redFlags.emergencies(model.draft.symptoms))
    }
}

@Composable
private fun Result(model: SymvoraViewModel, screen: Screen.Result) {
    val paint = LocalPaint.current
    val answer = screen.entry.answer
    var reporting by remember { mutableStateOf(false) }
    BackHandler { model.open(screen.from) }
    Wall(band = {
        BandButton("New check") { model.open(Tab.Check) }
        TabBar(screen.from, model::open)
    }) {
        if (screen.from == Tab.History) {
            Row(
                Modifier.offset(x = (-8).dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { model.open(Tab.History) }
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(painterResource(R.drawable.ic_back), null, Modifier.size(24.dp), tint = paint.ink)
                Text("History", style = Type.strong, color = paint.ink)
            }
            Spacer(Modifier.height(8.dp))
        }
        Thermometer(answer.urgency)
        Text(answer.urgency.label, Modifier.padding(top = 24.dp, bottom = 4.dp), style = Type.button, color = paint.of(answer.urgency))
        Title(answer.headline, Type.headline)
        EmergencyNote(model.redFlags.emergencies(screen.entry.symptoms))
        if (answer.steps.isNotEmpty()) {
            Heading("What to do now")
            answer.steps.forEachIndexed { i, step -> Item("${i + 1}.", paint.ink, step) }
        }
        if (answer.watch.isNotEmpty()) {
            Heading("Get medical care if you notice")
            answer.watch.forEach { Item("\u2022", paint.danger, it) }
        }
        if (answer.causes.isNotEmpty()) {
            Heading("What it could be")
            answer.causes.forEach {
                Rule()
                Column(Modifier.padding(vertical = 13.dp)) {
                    Text(it.name, style = Type.button.copy(fontSize = Type.body.fontSize), color = paint.ink)
                    Text(it.why, style = Type.body, color = paint.ink)
                }
            }
            Rule()
        }
        Soft("You wrote: ${screen.entry.symptoms}", Modifier.padding(top = 30.dp))
        Soft(
            "This is general information from an AI and can be wrong. It isn't a diagnosis. Talk to a doctor or health worker about your symptoms.",
            Modifier.padding(top = 18.dp),
        )
        LinkText("Report this answer", paint.ink) { reporting = true }
    }
    if (reporting) ReportDialog(model, screen.entry) { reporting = false }
}

@Composable
private fun Item(mark: String, markColor: Color, text: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Text(mark, Modifier.width(28.dp), style = Type.button.copy(fontSize = Type.body.fontSize), color = markColor)
        Text(text, style = Type.body, color = LocalPaint.current.ink)
    }
}

@Composable
private fun Crisis(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    BackHandler(onBack = model::leaveCrisis)
    Wall(band = {
        BandButton("Go back", onClick = model::leaveCrisis)
        Spacer(Modifier.height(18.dp))
    }) {
        Title("You deserve help right now")
        Soft(
            "Thank you for writing that down. Symvora can't support you the way a person can, so please reach out to someone now.",
            Modifier.padding(top = 8.dp, bottom = 18.dp),
        )
        Item("\u2022", paint.ink, "If you are in danger, call your local emergency number or go to the nearest hospital.")
        Item("\u2022", paint.ink, "In the US or Canada, call or text 988 at any time.")
        Item("\u2022", paint.ink, "Elsewhere, findahelpline.com lists free helplines by country.")
        LinkText("Open findahelpline.com", paint.ink, Modifier.padding(start = 28.dp)) { links.openUri("https://findahelpline.com") }
        Item("\u2022", paint.ink, "Tell someone you trust how you feel, and ask them to stay with you.")
        Soft("What you wrote was not saved to your history.", Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun History(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val context = LocalContext.current
    BackHandler { model.open(Tab.Check) }
    Wall(band = { TabBar(Tab.History, model::open) }) {
        Title("History")
        if (model.history.isEmpty()) {
            Soft("Your past checks will be listed here. They're saved only on this phone.", Modifier.padding(top = 8.dp))
        } else {
            Spacer(Modifier.height(18.dp))
            model.history.forEach { entry ->
                Rule()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable { model.open(entry) }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(16.dp).background(paint.of(entry.answer.urgency), CircleShape))
                        Column {
                            Text(entry.symptoms, style = Type.strong, color = paint.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val date = DateUtils.formatDateTime(context, entry.at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME)
                            Text(entry.answer.urgency.label, style = Type.small, color = paint.soft)
                            Text(date, style = Type.small, color = paint.soft)
                        }
                    }
                    IconButton(onClick = { model.delete(entry) }) {
                        Icon(painterResource(R.drawable.ic_trash), "Delete this check", Modifier.size(24.dp), tint = paint.soft)
                    }
                }
            }
            Rule()
        }
    }
}

@Composable
private fun Settings(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    var deleting by remember { mutableStateOf(false) }
    BackHandler { model.open(Tab.Check) }
    Wall(band = { TabBar(Tab.Settings, model::open) }) {
        Title("Settings")
        Segments("Text size", TextSize.entries, model.textSize, TextSize::label, model::choose)
        Segments("Appearance", Look.entries, model.look, Look::label, model::choose)
        Spacer(Modifier.height(28.dp))
        Rule()
        SettingRow("Privacy policy", paint.ink) { links.openUri(PRIVACY) }
        Rule()
        SettingRow("Delete all history", paint.danger) { deleting = true }
        Rule()
        Soft(
            "Symvora is not a medical device and does not diagnose, treat, cure or prevent any medical condition. Always consult a healthcare professional.",
            Modifier.padding(top = 24.dp),
        )
        Soft("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 14.dp))
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            containerColor = paint.wall,
            title = { Text("Delete all history?", style = Type.heading, color = paint.ink) },
            text = { Text("Every saved check on this phone will be removed. This can't be undone.", style = Type.body, color = paint.ink) },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Keep", style = Type.strong, color = paint.ink) } },
            confirmButton = {
                TextButton(onClick = { model.deleteAll(); deleting = false; model.open(Tab.History) }) {
                    Text("Delete all", style = Type.strong, color = paint.danger)
                }
            },
        )
    }
}

@Composable
private fun SettingRow(label: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 58.dp), contentAlignment = Alignment.CenterStart) {
        Text(label, style = Type.strong, color = color)
    }
}

@Composable
private fun LinkText(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, style = Type.strong, color = color, textDecoration = TextDecoration.Underline)
    }
}

@Composable
private fun ReportDialog(model: SymvoraViewModel, entry: Entry, onClose: () -> Unit) {
    val paint = LocalPaint.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("The answer is sent to the Symvora team without your symptoms.") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = paint.wall,
        title = { Text(if (sent) "Report sent" else "What's wrong with this answer?", style = Type.heading, color = paint.ink) },
        text = {
            if (sent) {
                Text("Thanks. This helps make Symvora safer.", style = Type.body, color = paint.ink)
            } else {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        "wrong" to "It seems wrong",
                        "unsafe" to "It could be unsafe",
                        "offensive" to "It's offensive",
                        "other" to "Something else",
                    ).forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth().selectable(reason == value, role = Role.RadioButton) { reason = value }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(reason == value, onClick = null)
                            Text(label, style = Type.body, color = paint.ink)
                        }
                    }
                    Soft(note, Modifier.padding(top = 10.dp))
                }
            }
        },
        dismissButton = if (sent) null else {
            { TextButton(onClick = onClose) { Text("Cancel", style = Type.strong, color = paint.ink) } }
        },
        confirmButton = {
            TextButton(
                enabled = !sending,
                onClick = {
                    val chosen = reason
                    when {
                        sent -> onClose()
                        chosen == null -> note = "Choose a reason first."
                        else -> scope.launch {
                            sending = true
                            sent = model.report(chosen, entry)
                            if (!sent) note = "The report did not go through. Check your connection and try again."
                            sending = false
                        }
                    }
                },
            ) { Text(if (sent) "Close" else "Send report", style = Type.strong, color = paint.of(com.symvora.app.data.Urgency.SelfCare)) }
        },
    )
}
