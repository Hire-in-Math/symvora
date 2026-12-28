package com.symvora.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.symvora.app.BuildConfig
import com.symvora.app.R
import com.symvora.app.Screen
import com.symvora.app.SymvoraViewModel
import com.symvora.app.data.Choice
import com.symvora.app.data.Engine
import com.symvora.app.data.Urgency
import com.symvora.app.toggle
import com.symvora.app.ui.theme.LocalPaint
import com.symvora.app.ui.theme.Type

const val PRIVACY = BuildConfig.SERVER + "/privacy.html"

@Composable
fun SymvoraScreens(model: SymvoraViewModel) {
    BackHandler(enabled = model.canGoBack, onBack = model::back)
    // A new key per screen, so each one opens scrolled to the top.
    key(model.screen) {
        when (val screen = model.screen) {
            Screen.Welcome -> Welcome(model)
            Screen.Home -> Home(model)
            Screen.Who -> Who(model)
            Screen.Signs -> Signs(model)
            Screen.Details -> Details(model)
            Screen.Waiting -> Waiting(model)
            is Screen.Result -> Result(model, screen.id)
            Screen.Guides -> Guides(model)
            is Screen.GuidePage -> GuidePage(model, screen.id)
            Screen.History -> History(model)
            Screen.Settings -> Settings(model)
            Screen.Crisis -> Crisis(model)
        }
    }
}

@Composable
private fun Welcome(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    Page(band = {
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Fact(R.drawable.ic_shield, "Advice is based on NHS and WHO guidance. It isn't a diagnosis and doesn't replace a doctor.")
            Fact(R.drawable.ic_phone, "In an emergency, call your local emergency number.")
            Fact(R.drawable.ic_lock, "Your history stays on this phone.")
        }
        LinkText("Read the privacy policy", paint.onPaint, Modifier.padding(start = 48.dp)) { links.openUri(PRIVACY) }
        BandButton("I understand, start", onClick = model::agree)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(11.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.size(46.dp))
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(46.dp))
            }
            Text("Symvora", style = Type.heading, color = paint.ink)
        }
        Spacer(Modifier.height(44.dp))
        Title("Feeling unwell? Start here.", Type.hero)
        Soft("Tap where it hurts and answer a few questions. You'll see how soon to get care, what it could be and what to do now.", Modifier.padding(top = 14.dp))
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
private fun Who(model: SymvoraViewModel) {
    val guide = model.guide
    val draft = model.draft
    fun canBePregnant(age: String) = age == "teen" || age == "adult"
    Page(top = { TopBar(1, model::back, model::cancelCheck) }, band = { BandButton("Continue", onClick = model::choosePerson) }) {
        Title("Who is this for?")
        Options(guide.ages, listOf(draft.age)) { age ->
            model.draft = draft.copy(age = age, extras = draft.extras.filter { it != "pregnant" || canBePregnant(age) })
        }
        Heading("Does any of this apply?")
        Soft("Skip it if not.")
        Options(guide.extras.filter { it.id != "pregnant" || canBePregnant(draft.age) }, draft.extras, many = true) {
            model.draft = draft.copy(extras = draft.extras.toggle(it))
        }
    }
}

@Composable
private fun Signs(model: SymvoraViewModel) {
    val guide = model.guide
    val draft = model.draft
    val serious = draft.signs.any { guide.signs.getValue(it).level == Urgency.Emergency }
    val label = if (serious) "See what to do now" else if (draft.signs.isEmpty()) "None of these" else "Continue"
    Page(top = { TopBar(2, model::back, model::cancelCheck) }, band = {
        BandButton(label) { if (serious) model.finish() else model.go(Screen.Details) }
    }) {
        Title("Is any of this happening now?")
        Soft("These signs can't wait. Tap all that fit.", Modifier.padding(top = 8.dp))
        Options(Engine.signsFor(guide, draft.symptoms).map { Choice(it, guide.signs.getValue(it).text) }, draft.signs, many = true) {
            model.draft = draft.copy(signs = draft.signs.toggle(it))
        }
    }
}

@Composable
private fun Details(model: SymvoraViewModel) {
    val guide = model.guide
    val draft = model.draft
    Page(top = { TopBar(3, model::back, model::cancelCheck) }, band = {
        BandButton("See my answer", enabled = draft.duration != null && draft.severity != null, onClick = model::finish)
    }) {
        Title("A little more detail")
        Heading("How long has it lasted?")
        Options(guide.durations, listOfNotNull(draft.duration)) { model.draft = draft.copy(duration = it) }
        Heading("How bad is it?")
        Options(guide.severities, listOfNotNull(draft.severity)) { model.draft = draft.copy(severity = it) }
        Heading("Anything else?")
        TextBox(draft.note, "Anything else", "Medicines, allergies, or what makes it better or worse", minLines = 3) {
            model.draft = draft.copy(note = it.take(SymvoraViewModel.MAX_NOTE))
        }
        EmergencyNote(model.redFlags.emergencies(draft.note))
    }
}

@Composable
private fun Waiting(model: SymvoraViewModel) {
    Page(band = { BandButton("Cancel", onClick = model::home) }) {
        Spacer(Modifier.height(24.dp))
        Thermometer(null, LocalPaint.current.paint, emptyList())
        Spacer(Modifier.height(28.dp))
        Title("Checking with the AI")
        Soft("This can take up to a minute. If it doesn't answer, you'll get the guide's advice.", Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Crisis(model: SymvoraViewModel) {
    val paint = LocalPaint.current
    val links = LocalUriHandler.current
    Page(band = { BandButton("Go back", onClick = model::home) }) {
        Title("You deserve help right now")
        Soft(
            "Thank you for writing that down. Symvora can't support you the way a person can, so please reach out to someone now.",
            Modifier.padding(top = 8.dp, bottom = 18.dp),
        )
        Bullets(
            listOf(
                "If you are in danger, call your local emergency number or go to the nearest hospital.",
                "In the US or Canada, call or text 988 at any time.",
                "Elsewhere, findahelpline.com lists free helplines by country.",
                "Tell someone you trust how you feel, and ask them to stay with you.",
            ),
            paint.ink,
        )
        LinkText("Open findahelpline.com", paint.ink, Modifier.padding(start = 22.dp, top = 6.dp)) { links.openUri("https://findahelpline.com") }
        Soft("What you wrote was not saved or sent.", Modifier.padding(top = 18.dp))
    }
}

/* ---------- shared by the screens ---------- */

@Composable
fun LinkText(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, style = Type.strong, color = color, textDecoration = TextDecoration.Underline)
    }
}

@Composable
fun TextBox(value: String, label: String, placeholder: String, modifier: Modifier = Modifier, minLines: Int = 1, onChange: (String) -> Unit) {
    val paint = LocalPaint.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = Type.body,
        placeholder = { Soft(placeholder) },
        minLines = minLines,
        shape = Card,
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
}

/** A panel that slides up over the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalPaint.current.wall,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
