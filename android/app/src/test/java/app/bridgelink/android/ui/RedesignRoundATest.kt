package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.3 redesign, round A: Home hero, quick actions, Send page, shell. Real composables, real wiring. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RedesignRoundATest {
    @get:Rule
    val compose = createComposeRule()

    private fun count(text: String): Int =
        compose.onAllNodes(hasText(text, substring = false)).fetchSemanticsNodes().size

    @Test
    fun notConnectedHomeSaysItOnceAndScanCallsScan() {
        val model = PhoneModel()
        var scans = 0
        val actions = object : PhoneActions by QuietActions {
            override fun scan() {
                scans += 1
            }
        }
        compose.setContent { BridgeApp(model, actions) }
        assertEquals(1, count("Not connected"))
        compose.onNodeWithTag("home-status").assertTextEquals("Not connected")
        compose.onNodeWithTag("home-detail").assertTextEquals(StatusText.NOT_CONNECTED_HINT)
        compose.onNodeWithText("Scan the Mac QR").assertIsDisplayed()
        compose.onNodeWithTag("scan").performClick()
        compose.waitForIdle()
        assertEquals(1, scans)
        assertEquals(0, count("Send to Mac"))
        compose.onNodeWithTag("how-to-connect").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun connectedHomeHasOneStatusWordAndSendToMacOpensSend() {
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Studio"
        model.status = "Not connected"
        compose.setContent { BridgeApp(model, QuietActions) }
        assertEquals(1, count("Connected"))
        assertEquals(0, count("Not connected"))
        assertEquals(0, count("Scan the Mac QR"))
        compose.onNodeWithTag("hero-send").performClick()
        compose.waitForIdle()
        assertEquals(Page.Send, model.page)
        compose.onNodeWithText("Send to Mac").assertIsDisplayed()
    }

    @Test
    fun quickActionsCallTheRealActions() {
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        val calls = mutableListOf<String>()
        val actions = object : PhoneActions by QuietActions {
            override fun pickFile() {
                calls += "file"
            }
            override fun sendClipboard() {
                calls += "clip"
            }
            override fun ringMac() {
                calls += "ring"
            }
        }
        compose.setContent { HomePage(model, actions) }
        compose.onNodeWithTag("quick-file").performScrollTo().performClick()
        compose.onNodeWithTag("quick-clipboard").performScrollTo().performClick()
        compose.onNodeWithTag("find-sound").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("file", "clip", "ring"), calls)
        compose.onNodeWithTag("go-send").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Page.Send, model.page)
    }

    @Test
    fun seeAllOpensHistoryForFilesAndShareSharesTheRow() {
        val model = PhoneModel()
        model.received = listOf(ReceivedRow(3, "Contract_draft.pdf", 1_200_000, System.currentTimeMillis()))
        val calls = mutableListOf<String>()
        val actions = object : PhoneActions by QuietActions {
            override fun searchHistory() {
                calls += "search"
            }
            override fun shareHistory(id: Long) {
                calls += "share:$id"
            }
        }
        compose.setContent { HomePage(model, actions) }
        compose.onNodeWithTag("share-3").performScrollTo().performClick()
        compose.onNodeWithTag("show-received").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("share:3", "search"), calls)
        assertEquals(Page.History, model.page)
        assertEquals("file", model.historyQuery)
    }

    @Test
    fun heroWordsFollowTheModel() {
        val model = PhoneModel()
        var face = HeroWords.face(model)
        assertFalse(face.on)
        assertEquals("Not connected", face.word)
        assertEquals("This phone", face.phoneLabel)
        assertEquals("Not paired yet", face.macLine)
        model.phoneName = "OnePlus 9"
        model.phoneBattery = "86%"
        model.macName = "MacBook Air"
        model.macBattery = "70%"
        model.linked = true
        face = HeroWords.face(model)
        assertTrue(face.on)
        assertEquals("Connected", face.word)
        assertEquals("OnePlus 9", face.phoneLabel)
        assertEquals("This phone · 86%", face.phoneLine)
        assertEquals("MacBook Air", face.macLabel)
        assertEquals("Battery 70%", face.macLine)
        model.linked = false
        model.linkPhase = "CONNECTING"
        assertEquals("Reconnecting…", HeroWords.face(model).word)
        assertEquals("Saved Mac", HeroWords.face(model).macLine)
    }

    @Test
    fun sendPageWiresNoteFileAndCancel() {
        val model = PhoneModel()
        model.transferDetail = "68% · 1.2 MB/s · 3 s left"
        val calls = mutableListOf<String>()
        val actions = object : PhoneActions by QuietActions {
            override fun sendNote() {
                calls += "note"
            }
            override fun pickFile() {
                calls += "file"
            }
            override fun cancelFile() {
                calls += "cancel"
            }
            override fun sendClipboard() {
                calls += "clip"
            }
        }
        compose.setContent { SendPage(model, actions) }
        compose.onNodeWithTag("send-file").performScrollTo().performClick()
        compose.onNodeWithTag("send").performScrollTo().performClick()
        compose.onNodeWithTag("cancel-file").performScrollTo().performClick()
        compose.onNodeWithTag("clipboard").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("file", "note", "cancel", "clip"), calls)
        compose.onNodeWithText("68%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("send-wait").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun reconnectingIsSaidOnce() {
        val model = PhoneModel()
        model.linkPhase = "CONNECTING"
        model.status = "Reconnecting…"
        compose.setContent { HomePage(model, QuietActions) }
        assertEquals(1, count("Reconnecting…"))
        compose.onNodeWithTag("home-detail").assertTextEquals("Looking for the Mac on this Wi-Fi…")
    }

    @Test
    fun sendWordsReadThePercent() {
        assertEquals(68, SendWords.percent("68% · 1.2 MB/s · 3 s left"))
        assertEquals(0, SendWords.percent("0% · 0 B/s"))
        assertNull(SendWords.percent(""))
        assertNull(SendWords.percent("Sending notes.pdf"))
        assertNull(SendWords.percent("140% · bad"))
    }

    @Test
    fun fileKindsPickTheBadge() {
        assertEquals(FileKind.PDF, FileKinds.of("Contract_draft.PDF"))
        assertEquals(FileKind.PHOTO, FileKinds.of("Office_lobby.jpg"))
        assertEquals(FileKind.AUDIO, FileKinds.of("memo.m4a"))
        assertEquals(FileKind.VIDEO, FileKinds.of("clip.mov"))
        assertEquals(FileKind.ARCHIVE, FileKinds.of("folder.zip"))
        assertEquals(FileKind.DOC, FileKinds.of("notes.txt"))
        assertEquals(FileKind.OTHER, FileKinds.of("README"))
    }

    @Test
    fun topBarShowsBrandOnHomeAndTitleWithLinkElsewhere() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        compose.onNodeWithText("BridgeLink").assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("link-state")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("nav-send").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Send to Mac").assertIsDisplayed()
        compose.onNodeWithTag("link-state").assertIsDisplayed()
        compose.onNodeWithText("Disconnected").assertIsDisplayed()
    }

    @Test
    fun paletteTextPairsPassContrast() {
        val pairs = listOf(
            "12202A" to "E8F0F0", "5A6C75" to "E8F0F0", "5A6C75" to "FFFFFF", "FFFFFF" to "0C6B67",
            "0C6B67" to "E8F0F0", "177A50" to "FFFFFF", "E8EEF1" to "0B1216", "8C9BA3" to "0B1216",
            "8C9BA3" to "171F25", "062321" to "3ECFC4", "3ECFC4" to "171F25", "FFFFFF" to "1B4060",
            "8A5A10" to "F8EEDB", "8A3D4A" to "F6E6EA", "1C3F62" to "E6EEF4",
        )
        for ((fg, bg) in pairs) {
            val ratio = Contrast.ratio(fg, bg)
            assertTrue("$fg on $bg is $ratio", ratio >= 4.5)
        }
    }
}
