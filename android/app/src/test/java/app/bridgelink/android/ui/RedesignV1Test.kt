package app.bridgelink.android.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.bridgelink.android.AppBlockStore
import app.bridgelink.android.NotifyBlockList
import app.bridgelink.android.Prefs
import app.bridgelink.android.protocol.StageRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Proves the calm native UI redesign and Must-Do fixes on Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RedesignV1Test {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun bottomBarHasFiveTabsAndFilesOpensFromMore() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        compose.onNodeWithTag("nav-home").assertIsDisplayed()
        compose.onNodeWithTag("nav-send").assertIsDisplayed()
        compose.onNodeWithTag("nav-notifications").assertIsDisplayed()
        compose.onNodeWithTag("nav-messages").assertIsDisplayed()
        compose.onNodeWithTag("nav-more").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasTestTag("nav-files")).fetchSemanticsNodes().size)

        compose.onNodeWithTag("nav-more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("more-files").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Page.Files, model.page)
    }

    @Test
    fun sendPageHidesInProgressCardWhenIdleAndShowsWhenActive() {
        val model = PhoneModel()
        compose.setContent { SendPage(model, QuietActions) }
        assertEquals(0, compose.onAllNodes(hasTestTag("send-progress")).fetchSemanticsNodes().size)

        model.transferTitle = "Sending report.pdf to the Mac"
        model.transferDetail = "42% · 2.1 MB/s · 4 s left"
        compose.waitForIdle()
        compose.onNodeWithTag("send-progress").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("42%").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsHasNoDuplicateDndOrRecentSection() {
        val model = PhoneModel()
        model.lines = listOf("Old status line")
        compose.setContent { SettingsPage(model, QuietActions) }
        assertEquals(0, compose.onAllNodes(hasTestTag("dnd")).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodes(hasTestTag("recent-activity")).fetchSemanticsNodes().size)
    }

    @Test
    fun alertsChecklistFiltersAndPersistsNotifyOffCompatibly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Prefs.open(context).edit().putString("notifyOff", "com.existing.muted").commit()
        val model = PhoneModel()
        model.installedApps = listOf(
            AppChoice("WhatsApp", "com.whatsapp"),
            AppChoice("Calendar", "com.calendar"),
            AppChoice("Mail", "com.mail"),
            AppChoice("Maps", "com.maps"),
            AppChoice("Photos", "com.photos"),
            AppChoice("Notes", "com.notes"),
        )
        model.blockedApps = NotifyBlockList.parse(Prefs.open(context).getString("notifyOff", ""))
        val actions = object : PhoneActions by QuietActions {
            override fun toggleBlockedApp(pkg: String) = AppBlockStore.toggle(context, model, pkg)
        }
        compose.setContent { NotificationsPage(model, actions) }
        compose.onNodeWithTag("block-app-search").performScrollTo().performTextInput("Whats")
        compose.waitForIdle()
        compose.onNodeWithTag("app-toggle-com.whatsapp").performScrollTo().performClick()
        compose.waitForIdle()

        val saved = Prefs.open(context).getString("notifyOff", "") ?: ""
        assertTrue(StageRules.appBlocked(saved, "com.whatsapp"))
        assertTrue(StageRules.appBlocked(saved, "com.existing.muted"))
        assertFalse(StageRules.appBlocked(saved, "com.calendar"))

        // Toggling again unblocks WhatsApp while keeping existing muted package intact.
        compose.onNodeWithTag("app-toggle-com.whatsapp").performScrollTo().performClick()
        compose.waitForIdle()
        val after = Prefs.open(context).getString("notifyOff", "") ?: ""
        assertFalse(StageRules.appBlocked(after, "com.whatsapp"))
        assertTrue(StageRules.appBlocked(after, "com.existing.muted"))
    }

    @Test
    fun alertsShowsWarmPlainEnglishEmptyState() {
        val model = PhoneModel()
        compose.setContent { NotificationsPage(model, QuietActions) }
        compose.onNodeWithText("Notifications go straight to your Mac").performScrollTo().assertIsDisplayed()
    }
}
