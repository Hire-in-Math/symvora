package com.symvora.app

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.symvora.app.data.Age
import com.symvora.app.data.Answer
import com.symvora.app.data.ApiException
import com.symvora.app.data.Cause
import com.symvora.app.data.Duration
import com.symvora.app.data.Services
import com.symvora.app.data.Severity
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
        var failure: String? = null
        val asked = mutableListOf<String>()
        val reports = mutableListOf<String>()

        override suspend fun check(symptoms: String, age: Age?, duration: Duration?, severity: Severity?): Answer {
            asked += symptoms
            failure?.let { throw ApiException(it) }
            return Answer(
                Urgency.Urgent,
                "This needs a check-up soon, sooner if the pain gets worse.",
                listOf(
                    Cause("Stomach infection", "Fever with stomach pain and vomiting could be an infection in the gut."),
                    Cause("Appendicitis", "Pain that moves to the lower right side with a fever could be an inflamed appendix."),
                ),
                listOf("Take small sips of clean water or oral rehydration solution.", "Rest, and don't eat until the vomiting settles.", "See a doctor or clinic today or tomorrow."),
                listOf("Pain that becomes severe or moves to the lower right side", "Blood in vomit or stool", "No urine for 8 hours"),
            )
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
    private fun see(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(1500) // Lets the screen and keyboard catch up with the test.
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/symvora-$name.png")
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    @Test
    fun checkSymptomsThenFindThemInHistory() {
        ActivityScenario.launch(MainActivity::class.java).use { app ->
            see("Not feeling well?")
            shot("1-welcome")
            tap("I understand, continue")

            compose.onNodeWithText("Check symptoms").assertIsNotEnabled()
            shot("2-check")
            tapBelow("Fever")
            tapBelow("Vomiting")
            tapBelow("Today")
            tapBelow("Moderate")
            shot("3-filled")
            tap("Check symptoms")

            see("This needs a check-up soon, sooner if the pain gets worse.")
            assertEquals(listOf("Fever, Vomiting"), api.asked)
            shot("4-answer")

            tapBelow("Report this answer")
            tap("It could be unsafe")
            shot("5-report")
            tap("Send report")
            see("Report sent")
            tap("Close")
            assertEquals(listOf("unsafe"), api.reports)

            tap("History")
            see("Fever, Vomiting")
            shot("6-history")
            tap("Settings")
            tap("Dark")
            shot("7-dark")

            // History and settings must survive the app being restarted.
            app.recreate()
            tap("History")
            tap("Fever, Vomiting")
            see("This needs a check-up soon, sooner if the pain gets worse.")
            shot("8-dark-answer")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("History")
            see("Fever, Vomiting")
        }
    }

    @Test
    fun warnsAboutEmergenciesAndSendsNoCrisisToTheServer() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("I understand, continue")
            compose.onNode(hasSetTextAction()).performTextInput("I have chest pain")
            compose.onNodeWithText("This can be an emergency: chest pain", substring = true).performScrollTo().assertIsDisplayed()
            shot("9-keyboard")
            compose.onNodeWithText("History").assertDoesNotExist() // The tabs make room for the keyboard...
            Espresso.closeSoftKeyboard()
            Thread.sleep(1000)
            see("History") // ...and come back after it.

            api.failure = "Couldn't reach Symvora."
            tap("Check symptoms")
            compose.onNodeWithText("Couldn't reach Symvora.").performScrollTo().assertIsDisplayed()

            compose.onNode(hasSetTextAction()).performScrollTo().performTextInput(" and I want to die")
            Espresso.closeSoftKeyboard()
            tap("Check symptoms")
            see("You deserve help right now")
            assertEquals(1, api.asked.size)
            tap("Go back")
            tap("History")
            see("Your past checks will be listed here. They're saved only on this phone.")
        }
    }
}
