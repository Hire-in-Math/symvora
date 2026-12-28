package com.symvora.app.data

import org.json.JSONObject

/**
 * Turns answers into an urgency level and advice, with no AI and no internet.
 * This is web/public/js/engine.js in Kotlin. web/test/cases.json keeps the two in step.
 */
object Engine {
    // Phone keyboards often type a curly apostrophe; the patterns use a straight one.
    private fun clean(text: String) = text.replace('\u2019', '\'')
    private val negated = Regex("(^|[^a-z])(no|not|without|never|don'?t have|do not have|doesn'?t have|haven'?t had|isn'?t|not having)( any| a| an| really)?( signs? of)?\\s*$", RegexOption.IGNORE_CASE)

    /** True if the pattern appears and isn't directly ruled out, as in "no chest pain". */
    fun mentions(pattern: String, text: String): Boolean {
        val t = clean(text)
        return Regex(pattern, RegexOption.IGNORE_CASE).findAll(t).any { !negated.containsMatchIn(t.substring(0, it.range.first)) }
    }

    fun detect(guide: Guide, text: String): List<String> = guide.symptoms.filter { mentions(it.match, text) }.map { it.id }

    /** The warning signs worth asking about, most serious first. */
    fun signsFor(guide: Guide, symptoms: List<String>): List<String> {
        val ids = (guide.everyone + guide.symptoms.filter { it.id in symptoms }.flatMap { it.signs }).distinct()
            // Already chosen as symptoms, so don't ask again.
            .filterNot { (it == "breath" && "breathless" in symptoms) || (it == "chest" && "chest_pain" in symptoms) }
        val (serious, others) = ids.partition { guide.signs.getValue(it).level == Urgency.Emergency }
        return serious + others
    }

    /** Takes one item from each list in turn, without repeats. */
    private fun interleave(lists: List<List<String>>, max: Int): List<String> {
        val out = LinkedHashSet<String>()
        for (i in 0 until (lists.maxOfOrNull { it.size } ?: 0)) for (list in lists) if (out.size < max) list.getOrNull(i)?.let(out::add)
        return out.toList()
    }

    private fun List<String>?.allows(id: String?) = this == null || id in this
    private infix fun List<String>.overlap(other: List<String>) = count { it in other }

    fun assess(guide: Guide, input: Input): Answer {
        val chosen = guide.symptoms.filter { it.id in input.symptoms }

        val reasons = mutableListOf<Pair<Urgency, String>>()
        input.flagged.forEach { reasons += Urgency.Emergency to "You mentioned $it." }
        input.signs.forEach { id -> guide.signs.getValue(id).let { reasons += it.level to "${it.text}." } }
        for (rule in guide.rules) {
            val m = rule.match
            if (m.all != null && m.all.overlap(input.symptoms) < m.all.size) continue
            if (m.any != null && m.any.overlap(input.symptoms) == 0) continue
            if (m.extras != null && m.extras.overlap(input.extras) == 0) continue
            if (!m.ages.allows(input.age) || !m.durations.allows(input.duration) || !m.severity.allows(input.severity)) continue
            reasons += rule.level to rule.because
        }
        val urgency = reasons.maxOfOrNull { it.first } ?: Urgency.SelfCare

        val causes = guide.causes
            .filter { (_, m) ->
                !(m.all != null && m.all.overlap(input.symptoms) < m.all.size) &&
                    !(m.any != null && m.any.overlap(input.symptoms) < m.min) &&
                    !(m.not != null && m.not.overlap(input.symptoms) > 0) &&
                    !(m.signs != null && m.signs.overlap(input.signs) == 0) &&
                    m.durations.allows(input.duration)
            }
            .sortedByDescending { it.weight + (it.match.all.orEmpty() + it.match.any.orEmpty()).overlap(input.symptoms) }
            .take(3)
            .map { it.cause }

        val tips = chosen.map { s ->
            s.care.filter { id ->
                val tip = guide.care.getValue(id)
                tip.ages.allows(input.age) && input.age !in tip.notAges && (tip.signs == null || tip.signs.overlap(input.signs) > 0)
            }
        }
        val first = tips.flatten().distinct().filter { guide.care.getValue(it).first }
        val rest = interleave(tips, 99).filter { it !in first }
        val level = guide.level(urgency)
        val steps = if (urgency == Urgency.Emergency) level.steps else (level.steps + (first + rest).map { guide.care.getValue(it).text }).take(6)

        val watch = when (urgency) {
            Urgency.Emergency -> emptyList()
            Urgency.Urgent -> signsFor(guide, input.symptoms)
                .filter { guide.signs.getValue(it).level == Urgency.Emergency && it !in input.signs }
                .map { guide.signs.getValue(it).text }.take(4)
            else -> interleave(chosen.map { it.urgent }, 4)
        }
        return Answer(
            urgency = urgency,
            headline = level.headline,
            because = reasons.filter { it.first == urgency }.map { it.second }.distinct().take(3),
            causes = causes,
            steps = steps,
            watch = watch,
            sources = chosen.mapNotNull { it.source }.distinctBy { it.url }.take(4),
        )
    }

    private operator fun PossibleCause.component1() = cause
    private operator fun PossibleCause.component2() = match

    /** Adds an AI answer on top of the guide's. The AI can raise the urgency but never lower it. */
    fun combine(guide: Answer, ai: Answer): Answer {
        if (guide.urgency == Urgency.Emergency) return guide
        val raised = ai.urgency > guide.urgency
        val trusted = ai.urgency >= guide.urgency
        return guide.copy(
            urgency = maxOf(guide.urgency, ai.urgency),
            headline = if (trusted) ai.headline else guide.headline,
            because = if (raised) emptyList() else guide.because,
            causes = ai.causes.ifEmpty { guide.causes },
            steps = if (trusted) ai.steps.ifEmpty { guide.steps } else guide.steps,
            watch = ai.watch.ifEmpty { guide.watch },
            ai = true,
        )
    }
}

/** Spots emergencies and crises in what the person writes, on the phone, so it never depends on the internet. */
class RedFlags(text: String) {
    private val json = JSONObject(text)
    private val emergency = json.objects("emergency").map { it.getString("label") to it.getString("pattern") }
    private val crisis = json.getString("crisis").toRegex(RegexOption.IGNORE_CASE)

    fun emergencies(text: String): List<String> = emergency.filter { Engine.mentions(it.second, text) }.map { it.first }
    fun isCrisis(text: String): Boolean = crisis.containsMatchIn(text.replace('\u2019', '\''))
}
