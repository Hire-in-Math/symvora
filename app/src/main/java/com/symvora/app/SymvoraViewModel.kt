package com.symvora.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.symvora.app.data.Age
import com.symvora.app.data.ApiException
import com.symvora.app.data.Duration
import com.symvora.app.data.Entry
import com.symvora.app.data.HistoryStore
import com.symvora.app.data.Look
import com.symvora.app.data.RedFlags
import com.symvora.app.data.Services
import com.symvora.app.data.SettingsStore
import com.symvora.app.data.Severity
import com.symvora.app.data.TextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

enum class Tab { Check, History, Settings }

sealed interface Screen {
    data object Welcome : Screen
    data object Check : Screen
    data object Waiting : Screen
    data object Crisis : Screen
    data object History : Screen
    data object Settings : Screen
    data class Result(val entry: Entry, val from: Tab) : Screen
}

data class Draft(
    val text: String = "",
    val chips: Set<String> = emptySet(),
    val age: Age? = Age.Adult,
    val duration: Duration? = null,
    val severity: Severity? = null,
) {
    /** Everything the person told us, as one description. */
    val symptoms: String
        get() = listOf(chips.joinToString(", "), text.trim()).filter { it.isNotEmpty() }.joinToString(". ")
}

class SymvoraViewModel(app: Application) : AndroidViewModel(app) {
    private val historyStore = HistoryStore(app)
    private val settings = SettingsStore(app)
    private val writing = Mutex()
    private var job: Job? = null
    val redFlags = RedFlags(app.assets.open("red-flags.json").bufferedReader().use { it.readText() })

    var screen: Screen by mutableStateOf(if (settings.agreed) Screen.Check else Screen.Welcome)
        private set
    var draft by mutableStateOf(Draft())
    var error: String? by mutableStateOf(null)
        private set
    var history: List<Entry> by mutableStateOf(historyStore.load())
        private set
    var look by mutableStateOf(settings.look)
        private set
    var textSize by mutableStateOf(settings.textSize)
        private set

    fun agree() {
        settings.agreed = true
        screen = Screen.Check
    }

    fun open(tab: Tab) {
        error = null
        screen = when (tab) {
            Tab.Check -> Screen.Check
            Tab.History -> Screen.History
            Tab.Settings -> Screen.Settings
        }
    }

    fun open(entry: Entry) {
        screen = Screen.Result(entry, Tab.History)
    }

    fun check() {
        val request = draft
        val symptoms = request.symptoms
        if (redFlags.isCrisis(symptoms)) {
            screen = Screen.Crisis
            return
        }
        error = null
        screen = Screen.Waiting
        job = viewModelScope.launch {
            try {
                val answer = Services.api.check(symptoms, request.age, request.duration, request.severity)
                if (answer == null) {
                    screen = Screen.Crisis
                    return@launch
                }
                val entry = Entry(UUID.randomUUID().toString(), System.currentTimeMillis(), symptoms, answer)
                store((listOf(entry) + history).take(MAX_HISTORY))
                draft = Draft(age = request.age)
                screen = Screen.Result(entry, Tab.Check)
            } catch (e: ApiException) {
                error = e.message
                screen = Screen.Check
            }
        }
    }

    fun cancel() {
        job?.cancel()
        screen = Screen.Check
    }

    fun leaveCrisis() {
        draft = Draft()
        screen = Screen.Check
    }

    /** Returns true if the report was sent. */
    suspend fun report(reason: String, entry: Entry): Boolean = try {
        Services.api.report(reason, entry.answer)
        true
    } catch (e: ApiException) {
        false
    }

    fun delete(entry: Entry) = store(history.filter { it.id != entry.id })

    fun deleteAll() = store(emptyList())

    fun choose(value: Look) {
        look = value
        settings.look = value
    }

    fun choose(value: TextSize) {
        textSize = value
        settings.textSize = value
    }

    private fun store(entries: List<Entry>) {
        history = entries
        viewModelScope.launch {
            // Always writes the latest list, so quick changes can't be saved out of order.
            writing.withLock { withContext(Dispatchers.IO) { historyStore.save(history) } }
        }
    }

    private companion object {
        const val MAX_HISTORY = 100
    }
}
