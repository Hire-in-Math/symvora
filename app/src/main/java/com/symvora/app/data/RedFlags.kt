package com.symvora.app.data

import org.json.JSONObject

/** Spots emergencies and crises on the phone, so the warning never depends on the AI or the internet. */
class RedFlags(json: String) {
    private val emergency: List<Pair<String, Regex>>
    private val crisis: Regex

    init {
        val root = JSONObject(json)
        val list = root.getJSONArray("emergency")
        emergency = List(list.length()) { i ->
            list.getJSONObject(i).let { it.getString("label") to it.getString("pattern").toRegex(RegexOption.IGNORE_CASE) }
        }
        crisis = root.getString("crisis").toRegex(RegexOption.IGNORE_CASE)
    }

    // Phone keyboards often type a curly apostrophe; the patterns use a straight one.
    private fun clean(text: String) = text.replace('\u2019', '\'')

    fun emergencies(text: String): List<String> =
        clean(text).let { t -> emergency.filter { it.second.containsMatchIn(t) }.map { it.first } }

    fun isCrisis(text: String): Boolean = crisis.containsMatchIn(clean(text))
}
