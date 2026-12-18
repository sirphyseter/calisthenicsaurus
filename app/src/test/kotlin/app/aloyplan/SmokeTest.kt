package app.aloyplan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.aloyplan.rules.SessionStatus
import app.aloyplan.ui.session.vibrateOnce
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs the real screens against a real database, without a phone. Catches crashes, not looks. */
@RunWith(RobolectricTestRunner::class)
class SmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun storedSessions() =
        runBlocking { (rule.activity.application as AloyApp).repository.rulesInput().sessions }

    private fun anyViewKeepsScreenOn(view: android.view.View): Boolean =
        view.keepScreenOn || (view is android.view.ViewGroup && (0 until view.childCount).any { anyViewKeepsScreenOn(view.getChildAt(it)) })

    private fun waitFor(text: String, substring: Boolean = false) {
        rule.waitUntil(15_000) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) {
        waitFor(text)
        rule.onNodeWithText(text).performScrollTo().performClick()
    }

    /** The tab bar sits outside the scrolling area. */
    private fun tab(text: String) {
        waitFor(text)
        rule.onNodeWithText(text).performClick()
    }

    private fun onboard() {
        waitFor("Start")
        tap("Band")
        tap("Start")
        waitFor("Log a walk")
    }

    @Test
    fun firstStart_showsOnboarding() {
        waitFor("Start")
        rule.onNodeWithText("Start").assertIsNotEnabled()
    }

    @Test
    fun onboarding_toToday() {
        onboard()
        rule.onNodeWithText("Start session").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun fullSession_oneSetEach() {
        onboard()
        tap("Start session")
        tap("Good")
        tap("Next")
        repeat(5) { index ->
            tap("Set done")
            tap("Yes")
            if (index < 4) tap("Skip")
        }
        repeat(4) {
            tap("Start hold")
            tap("Put foot down")
        }
        waitFor("Session logged")
        assertEquals(SessionStatus.COMPLETE, storedSessions().single().status)
        tap("Done")
        waitFor("Log a walk")
        tab("History")
        waitFor("Chair squat: 8 (with hands if needed)")
        waitFor("Simplified dead bug: 5 (lower heels)")
        waitFor("Next day: not answered")
    }

    @Test
    fun tiredSession_isLightened() {
        onboard()
        tap("Start session")
        tap("Tired but otherwise fine")
        tap("One set per exercise today")
        tap("Next")
        tap("Set done")
        tap("Yes")
        tap("Skip")
        waitFor("Wall push-up")
        tap("End session")
        waitFor("Continue session")
    }

    @Test
    fun leavingAtWarmUp_leavesNoSession() {
        onboard()
        tap("Start session")
        tap("Good")
        waitFor("Warm-up")
        tap("End session")
        waitFor("Start session")
        assertTrue(storedSessions().isEmpty())
    }

    @Test
    fun finishWithoutOneLegStand_isComplete() {
        onboard()
        tap("Start session")
        tap("Good")
        tap("Next")
        repeat(5) { index ->
            tap("Set done")
            tap("Yes")
            if (index < 4) tap("Skip")
        }
        tap("Finish without one-leg stand")
        waitFor("Session logged")
        assertEquals(SessionStatus.COMPLETE, storedSessions().single().status)
    }

    @Test
    fun session_keepsScreenOn() {
        onboard()
        tap("Start session")
        waitFor("Good")
        assertTrue(anyViewKeepsScreenOn(rule.activity.window.decorView))
    }

    @Test
    fun restEnd_vibratesOnce() {
        vibrateOnce(rule.activity)
        val vibrator = rule.activity.getSystemService(android.os.Vibrator::class.java)
        assertTrue(org.robolectric.Shadows.shadowOf(vibrator).isVibrating)
    }

    @Test
    fun stopExercise_showsPlanNoteAndMovesOn() {
        onboard()
        tap("Start session")
        tap("Good")
        tap("Next")
        waitFor("Chair squat")
        tap("Stop exercise (pain / feeling unwell)")
        waitFor("Stabbing pain", substring = true)
        tap("Next exercise")
        waitFor("Wall push-up")
    }

    @Test
    fun skip_leavesNoWarning() {
        onboard()
        tap("Start session")
        tap("Very exhausted or ill")
        tap("Skip today")
        waitFor("Log a walk")
        tab("History")
        waitFor("Skipped (exhausted)")
        assertTrue(rule.onAllNodesWithText("missed", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tabs_open() {
        onboard()
        tab("Plan")
        waitFor("Load rule")
        tab("Settings")
        waitFor("Rest timer")
    }
}
