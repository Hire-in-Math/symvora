package com.symvora.app.data

import org.json.JSONArray
import org.json.JSONObject

/** How soon the person should get care, lowest first. [fill] is how far the thermometer rises. */
enum class Urgency(val key: String, val fill: Float) {
    SelfCare("self_care", 0.25f), Routine("routine", 0.5f), Urgent("urgent", 0.75f), Emergency("emergency", 1f);

    companion object {
        fun of(key: String) = entries.first { it.key == key }
    }
}

data class Cause(val name: String, val why: String)
data class Source(val name: String, val url: String)

data class Answer(
    val urgency: Urgency,
    val headline: String,
    val because: List<String> = emptyList(),
    val causes: List<Cause> = emptyList(),
    val steps: List<String> = emptyList(),
    val watch: List<String> = emptyList(),
    val sources: List<Source> = emptyList(),
    val ai: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("urgency", urgency.key)
        .put("headline", headline)
        .put("because", JSONArray(because))
        .put("causes", JSONArray(causes.map { JSONObject().put("name", it.name).put("why", it.why) }))
        .put("steps", JSONArray(steps))
        .put("watch", JSONArray(watch))
        .put("sources", JSONArray(sources.map { JSONObject().put("name", it.name).put("url", it.url) }))
        .put("ai", ai)

    companion object {
        /** Throws if the answer has no known urgency or no headline. */
        fun fromJson(json: JSONObject) = Answer(
            urgency = Urgency.of(json.getString("urgency")),
            headline = json.getString("headline"),
            because = json.strings("because"),
            causes = json.objects("causes").map { Cause(it.getString("name"), it.optString("why")) },
            steps = json.strings("steps"),
            watch = json.strings("watch"),
            sources = json.objects("sources").map { Source(it.getString("name"), it.getString("url")) },
            ai = json.optBoolean("ai"),
        )
    }
}

/** What the person told us, in the ids that guide.json uses. */
data class Input(
    val age: String,
    val symptoms: List<String>,
    val extras: List<String> = emptyList(),
    val signs: List<String> = emptyList(),
    val flagged: List<String> = emptyList(),
    val duration: String? = null,
    val severity: String? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("age", age)
        .put("symptoms", JSONArray(symptoms))
        .put("extras", JSONArray(extras))
        .put("signs", JSONArray(signs))
        .put("flagged", JSONArray(flagged))
        .putOpt("duration", duration)
        .putOpt("severity", severity)

    companion object {
        fun fromJson(json: JSONObject) = Input(
            json.getString("age"), json.strings("symptoms"), json.strings("extras"), json.strings("signs"), json.strings("flagged"),
            json.text("duration"), json.text("severity"),
        )
    }
}

enum class Feeling(val key: String, val label: String) { Better("better", "Better"), Same("same", "The same"), Worse("worse", "Worse") }
data class Update(val at: Long, val feeling: Feeling)

/** One finished check, as saved in the history. */
data class Entry(
    val id: String,
    val at: Long,
    val title: String,
    val note: String,
    val input: Input?,
    val answer: Answer,
    val done: List<Int> = emptyList(),
    val updates: List<Update> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("at", at).put("title", title).put("note", note)
        .putOpt("input", input?.toJson())
        .put("answer", answer.toJson())
        .put("done", JSONArray(done))
        .put("updates", JSONArray(updates.map { JSONObject().put("at", it.at).put("feeling", it.feeling.key) }))

    companion object {
        fun fromJson(json: JSONObject) = Entry(
            id = json.getString("id"),
            at = json.getLong("at"),
            // Version 1.1 saved one line of text called "symptoms".
            title = json.text("title") ?: json.optString("symptoms"),
            note = json.optString("note"),
            input = json.optJSONObject("input")?.let(Input::fromJson),
            answer = Answer.fromJson(json.getJSONObject("answer")),
            done = json.optJSONArray("done").let { a -> if (a == null) emptyList() else List(a.length()) { a.getInt(it) } },
            updates = json.objects("updates").mapNotNull { u ->
                Feeling.entries.find { it.key == u.optString("feeling") }?.let { Update(u.getLong("at"), it) }
            },
        )
    }
}

internal fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)
internal fun JSONObject.strings(key: String): List<String> = optJSONArray(key).let { a -> if (a == null) emptyList() else List(a.length()) { a.getString(it) } }
internal fun JSONObject.objects(key: String): List<JSONObject> = optJSONArray(key).let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) } }
