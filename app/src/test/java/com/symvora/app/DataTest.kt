package com.symvora.app

import com.symvora.app.data.Answer
import com.symvora.app.data.Cause
import com.symvora.app.data.Engine
import com.symvora.app.data.Entry
import com.symvora.app.data.Feeling
import com.symvora.app.data.Guide
import com.symvora.app.data.Input
import com.symvora.app.data.RedFlags
import com.symvora.app.data.Update
import com.symvora.app.data.Urgency
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DataTest {
    private val guide = Guide(File("../web/public/data/guide.json").readText())
    private val flags = RedFlags(File("../web/public/data/red-flags.json").readText())

    /** The same cases that web/test/engine.test.mjs runs, so the app and the website always agree. */
    @Test
    fun answersMatchTheWebsite() {
        val cases = JSONArray(File("../web/test/cases.json").readText())
        assertTrue(cases.length() > 30)
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val expected = Answer.fromJson(case.getJSONObject("output"))
            assertEquals(case.getString("name"), expected, Engine.assess(guide, Input.fromJson(case.getJSONObject("input"))))
        }
    }

    @Test
    fun understandsPlainWords() {
        assertEquals(listOf("sore_throat", "cough"), Engine.detect(guide, "My throat hurts and I'm coughing"))
        assertEquals(listOf("headache"), Engine.detect(guide, "no fever but a headache"))
        assertEquals(emptyList<String>(), Engine.detect(guide, "I don\u2019t have a cough"))
    }

    @Test
    fun spotsEmergenciesUnlessRuledOut() {
        assertEquals(listOf("chest pain"), flags.emergencies("no fever, chest pain since noon"))
        assertEquals(emptyList<String>(), flags.emergencies("cough, no chest pain"))
        assertTrue(flags.emergencies("my dad can\u2019t breathe").isNotEmpty())
        assertTrue(flags.emergencies("she is not breathing").isNotEmpty())
    }

    @Test
    fun spotsCrisis() {
        assertTrue(flags.isCrisis("I want to die"))
        assertTrue(flags.isCrisis("I don\u2019t want to live"))
        assertFalse(flags.isCrisis("I cut myself cooking"))
    }

    @Test
    fun aiCanRaiseTheUrgencyButNotLowerIt() {
        val week = Engine.assess(guide, Input("adult", listOf("fever"), duration = "d7", severity = "mild"))
        assertEquals(Urgency.Urgent, week.urgency)
        val kept = Engine.combine(week, Answer(Urgency.SelfCare, "AI", steps = listOf("x")))
        assertEquals(Urgency.Urgent, kept.urgency)
        assertEquals(week.steps, kept.steps)
        assertEquals(Urgency.Emergency, Engine.combine(week, Answer(Urgency.Emergency, "AI")).urgency)
    }

    @Test
    fun entrySurvivesSaving() {
        val entry = Entry(
            "1", 5L, "Cough", "it's \u201Cbad\u201D", Input("adult", listOf("cough"), signs = listOf("cough_blood"), duration = "d1", severity = "mild"),
            Answer(Urgency.Routine, "See a doctor", causes = listOf(Cause("Cold", "why")), steps = listOf("Rest")), listOf(0), listOf(Update(9L, Feeling.Worse)),
        )
        assertEquals(entry, Entry.fromJson(JSONObject(entry.toJson().toString())))
    }

    @Test
    fun readsHistoryFromVersion1() {
        val old = Entry.fromJson(JSONObject("""{"id":"1","at":5,"symptoms":"Fever, Cough","answer":{"urgency":"routine","headline":"See a doctor","causes":[],"steps":["Rest"],"watch":[]}}"""))
        assertEquals("Fever, Cough", old.title)
        assertEquals(null, old.input)
        assertThrows(NoSuchElementException::class.java) { Answer.fromJson(JSONObject("""{"urgency":"fine","headline":"x"}""")) }
    }
}
