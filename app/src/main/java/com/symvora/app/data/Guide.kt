package com.symvora.app.data

import org.json.JSONObject

data class Choice(val id: String, val name: String, val hint: String? = null, val short: String = name)
data class Level(val label: String, val short: String, val headline: String, val steps: List<String>)
data class Sign(val level: Urgency, val text: String)
data class Tip(val text: String, val ages: List<String>?, val notAges: List<String>, val signs: List<String>?, val first: Boolean)
data class Symptom(
    val id: String,
    val name: String,
    val areas: List<String>,
    val match: String,
    val signs: List<String>,
    val care: List<String>,
    val usual: String,
    val visit: List<String>,
    val urgent: List<String>,
    val source: Source?,
    /** Chest pain and trouble breathing go straight to emergency help, so they have no home-care page. */
    val alarm: Boolean,
)

/** The conditions of a rule or a cause. A null list means "doesn't matter". */
class Match(json: JSONObject) {
    val all = json.listOrNull("all")
    val any = json.listOrNull("any")
    val not = json.listOrNull("not")
    val signs = json.listOrNull("signs")
    val extras = json.listOrNull("extras")
    val ages = json.listOrNull("ages")
    val durations = json.listOrNull("durations")
    val severity = json.listOrNull("severity")
    val min = json.optInt("min", 1)
}
class Rule(val level: Urgency, val because: String, val match: Match)
class PossibleCause(val cause: Cause, val weight: Int, val match: Match)

/** web/public/data/guide.json, which the website uses too. */
class Guide(text: String) {
    private val json = JSONObject(text)
    val ages = choices("ages")
    val durations = choices("durations")
    val severities = choices("severities")
    val extras = choices("extras")
    val areas = choices("areas")
    val levels: Map<Urgency, Level> = json.getJSONObject("levels").let { all ->
        Urgency.entries.associateWith { u -> all.getJSONObject(u.key).let { Level(it.getString("label"), it.getString("short"), it.getString("headline"), it.strings("steps")) } }
    }
    val everyone = json.strings("everyone")
    val signs: Map<String, Sign> = json.getJSONObject("signs").let { all ->
        all.keys().asSequence().associateWith { id -> all.getJSONObject(id).let { Sign(Urgency.of(it.getString("level")), it.getString("text")) } }
    }
    val care: Map<String, Tip> = json.getJSONObject("care").let { all ->
        all.keys().asSequence().associateWith { id ->
            all.getJSONObject(id).let { Tip(it.getString("text"), it.listOrNull("ages"), it.strings("notAges"), it.listOrNull("signs"), it.optBoolean("first")) }
        }
    }
    val symptoms = json.objects("symptoms").map { s ->
        Symptom(
            s.getString("id"), s.getString("name"), s.strings("areas"), s.getString("match"), s.strings("signs"), s.strings("care"),
            s.optString("usual"), s.strings("visit"), s.strings("urgent"),
            s.optJSONObject("source")?.let { Source(it.getString("name"), it.getString("url")) }, s.optBoolean("alarm"),
        )
    }
    val rules = json.objects("rules").map { Rule(Urgency.of(it.getString("level")), it.getString("because"), Match(it.getJSONObject("when"))) }
    val causes = json.objects("causes").map { PossibleCause(Cause(it.getString("name"), it.getString("why")), it.getInt("weight"), Match(it)) }

    private fun choices(key: String) = json.objects(key).map { c ->
        val name = c.getString("name")
        Choice(c.getString("id"), name, c.text("hint"), c.text("short") ?: name)
    }

    fun symptom(id: String) = symptoms.find { it.id == id }
    fun names(ids: List<String>) = ids.mapNotNull { symptom(it)?.name }
    fun level(urgency: Urgency) = levels.getValue(urgency)
}

fun List<Choice>.nameOf(id: String?) = find { it.id == id }?.name

private fun JSONObject.listOrNull(key: String): List<String>? = if (has(key)) strings(key) else null
