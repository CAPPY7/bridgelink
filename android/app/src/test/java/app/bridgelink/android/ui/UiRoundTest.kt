package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.bridgelink.android.protocol.LinkFailure
import app.bridgelink.android.protocol.PairState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.3.4 UI round on the phone: no buttons that cannot work, no stale Mac name, words that match pairing mode. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UiRoundTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun count(tag: String): Int =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size

    private fun recorder(): PhoneActions = object : PhoneActions by QuietActions {
        override fun forget() {
            calls += "forget"
        }

        override fun useSavedMac() {
            calls += "useSavedMac"
        }
    }

    @Test
    fun settingsHidesForgetAndSwitchWhenNoMacIsPaired() {
        val model = PhoneModel()
        compose.setContent { SettingsPage(model, recorder()) }
        compose.onNodeWithTag("scan-settings").performScrollTo().assertIsDisplayed()
        assertEquals("nothing to forget", 0, count("forget"))
        assertEquals("no saved Mac to switch to", 0, count("use-saved-mac"))
    }

    @Test
    fun settingsShowsForgetForAPairedMacAndItCallsTheRealAction() {
        val model = PhoneModel()
        model.macName = "Studio"
        model.macSaved = true
        compose.setContent { SettingsPage(model, recorder()) }
        compose.onNodeWithTag("forget").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("forget"), calls)
        model.macSaved = false
        model.macName = ""
        compose.waitForIdle()
        assertEquals("Forget goes away once the Mac is forgotten", 0, count("forget"))
    }

    @Test
    fun homeTellsAPairedPhoneItReconnectsAndANewPhoneToPressPairNewPhone() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        compose.onNodeWithText(HeroWords.PAIR_HINT).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("how-to-connect").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Press Pair new phone on the Mac").performScrollTo().assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasText("Show the QR code on the Mac")).fetchSemanticsNodes().size)
        model.macSaved = true
        model.macName = "Studio"
        compose.waitForIdle()
        compose.onNodeWithText(HeroWords.SAVED_HINT).performScrollTo().assertIsDisplayed()
        assertEquals("a paired phone does not get the pairing steps", 0, count("how-to-connect"))
    }

    @Test
    fun pairWordsMatchPairingMode() {
        assertTrue(HeroWords.PAIR_HINT.contains("Pair new phone"))
        assertTrue(HeroWords.STEPS.any { it.contains("Pair new phone") })
        assertTrue(LinkFailure.message(LinkFailure.Kind.TOKEN_REJECTED).contains("Pair new phone"))
        assertEquals(listOf<String>(), SettingsWords.savedMacRows("", false, false))
        assertEquals(listOf("forget"), SettingsWords.savedMacRows("", true, false))
        assertEquals(listOf("use-saved-mac", "forget"), SettingsWords.savedMacRows("Studio", true, false))
        assertEquals(listOf("forget"), SettingsWords.savedMacRows("", false, true))
    }

    @Test
    fun savedMacNameDropsOnlyWhenTheTokenJustWentAway() {
        assertTrue(PairState.tokenSaved("0123456789abcdef"))
        assertFalse(PairState.tokenSaved("short"))
        assertFalse(PairState.tokenSaved(null))
        assertTrue(PairState.dropName(true, false, false))
        assertFalse("still linked", PairState.dropName(true, false, true))
        assertFalse("never had one", PairState.dropName(false, false, false))
        assertFalse("still saved", PairState.dropName(true, true, false))
    }
}
