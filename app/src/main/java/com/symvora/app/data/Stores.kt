package com.symvora.app.data

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import androidx.core.util.writeText
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.io.IOException

/** Past checks, in one private file on the phone. */
class HistoryStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "history.json"))

    fun load(): List<Entry> = try {
        val array = JSONArray(file.openRead().bufferedReader().use { it.readText() })
        // Skips any entry that can't be read, so one bad entry never costs the rest.
        (0 until array.length()).mapNotNull { i -> runCatching { Entry.fromJson(array.getJSONObject(i)) }.getOrNull() }
    } catch (e: IOException) {
        emptyList() // Nothing saved yet.
    } catch (e: JSONException) {
        emptyList()
    }

    fun save(entries: List<Entry>) = file.writeText(JSONArray(entries.map { it.toJson() }).toString())
}

enum class Look(val label: String) { System("Same as phone"), Light("Light"), Dark("Dark") }
enum class TextSize(val label: String, val scale: Float) { Normal("Normal", 1f), Large("Large", 1.15f), ExtraLarge("Extra large", 1.3f) }

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var agreed: Boolean
        get() = prefs.getBoolean("agreed", false)
        set(value) = prefs.edit { putBoolean("agreed", value) }

    var useAi: Boolean
        get() = prefs.getBoolean("useAi", true)
        set(value) = prefs.edit { putBoolean("useAi", value) }

    /** Who the last check was for, so it doesn't have to be picked every time. */
    var person: Pair<String, List<String>>
        get() = (prefs.getString("age", null) ?: "adult") to prefs.getStringSet("extras", null).orEmpty().toList()
        set(value) = prefs.edit { putString("age", value.first).putStringSet("extras", value.second.toSet()) }

    var look: Look
        get() = Look.entries.find { it.name == prefs.getString("look", null) } ?: Look.System
        set(value) = prefs.edit { putString("look", value.name) }

    var textSize: TextSize
        get() = TextSize.entries.find { it.name == prefs.getString("textSize", null) } ?: TextSize.Normal
        set(value) = prefs.edit { putString("textSize", value.name) }
}
