package com.symvora.app

import com.symvora.app.data.Answer
import com.symvora.app.data.Cause
import com.symvora.app.data.Entry
import com.symvora.app.data.RedFlags
import com.symvora.app.data.Urgency
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DataTest {
    private val flags = RedFlags(File("../web/public/data/red-flags.json").readText())

    @Test
    fun entrySurvivesSaving() {
        val entry = Entry("1", 5L, "cough \u201Cbad\u201D", Answer(Urgency.Routine, "See a doctor", listOf(Cause("Cold", "why")), listOf("Rest"), emptyList()))
        assertEquals(entry, Entry.fromJson(JSONObject(entry.toJson().toString())))
    }

    @Test
    fun unknownUrgencyIsRejected() {
        assertThrows(NoSuchElementException::class.java) { Answer.fromJson(JSONObject("""{"urgency":"fine","headline":"x"}""")) }
    }

    @Test
    fun spotsEmergencies() {
        assertEquals(listOf("chest pain"), flags.emergencies("I have chest pain"))
        assertTrue(flags.emergencies("my dad can\u2019t breathe").isNotEmpty())
        assertTrue(flags.emergencies("fever and a stiff neck").isNotEmpty())
        assertTrue(flags.emergencies("runny nose and a mild cough").isEmpty())
    }

    @Test
    fun spotsCrisis() {
        assertTrue(flags.isCrisis("I want to die"))
        assertTrue(flags.isCrisis("I don\u2019t want to live"))
        assertFalse(flags.isCrisis("I cut myself cooking"))
    }

    @Test
    fun draftJoinsChipsAndText() {
        assertEquals("Fever, Cough. since Monday", Draft(text = " since Monday ", chips = linkedSetOf("Fever", "Cough")).symptoms)
        assertEquals("", Draft().symptoms)
    }
}
