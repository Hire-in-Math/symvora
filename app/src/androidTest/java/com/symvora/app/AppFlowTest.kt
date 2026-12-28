package com.symvora.app

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.symvora.app.data.Answer
import com.symvora.app.data.Input
import com.symvora.app.data.Services
import com.symvora.app.data.SymptomApi
import com.symvora.app.data.Urgency
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Walks through the whole app on a real Android system, with a fake server. */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private class FakeApi : SymptomApi {
        var ai = false
        val asked = mutableListOf<String>()
        val reports = mutableListOf<String>()

        override suspend fun hasAi() = ai
        override suspend fun check(symptoms: String, input: Input): Answer {
            asked += symptoms
            return Answer(Urgency.Urgent, "The AI thinks this needs a check-up soon.", steps = listOf("See a clinic tomorrow."))
        }

        override suspend fun report(reason: String, answer: Answer) {
            reports += reason
        }
    }

    private val api = FakeApi()

    @Before
    fun freshInstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "history.json").delete()
        Services.api = api
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun tapBelow(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun pick(area: String) = compose.onNodeWithContentDescription(area).performScrollTo().performClick()
    private fun see(text: String) = compose.onNodeWithText(text).assertIsDisplayed()
    private fun seeBelow(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(1500) // Lets the screen and keyboard catch up with the test.
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/symvora-$name.png")
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    @Test
    fun checkWithoutAiThenFollowUp() {
        ActivityScenario.launch(MainActivity::class.java).use { app ->
            see("Feeling unwell? Start here.")
            shot("1-welcome")
            tap("I understand, start")
            shot("2-home")

            pick("Head")
            shot("3-sheet")
            tap("Headache")
            tap("Done")
            pick("Whole body")
            tap("Fever")
            tap("Done")
            shot("4-chosen")
            tap("Continue")

            see("Who is this for?")
            tap("Continue")
            shot("5-signs")
            tap("None of these")
            compose.onNodeWithText("See my answer").assertIsNotEnabled()
            tap("2 to 4 days")
            tapBelow("Moderate")
            shot("6-details")
            tap("See my answer")

            see("You can usually look after this at home.")
            assertEquals(emptyList<String>(), api.asked)
            shot("7-answer")
            tapBelow("Flu")
            seeBelow("Flu often comes on fast with a fever, aches, tiredness and a cough.")
            shot("8-causes")

            tapBelow("Report a problem with this answer")
            tap("It could be unsafe")
            tap("Send report")
            see("Report sent")
            tap("Close")
            assertEquals(listOf("unsafe"), api.reports)

            tapBelow("Show this to a health worker")
            see("For your health worker")
            shot("9-summary")
            tap("Close")

            tapBelow("Worse")
            tap("Check again")
            see("Is any of this happening now?")
            tap("Stiff neck, or bright light hurts the eyes")
            tap("See what to do now")
            see("Get emergency help now.")
            shot("10-emergency")
            tap("Done")

            tap("Settings")
            tap("Dark")
            shot("11-settings")
            // History and settings must survive the app being restarted.
            app.recreate()
            tap("Check")
            shot("12-dark")
            tap("History")
            compose.onAllNodesWithText("Headache, fever").assertCountEquals(2)
            shot("13-history")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("History")
            compose.onAllNodesWithText("Headache, fever").assertCountEquals(2)
            compose.onAllNodesWithContentDescription("Delete this check")[0].performClick()
            compose.onAllNodesWithText("Headache, fever").assertCountEquals(1)
            tap("Undo")
            compose.onAllNodesWithText("Headache, fever").assertCountEquals(2)
        }
    }

    @Test
    fun ownWordsAndBackButton() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("I understand, start")
            tap("Or type it in your own words")
            compose.onNode(hasSetTextAction()).performTextInput("my throat hurts and chest pain")
            compose.onNodeWithText("This can be an emergency: chest pain", substring = true).assertIsDisplayed()
            shot("14-typing")
            tapBelow("Add what I wrote")
            compose.onNodeWithContentDescription("Remove Sore throat").assertIsDisplayed()
            tapBelow("Continue")
            see("Who is this for?")
            Espresso.pressBack()
            see("Where does it hurt?")

            tap("Or type it in your own words")
            compose.onNode(hasSetTextAction()).performTextInput("I want to die")
            tapBelow("Add what I wrote")
            see("You deserve help right now")
            tap("Go back")

            tap("Guides")
            tapBelow("Cough")
            see("Most coughs clear up within 3 to 4 weeks.")
            shot("15-guide")
            Espresso.pressBack()
            see("What helps at home, and when to get care. They work without internet.")
            tap("History")
            see("Your checks will be listed here, so you can track how you feel and show a health worker. They're saved only on this phone.")
        }
    }

    @Test
    fun aiCanRaiseTheLevel() {
        api.ai = true
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("I understand, start")
            pick("Skin")
            tap("Rash")
            tap("Done")
            tap("Continue")
            tap("Continue")
            tap("None of these")
            tap("Today or yesterday")
            tapBelow("Mild")
            tap("See my answer")
            see("The AI thinks this needs a check-up soon.")
            assertEquals(listOf("Rash"), api.asked)
        }
    }
}
