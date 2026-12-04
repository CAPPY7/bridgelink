package app.bridgelink.android.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.size
import com.github.takahirom.roborazzi.uiMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Round B redesign shots at 2x, one per approved phone mockup, filled with sample data the
 * real model can hold. The mockup compare images are built from these files.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "xhdpi")
class RoundBShotTest {
    private val now = System.currentTimeMillis()
    private val min = 60_000L

    private fun linked(page: Page): PhoneModel {
        val model = PhoneModel()
        model.setupDone = true
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Kazuto's MacBook Air"
        model.status = "Paired with Kazuto's MacBook Air"
        model.macBattery = "86%"
        model.version = "1.2.3 (28)"
        model.page = page
        return model
    }

    private fun history() = listOf(
        HistoryRow(1, "file", "in", "Contract_draft.pdf", "", "done", 1_200_000, now - 2 * min),
        HistoryRow(2, "text", "out", "Hearing notes for Monday", "", "done", 24, now - 25 * min),
        HistoryRow(3, "file", "out", "Invoice_Nov_2026.pdf", "", "done", 384_000, now - 40 * min),
        HistoryRow(4, "file", "in", "Office_lobby.jpg", "", "done", 3_400_000, now - 3 * 60 * min),
        HistoryRow(5, "file", "out", "Hearing_audio.m4a", "", "done", 8_100_000, now - 4 * 60 * min),
        HistoryRow(6, "link", "out", "ecourts.gov.in/case-status", "", "done", 0, now - 5 * 60 * min),
    )

    private fun texts() = listOf(
        SmsRow("1", "+91 98765 43210", "Hi Kazuto, did you review the Contract_draft.pdf?", true, now - 6 * min),
        SmsRow("2", "+91 98765 43210", "Yes. Two small edits in clause 7. Sending it now.", false, now - 4 * min),
        SmsRow("3", "+91 98765 43210", "Perfect. Can you send the signed copy by 5?", true, now - 2 * min),
        SmsRow("4", "+91 98765 43210", "Sure, I'll send the signed copy by 5.", false, now - 1 * min),
        SmsRow("5", "+91 91234 56780", "Court at 10:30. Bring the originals.", true, now - 30 * min),
        SmsRow("6", "HDFCBK", "A/c XX4821 debited Rs 2,400.00 at Sharma Stores.", true, now - 90 * min),
        SmsRow("7", "Mom", "Dinner at 8? Don't be late today.", true, now - 26 * 60 * min),
        SmsRow("8", "AIRTEL", "Your 2 GB/day data pack renews tomorrow.", true, now - 4 * 24 * 60 * min),
    )

    @Test
    fun roundBPages() {
        shot("alerts", false) { BridgeApp(linked(Page.Notifications), QuietActions) }
        shot("texts", false) {
            val m = linked(Page.Messages); m.smsOn = true; m.messages = texts()
            BridgeApp(m, QuietActions)
        }
        shot("texts-thread", false) {
            val m = linked(Page.Messages); m.smsOn = true; m.messages = texts(); m.smsThread = "+91 98765 43210"
            BridgeApp(m, QuietActions)
        }
        shot("files", false) {
            val m = linked(Page.Files); m.history = history(); m.folderOn = true
            BridgeApp(m, QuietActions)
        }
        shot("more", false) { BridgeApp(linked(Page.More), QuietActions) }
        shot("remote", false) {
            val m = linked(Page.Remote); m.trackpadOn = true; m.macAllows = true; m.macAccess = true
            m.nowPlaying = "Playing Sunny - Ada"; m.volume = "40"
            BridgeApp(m, QuietActions)
        }
        shot("mirror", false) {
            val m = linked(Page.Mirror); m.mirrorStatus = "Sharing the screen with the Mac."
            BridgeApp(m, QuietActions)
        }
        shot("history", false) {
            val m = linked(Page.History); m.history = history()
            BridgeApp(m, QuietActions)
        }
        shot("settings", false) {
            val m = linked(Page.Settings); m.callsOn = true; m.photosOn = true
            BridgeApp(m, QuietActions)
        }
        shot("settings-dark", true) {
            val m = linked(Page.Settings); m.callsOn = true; m.photosOn = true
            BridgeApp(m, QuietActions)
        }
        shot("texts-dark", true) {
            val m = linked(Page.Messages); m.smsOn = true; m.messages = texts()
            BridgeApp(m, QuietActions)
        }
        shot("more-disconnected", false) {
            val m = PhoneModel(); m.setupDone = true; m.page = Page.More
            BridgeApp(m, QuietActions)
        }
        shot("home-recent", false) {
            val m = linked(Page.Home); m.history = history()
            BridgeApp(m, QuietActions)
        }
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        val file = File("build/outputs/roborazzi/roundB-$name.png")
        file.parentFile?.mkdirs()
        captureRoboImage(
            file = file,
            roborazziComposeOptions = RoborazziComposeOptions {
                size(widthDp = 360, heightDp = 768)
                uiMode(if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            },
            content = content,
        )
        check(file.isFile && file.length() > 800) { "$name was not recorded" }
        val bitmap = android.graphics.BitmapFactory.decodeFile(file.path)
        check(bitmap != null && bitmap.width >= 700) { "$name is not 2x (${bitmap?.width})" }
    }
}
