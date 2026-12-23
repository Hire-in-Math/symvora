package com.symvora.app.data

import org.json.JSONArray
import org.json.JSONObject

/** How soon the person should get care. [fill] is how far the thermometer rises. */
enum class Urgency(val key: String, val label: String, val short: String, val fill: Float) {
    SelfCare("self_care", "Care at home", "Home", 0.25f),
    Routine("routine", "Book a visit if it stays", "Visit", 0.5f),
    Urgent("urgent", "See a health worker within a day", "Soon", 0.75f),
    Emergency("emergency", "Get emergency help now", "Now", 1f);

    companion object {
        fun of(key: String) = entries.first { it.key == key }
    }
}

data class Cause(val name: String, val why: String)

data class Answer(
    val urgency: Urgency,
    val headline: String,
    val causes: List<Cause>,
    val steps: List<String>,
    val watch: List<String>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("urgency", urgency.key)
        .put("headline", headline)
        .put("causes", JSONArray(causes.map { JSONObject().put("name", it.name).put("why", it.why) }))
        .put("steps", JSONArray(steps))
        .put("watch", JSONArray(watch))

    companion object {
        /** Throws if the answer has no known urgency or no headline. */
        fun fromJson(json: JSONObject): Answer {
            val causes = json.optJSONArray("causes") ?: JSONArray()
            return Answer(
                urgency = Urgency.of(json.getString("urgency")),
                headline = json.getString("headline"),
                causes = List(causes.length()) { i ->
                    causes.getJSONObject(i).let { Cause(it.getString("name"), it.optString("why")) }
                },
                steps = json.optJSONArray("steps").strings(),
                watch = json.optJSONArray("watch").strings(),
            )
        }

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else List(length()) { getString(it) }
    }
}

/** One finished check, as saved in the history. */
data class Entry(val id: String, val at: Long, val symptoms: String, val answer: Answer) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("at", at).put("symptoms", symptoms).put("answer", answer.toJson())

    companion object {
        fun fromJson(json: JSONObject) = Entry(
            json.getString("id"), json.getLong("at"), json.getString("symptoms"),
            Answer.fromJson(json.getJSONObject("answer")),
        )
    }
}

enum class Age(val key: String, val label: String) {
    Baby("baby", "Baby"), Child("child", "Child"), Teen("teen", "Teen"), Adult("adult", "Adult"), Older("older", "Over 65")
}

enum class Duration(val key: String, val label: String) {
    Today("today", "Today"), Days("days", "A few days"), Week("week", "A week or more")
}

enum class Severity(val key: String, val label: String) {
    Mild("mild", "Mild"), Moderate("moderate", "Moderate"), Severe("severe", "Severe")
}
