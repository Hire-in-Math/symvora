package com.symvora.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.symvora.app.data.Answer
import com.symvora.app.data.ApiException
import com.symvora.app.data.Engine
import com.symvora.app.data.Entry
import com.symvora.app.data.Feeling
import com.symvora.app.data.Guide
import com.symvora.app.data.HistoryStore
import com.symvora.app.data.Input
import com.symvora.app.data.Look
import com.symvora.app.data.RedFlags
import com.symvora.app.data.Services
import com.symvora.app.data.SettingsStore
import com.symvora.app.data.TextSize
import com.symvora.app.data.Update
import com.symvora.app.data.Urgency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

enum class Tab { Check, Guides, History, Settings }

sealed interface Screen {
    data object Welcome : Screen
    data object Home : Screen
    data object Who : Screen
    data object Signs : Screen
    data object Details : Screen
    data object Waiting : Screen
    data class Result(val id: String) : Screen
    data object Guides : Screen
    data class GuidePage(val id: String) : Screen
    data object History : Screen
    data object Settings : Screen
    data object Crisis : Screen
}

data class Draft(
    val symptoms: List<String> = emptyList(),
    val note: String = "",
    val age: String = "adult",
    val extras: List<String> = emptyList(),
    val signs: List<String> = emptyList(),
    val duration: String? = null,
    val severity: String? = null,
) {
    val hasSomething get() = symptoms.isNotEmpty() || note.length > 2
}

fun <T> List<T>.toggle(item: T) = if (item in this) this - item else this + item

class SymvoraViewModel(app: Application) : AndroidViewModel(app) {
    private val historyStore = HistoryStore(app)
    private val settings = SettingsStore(app)
    private val writing = Mutex()
    private var job: Job? = null
    val guide = Guide(read("guide.json"))
    val redFlags = RedFlags(read("red-flags.json"))

    /** Every screen the person came through, so Back always goes to the last one. */
    private var stack: List<Screen> by mutableStateOf(listOf(if (settings.agreed) Screen.Home else Screen.Welcome))
    val screen get() = stack.last()
    val canGoBack get() = stack.size > 1

