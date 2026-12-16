package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.bridgelink.android.protocol.MatchShown
import app.bridgelink.android.protocol.SilentRetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.3.4 low items on the phone: L2 "Codes match" only while a code is on screen, L4 the silent-Mac hint. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LowRoundTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun count(tag: String): Int =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size

    private fun recorder(): PhoneActions = object : PhoneActions by QuietActions {
        override fun confirm() {
            calls += "confirm"
        }
    }

    @Test
    fun settingsHidesCodesMatchUntilACodeIsOnScreen() {
        val model = PhoneModel()
        model.macSaved = true
        compose.setContent { SettingsPage(model, recorder()) }
        compose.onNodeWithTag("scan-settings").performScrollTo().assertIsDisplayed()
        assertEquals("no code on screen, so no Codes match row", 0, count("confirm-settings"))
    }

    @Test
    fun settingsShowsCodesMatchWhileACodeIsOnScreenAndItConfirms() {
        val model = PhoneModel()
        model.matchShown = true
        compose.setContent { SettingsPage(model, recorder()) }
        compose.onNodeWithTag("confirm-settings").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("confirm"), calls)
    }

    @Test
    fun matchShownFollowsTheCodeAndTheLink() {
        assertTrue(MatchShown.on("123 456", false))
        assertFalse(MatchShown.on("", false))
        assertFalse(MatchShown.on(null, false))
        assertFalse("once linked the code is done", MatchShown.on("123 456", true))
        assertTrue(MatchShown.fromStatus("Match code 123 456. Tap Codes match on the phone and the Mac.", false))
        assertFalse(MatchShown.fromStatus("Reconnecting…", false))
        assertFalse(MatchShown.fromStatus(null, false))
    }

    @Test
    fun silentRetriesShowTheHintOnlyAfterThreeAndAnAnswerClearsIt() {
        val retry = SilentRetry.create()
        retry.ended(true, false, false)
        retry.ended(true, false, false)
        assertFalse(retry.showHint())
        retry.ended(true, false, false)
        assertTrue(retry.showHint())
        assertTrue(SilentRetry.HINT.contains("press Pair new phone on the Mac"))
        retry.ended(true, true, false)
        assertFalse("the Mac answered, so no hint", retry.showHint())
        retry.ended(true, false, false)
        retry.ended(true, false, false)
        retry.ended(true, false, true)
        assertEquals(0, retry.count())
        // Tries that never sent the saved token (no Wi-Fi, pairing by QR) do not count.
        repeat(5) { retry.ended(false, false, false) }
        assertFalse(retry.showHint())
    }
}
