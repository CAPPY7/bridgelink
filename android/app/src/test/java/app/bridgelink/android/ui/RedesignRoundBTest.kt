package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/** 1.3 redesign, round B: every remaining phone page. Real composables, and every button checked against the real action. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RedesignRoundBTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    /** Records every PhoneActions call as "name" or "name(args)". [also] can mimic the real side effect. */
    private fun recorder(also: (String, Array<out Any?>) -> Unit = { _, _ -> }): PhoneActions =
        Proxy.newProxyInstance(PhoneActions::class.java.classLoader, arrayOf(PhoneActions::class.java)) { self, method, args ->
            when (method.name) {
                "equals" -> self === args?.get(0)
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "recorder"
                else -> {
                    val list = args ?: emptyArray()
                    calls += if (list.isEmpty()) method.name else method.name + list.joinToString(",", "(", ")")
                    also(method.name, list)
                    null
                }
            }
        } as PhoneActions

    private fun count(text: String): Int = compose.onAllNodes(hasText(text, substring = false)).fetchSemanticsNodes().size

    private fun headings(text: String): Int =
        compose.onAllNodes(hasText(text, substring = false) and isHeading()).fetchSemanticsNodes().size

    @Test
    fun moreRowsOpenTheRightPagesAndBackReturnsToMore() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, recorder()) }
        compose.onNodeWithTag("nav-more").performClick()
        compose.waitForIdle()
        assertEquals(Page.More, model.page)
        val rows = listOf("more-remote" to Page.Remote, "more-mirror" to Page.Mirror, "more-history" to Page.History, "more-settings" to Page.Settings)
        for ((tag, page) in rows) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(page, model.page)
            compose.onNodeWithTag("nav-more").assertIsDisplayed()
            compose.onNodeWithTag("top-back").performClick()
            compose.waitForIdle()
            assertEquals(Page.More, model.page)
        }
        assertTrue("History refreshes when opened from More", calls.contains("searchHistory"))
    }

    @Test
    fun everyPageTitleIsShownOnceAsTheTopBarHeading() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, recorder()) }
        for (page in Page.entries.filter { it != Page.Home }) {
            compose.runOnIdle { model.page = page }
            compose.waitForIdle()
            assertEquals("$page heading", 1, headings(page.header()))
            val notNav = androidx.compose.ui.test.SemanticsMatcher("outside the nav bar") {
                !it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { "" }.startsWith("nav-")
            }
            assertEquals("$page title shown once", 1, compose.onAllNodes(hasText(page.header(), substring = false) and notNav).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun pageBodiesNeverRepeatTheirTitle() {
        val bodies: List<Pair<String, @androidx.compose.runtime.Composable (PhoneModel) -> Unit>> = listOf(
            "Alerts" to { m -> NotificationsPage(m, recorder()) },
            "Texts" to { m -> MessagesPage(m, recorder()) },
            "Files" to { m -> FilesPage(m, recorder()) },
            "More" to { m -> MorePage(m, recorder()) },
            "Remote" to { m -> RemotePage(m, recorder()) },
            "Mirror" to { m -> MirrorPage(m, recorder()) },
            "History" to { m -> HistoryPage(m, recorder()) },
            "Settings" to { m -> SettingsPage(m, recorder()) },
        )
        val index = androidx.compose.runtime.mutableIntStateOf(0)
        val model = PhoneModel()
        compose.setContent { bodies[index.intValue].second(model) }
        for (i in bodies.indices) {
            compose.runOnIdle { index.intValue = i }
            compose.waitForIdle()
            assertEquals("${bodies[i].first} body repeats its title", 0, count(bodies[i].first))
        }
    }

    @Test
    fun settingsSwitchesCallTheRealTogglesAndShowTheModel() {
        val model = PhoneModel()
        model.callsOn = true
        compose.setContent { SettingsPage(model, recorder()) }
        val switches = listOf(
            "calls-toggle" to "toggleCalls",
            "photos-toggle" to "togglePhotos",
            "mirror-flag" to "toggleScreenShare",
            "camera-flag" to "toggleCameraAsk",
            "control-flag" to "togglePhoneControl",
            "lock-toggle" to "toggleLock",
        )
        compose.onNodeWithTag("calls-toggle").performScrollTo().assertIsOn()
        compose.onNodeWithTag("photos-toggle").performScrollTo().assertIsOff()
        for ((tag, action) in switches) {
            calls.clear()
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(tag, listOf(action), calls)
            calls.clear()
            compose.onNodeWithTag("$tag-row").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals("$tag row", listOf(action), calls)
        }
    }

    @Test
    fun settingsRowsCallTheirActions() {
        val model = PhoneModel()
        // Switch and Forget show only with a saved, paired Mac (1.3.4). SecurityRoundTest checks they hide otherwise.
        model.macName = "Studio"
        model.macSaved = true
        // Codes match shows only while a match code is on screen (1.3.4). LowRoundTest checks it hides otherwise.
        model.matchShown = true
        compose.setContent { SettingsPage(model, recorder()) }
        val rows = listOf(
            "battery" to "batterySettings", "find-mac" to "findMac", "scan-settings" to "scan", "confirm-settings" to "confirm",
            "use-saved-mac" to "useSavedMac", "forget" to "forget", "clip-sync" to "toggleClipboard", "links-always" to "toggleLinks",
            "dnd" to "dndAccess", "stop-ring" to "stopRing", "at-desk" to "toggleDesk", "lock-save" to "saveLock",
            "diagnostics" to "diagnostics", "show-setup" to "showSetup", "reset-app" to "resetApp",
        )
        for ((tag, action) in rows) {
            calls.clear()
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(tag, listOf(action), calls)
        }
        compose.onNodeWithTag("link-settings").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("pair-by-hand").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("host").performScrollTo().performTextInput("192.168.1.9")
        calls.clear()
        compose.onNodeWithTag("connect").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("192.168.1.9", model.host)
        assertEquals(listOf("connect"), calls)
    }

    @Test
    fun textsThreadSendCallsTheRealSendWithTheThreadNumber() {
        val model = PhoneModel()
        model.smsOn = true
        model.messages = listOf(
            SmsRow("1", "+15551212", "On my way", true, 1_000),
            SmsRow("2", "+15551212", "See you", false, 2_000),
            SmsRow("3", "+15550000", "Code 1234", true, 500),
        )
        compose.setContent { MessagesPage(model, recorder { name, _ -> if (name == "sendSms") model.smsBody = "" }) }
        compose.onNodeWithTag("conv-+15551212").performClick()
        compose.waitForIdle()
        assertEquals("+15551212", model.smsThread)
        compose.onNodeWithTag("bubble-1").assertIsDisplayed()
        compose.onNodeWithTag("bubble-2").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasTestTag("bubble-3")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("sms-body").performTextInput("Thanks")
        compose.onNodeWithTag("sms-send").performClick()
        compose.waitForIdle()
        assertEquals(listOf("sendSms"), calls)
        assertEquals("+15551212", model.smsTo)
    }

    @Test
    fun newTextUsesTheToFieldAndOpensTheThreadAfterSending() {
        val model = PhoneModel()
        model.smsTo = "old"
        compose.setContent { MessagesPage(model, recorder { name, _ -> if (name == "sendSms") model.smsBody = "" }) }
        compose.onNodeWithTag("sms-new").performClick()
        compose.waitForIdle()
        assertEquals("", model.smsThread)
        assertEquals("", model.smsTo)
        compose.onNodeWithTag("sms-to").performTextInput("+15559999")
        compose.onNodeWithTag("sms-body").performTextInput("Hello")
        compose.onNodeWithTag("sms-send").performClick()
        compose.waitForIdle()
        assertEquals(listOf("sendSms"), calls)
        assertEquals("+15559999", model.smsThread)
    }

    @Test
    fun textsTopBarRefreshesAndThreadBackReturnsToTheList() {
        val model = PhoneModel()
        model.page = Page.Messages
        model.messages = listOf(SmsRow("1", "Mom", "Dinner at 8?", true, 1_000))
        compose.setContent { BridgeApp(model, recorder()) }
        compose.onNodeWithTag("sms-refresh").performClick()
        compose.waitForIdle()
        assertEquals(listOf("refreshSms"), calls)
        compose.onNodeWithTag("conv-Mom").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("nav-home")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("thread-back").performClick()
        compose.waitForIdle()
        assertNull(model.smsThread)
        compose.onNodeWithTag("nav-home").assertIsDisplayed()
    }

    @Test
    fun textsSearchFiltersConversations() {
        val model = PhoneModel()
        model.messages = listOf(SmsRow("1", "Mom", "Dinner at 8?", true, 2), SmsRow("2", "AIRTEL", "Data pack", true, 1))
        compose.setContent { MessagesPage(model, recorder()) }
        compose.onNodeWithTag("sms-search").performTextInput("dinner")
        compose.waitForIdle()
        compose.onNodeWithTag("conv-Mom").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasTestTag("conv-AIRTEL")).fetchSemanticsNodes().size)
    }

    @Test
    fun historyChipsFilterAndRowActionsCallTheRealActions() {
        val model = PhoneModel()
        val now = System.currentTimeMillis()
        model.history = listOf(
            HistoryRow(1, "file", "in", "a.pdf", "", "done", 10, now - 60_000),
            HistoryRow(2, "link", "out", "https://x.org", "", "done", 0, now - 120_000),
            HistoryRow(3, "text", "out", "note words", "", "done", 4, now - 180_000),
        )
        compose.setContent { HistoryPage(model, recorder()) }
        compose.onNodeWithTag("history-chip-links").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("history-row-1")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("history-row-2").assertIsDisplayed()
        compose.onNodeWithTag("history-chip-all").performClick()
        compose.onNodeWithTag("history-row-1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("history-open-1").performClick()
        compose.onNodeWithTag("history-resend-1").performClick()
        compose.onNodeWithTag("history-delete-1").performClick()
        compose.onNodeWithTag("history-search").performClick()
        compose.waitForIdle()
        assertEquals(listOf("openHistory(1)", "resendHistory(1)", "deleteHistory(1)", "searchHistory"), calls)
    }

    @Test
    fun historyClearIsInTheTopBar() {
        val model = PhoneModel()
        model.page = Page.History
        compose.setContent { BridgeApp(model, recorder()) }
        compose.onNodeWithTag("history-clear").performClick()
        compose.waitForIdle()
        assertEquals(listOf("clearHistory"), calls)
    }

    @org.junit.After
    fun hideSharedFolderAgain() {
        app.bridgelink.android.protocol.SharedFolderGate.ON = false
    }

    @Test
    fun filesListsSentAndReceivedAndButtonsCallTheRealActions() {
        // Shared Folder is hidden for now (round feedback2). This test still checks its buttons.
        app.bridgelink.android.protocol.SharedFolderGate.ON = true
        val model = PhoneModel()
        val now = System.currentTimeMillis()
        model.history = listOf(HistoryRow(5, "file", "out", "sent.pdf", "", "done", 10, now - 60_000))
        model.received = listOf(ReceivedRow(6, "got.jpg", 20, now - 30_000))
        model.transferDetail = "40% · 1.0 MB/s · 2 s left"
        compose.setContent { FilesPage(model, recorder()) }
        compose.onNodeWithTag("file-5").assertExists()
        compose.onNodeWithTag("file-6").assertExists()
        compose.onNodeWithTag("files-chip-sent").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("file-6")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("file-5").performScrollTo().performClick()
        for (tag in listOf("files-cancel", "files-send", "scan-doc", "folder-on", "folder-choose", "folder-pause")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
        }
        compose.waitForIdle()
        assertEquals(listOf("openHistory(5)", "cancelFile", "pickFile", "scanDoc", "syncFolder", "chooseFolder", "pauseFolder"), calls)
    }

    @Test
    fun filesUploadIconIsInTheTopBar() {
        val model = PhoneModel()
        model.page = Page.Files
        compose.setContent { BridgeApp(model, recorder()) }
        compose.onNodeWithTag("files-send-top").performClick()
        compose.waitForIdle()
        assertEquals(listOf("pickFile"), calls)
    }

    @Test
    fun remoteButtonsSendTheRealCommands() {
        val model = PhoneModel()
        compose.setContent { RemotePage(model, recorder()) }
        compose.onNodeWithTag("trackpad-toggle").performClick()
        compose.onNodeWithTag("left-click").performScrollTo().performClick()
        compose.onNodeWithTag("right-click").performScrollTo().performClick()
        compose.onNodeWithTag("media-prev").performScrollTo().performClick()
        compose.onNodeWithTag("media-play").performScrollTo().performClick()
        compose.onNodeWithTag("media-pause").performScrollTo().performClick()
        compose.onNodeWithTag("media-next").performScrollTo().performClick()
        compose.onNodeWithTag("keyboard").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("type-text").performScrollTo().performTextInput("hi")
        compose.onNodeWithTag("type-send").performScrollTo().performClick()
        compose.onNodeWithTag("slides").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("slide-next").performScrollTo().performClick()
        compose.onNodeWithTag("laser-off").performScrollTo().performClick()
        compose.onNodeWithTag("drag-mode").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(
                "media(watch)", "toggleTrackpad", "pointer(tap,0,0,)", "pointer(right,0,0,)",
                "media(previous)", "media(play)", "media(pause)", "media(next)",
                "pointer(key,0,0,hi)", "pointer(slide,0,0,next)", "pointer(laser,0,0,)",
            ),
            calls,
        )
        assertTrue(model.dragMode)
    }

    @Test
    fun mirrorQualityShareAndCameraUseTheModelAndActions() {
        val model = PhoneModel()
        compose.setContent { MirrorPage(model, recorder()) }
        compose.onNodeWithTag("mirror-quality-high").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("high", model.mirrorQuality)
        compose.onNodeWithText("1080p").assertIsDisplayed()
        compose.onNodeWithTag("share-screen").performScrollTo().performClick()
        compose.onNodeWithTag("stop-share").performScrollTo().performClick()
        compose.onNodeWithTag("control-steps").performScrollTo().performClick()
        compose.onNodeWithTag("cam-flash").performScrollTo().performClick()
        compose.onNodeWithTag("cam-facing").performScrollTo().performClick()
        compose.onNodeWithTag("cam-start").performScrollTo().performClick()
        compose.onNodeWithTag("cam-stop").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("shareScreen", "stopShare", "controlSteps", "startCamera", "stopCamera"), calls)
        assertTrue(model.camFlash)
        assertEquals("front", model.camFacing)
    }

    @Test
    fun mirrorHeroFollowsTheRealStatus() {
        val model = PhoneModel()
        model.macName = "Studio"
        compose.setContent { MirrorPage(model, recorder()) }
        compose.onNodeWithText("Share this screen").assertIsDisplayed()
        compose.runOnIdle { model.mirrorStatus = "Sharing the screen with the Mac." }
        compose.onNodeWithText("Sharing now").assertIsDisplayed()
        compose.onNodeWithText("to Studio").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasTestTag("share-screen")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("stop-share").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun alertsButtonsCallTheRealActions() {
        val model = PhoneModel()
        compose.setContent { NotificationsPage(model, recorder()) }
        compose.onNodeWithTag("mirror-page").performClick()
        compose.onNodeWithTag("dnd-alerts").performClick()
        compose.onNodeWithTag("block-app").performScrollTo().performTextInput("com.example")
        compose.onNodeWithTag("block-app-go").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("mirror", "dndAccess", "blockNotify"), calls)
        assertEquals("com.example", model.blockApp)
        compose.onNodeWithText(BannerWords.alerts(false, "")).assertIsDisplayed()
    }

    @Test
    fun alertsShowTheSideloadStepsWhenRestricted() {
        val model = PhoneModel()
        model.restricted = true
        compose.setContent { NotificationsPage(model, recorder()) }
        compose.onNodeWithTag("restricted").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("restrictedHelp"), calls)
        assertEquals(0, compose.onAllNodes(hasTestTag("block-app")).fetchSemanticsNodes().size)
    }

    @Test
    fun moreBannerShowsTheRealLinkAndBattery() {
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Studio"
        model.macBattery = "70%"
        model.version = "1.3.0"
        compose.setContent { MorePage(model, recorder()) }
        compose.onNodeWithText("Connected to Studio").assertIsDisplayed()
        compose.onNodeWithText("70%").assertIsDisplayed()
        compose.onNodeWithText("BridgeLink 1.3.0 · Encrypted link").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeRecentActivityShowsLatestSentAndReceivedRows() {
        val model = PhoneModel()
        val now = System.currentTimeMillis()
        model.history = listOf(
            HistoryRow(11, "file", "out", "sent-report.pdf", "", "done", 2048, now - 60_000),
            HistoryRow(12, "file", "in", "from-mac.jpg", "", "done", 4096, now - 120_000),
            HistoryRow(13, "text", "out", "call me back", "", "done", 12, now - 180_000),
        )
        compose.setContent { HomePage(model, recorder()) }
        compose.onNodeWithTag("open-11").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("open-12").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("open-13").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(calls.contains("openHistory(13)"))
        assertEquals("A note has no share button", 0, compose.onAllNodes(hasTestTag("share-13")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("share-11").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun messagesListScrollsToTextsSettings() {
        val model = PhoneModel()
        model.messages = (1..20).map { SmsRow("$it", "+1555000$it", "m$it", true, it.toLong()) }
        compose.setContent { MessagesPage(model, recorder()) }
        compose.onNodeWithTag("texts-list").performScrollToNode(hasTestTag("sms-steps"))
        compose.onNodeWithTag("sms-steps").performClick()
        compose.onNodeWithTag("sms-on").performClick()
        compose.waitForIdle()
        assertEquals(listOf("smsSteps", "enableSms"), calls)
    }
}