    var draft by mutableStateOf(newDraft())
    var history: List<Entry> by mutableStateOf(historyStore.load())
        private set
    var look by mutableStateOf(settings.look)
        private set
    var textSize by mutableStateOf(settings.textSize)
        private set
    var useAi by mutableStateOf(settings.useAi)
        private set
    var hasAi by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch { hasAi = try { Services.api.hasAi() } catch (e: ApiException) { false } }
    }

    private fun read(name: String) = getApplication<Application>().assets.open(name).bufferedReader().use { it.readText() }
    private fun newDraft() = settings.person.let { (age, extras) -> Draft(age = age, extras = extras) }

    fun go(to: Screen) {
        stack = stack + to
    }

    fun home() {
        job?.cancel()
        stack = listOf(Screen.Home)
    }

    fun back() {
        job?.cancel()
        if (canGoBack) stack = stack.dropLast(1)
    }

    fun open(tab: Tab) {
        job?.cancel()
        stack = listOf(Screen.Home) + when (tab) {
            Tab.Check -> emptyList()
            Tab.Guides -> listOf(Screen.Guides)
            Tab.History -> listOf(Screen.History)
            Tab.Settings -> listOf(Screen.Settings)
        }
    }

    fun agree() {
        settings.agreed = true
        home()
    }

    /** Adds the person's own words, plus any symptoms we recognise in them. */
    fun addNote(text: String) {
        if (redFlags.isCrisis(text)) return crisis()
        draft = draft.copy(
            note = listOf(draft.note, text.trim()).filter { it.isNotEmpty() }.joinToString(". ").take(MAX_NOTE),
            symptoms = (draft.symptoms + Engine.detect(guide, text)).distinct(),
        )
    }

    fun startWith(symptoms: List<String>) {
        draft = newDraft().copy(symptoms = symptoms)
        go(Screen.Who)
    }

    fun checkAgain(entry: Entry) {
        val input = entry.input
        if (input == null || input.symptoms.isEmpty()) return home()
        draft = Draft(symptoms = input.symptoms, age = input.age, extras = input.extras)
        go(Screen.Signs)
    }

    fun choosePerson() {
        settings.person = draft.age to draft.extras
        draft = draft.copy(signs = emptyList())
        go(Screen.Signs)
    }

    fun cancelCheck() {
        draft = newDraft()
        home()
    }

    fun finish() {
        val d = draft.copy(note = draft.note.trim())
        if (redFlags.isCrisis(d.note)) return crisis()
        val input = Input(
            age = d.age,
            symptoms = (d.symptoms + Engine.detect(guide, d.note)).distinct(),
            extras = d.extras,
            signs = d.signs,
            flagged = redFlags.emergencies(d.note),
            duration = d.duration,
            severity = d.severity,
        )
        val answer = Engine.assess(guide, input)
        if (!hasAi || !useAi || answer.urgency == Urgency.Emergency) return save(d, input, answer)

        go(Screen.Waiting)
        job = viewModelScope.launch {
            val signs = input.signs.map { guide.signs.getValue(it).text }
            val text = listOf(title(d), d.note, if (signs.isEmpty()) "" else "Warning signs: ${signs.joinToString("; ")}")
                .filter { it.isNotEmpty() }.distinct().joinToString(". ").take(1000)
            val ai = try {
                Services.api.check(text, input) ?: return@launch crisis()
            } catch (e: ApiException) {
                null // The guide's answer stands on its own.
            }
            save(d, input, if (ai == null) answer else Engine.combine(answer, ai))
        }
    }

    private fun title(d: Draft) = guide.names(d.symptoms).mapIndexed { i, n -> if (i == 0) n else n.lowercase() }.joinToString(", ").ifEmpty { d.note }

    private fun save(d: Draft, input: Input, answer: Answer) {
        val entry = Entry(UUID.randomUUID().toString(), System.currentTimeMillis(), title(d), d.note, input, answer)
        store((listOf(entry) + history).take(MAX_HISTORY))
        draft = newDraft()
        stack = listOf(Screen.Home, Screen.Result(entry.id))
    }

    private fun crisis() {
        draft = draft.copy(note = "")
        stack = listOf(Screen.Home, Screen.Crisis)
    }

    fun toggleStep(entry: Entry, step: Int) = change(entry.id) { it.copy(done = it.done.toggle(step)) }
    fun feels(entry: Entry, feeling: Feeling) = change(entry.id) { it.copy(updates = (listOf(Update(System.currentTimeMillis(), feeling)) + it.updates).take(30)) }
    private fun change(id: String, how: (Entry) -> Entry) = store(history.map { if (it.id == id) how(it) else it })
    fun delete(entry: Entry) = store(history.filter { it.id != entry.id })
    fun restore(entries: List<Entry>) = store(entries)
    fun deleteAll() = store(emptyList())

    /** The latest check, if it's time to ask how the person is doing. */
    fun followUp(now: Long = System.currentTimeMillis()): Entry? = history.firstOrNull()?.takeIf { last ->
        !draft.hasSomething && now - last.at in 3 * HOUR..14 * 24 * HOUR && last.updates.none { now - it.at < 20 * HOUR }
    }

    /** Returns true if the report was sent. */
    suspend fun report(reason: String, entry: Entry): Boolean = try {
        Services.api.report(reason, entry.answer)
        true
    } catch (e: ApiException) {
        false
    }

    fun choose(value: Look) {
        look = value
        settings.look = value
    }

    fun choose(value: TextSize) {
        textSize = value
        settings.textSize = value
    }

    fun chooseAi(value: Boolean) {
        useAi = value
        settings.useAi = value
    }

    private fun store(entries: List<Entry>) {
        history = entries
        viewModelScope.launch {
            // Always writes the latest list, so quick changes can't be saved out of order.
            writing.withLock { withContext(Dispatchers.IO) { historyStore.save(history) } }
        }
    }

    companion object {
        const val MAX_NOTE = 600
        private const val MAX_HISTORY = 100
        private const val HOUR = 3_600_000L
    }
}
