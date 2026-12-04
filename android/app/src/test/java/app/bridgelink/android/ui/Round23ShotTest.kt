package app.bridgelink.android.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.fontScale
import com.github.takahirom.roborazzi.size
import com.github.takahirom.roborazzi.uiMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Reference PNGs are recorded by CI. A missing or non-PNG file fails the test. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class Round23ShotTest {
    @Test
    fun everyPageLightDarkWideAndLargeType() {
        for (page in Page.entries) {
            val name = page.name.lowercase()
            shot("$name-light", dark = false, font = 1f, width = 360, height = 800) {
                val model = PhoneModel()
                model.setupDone = true
                model.page = page
                BridgeApp(model, QuietActions)
            }
            shot("$name-dark", dark = true, font = 1f, width = 360, height = 800) {
                val model = PhoneModel()
                model.setupDone = true
                model.page = page
                BridgeApp(model, QuietActions)
            }
            shot("$name-font13", dark = false, font = 1.3f, width = 360, height = 900) {
                val model = PhoneModel()
                model.setupDone = true
                model.page = page
                BridgeApp(model, QuietActions)
            }
        }
        shot("home-wide", dark = false, font = 1f, width = 840, height = 900) {
            val model = PhoneModel()
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
        shot("messages-empty", dark = false, font = 1f, width = 360, height = 800) {
            MessagesPage(PhoneModel(), QuietActions)
        }
        shot("messages-loading", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.loading = "messages"
            MessagesPage(model, QuietActions)
        }
        shot("messages-error", dark = true, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.failed = "messages"
            MessagesPage(model, QuietActions)
        }
        shot("history-empty", dark = false, font = 1f, width = 360, height = 800) {
            HistoryPage(PhoneModel(), QuietActions)
        }
        shot("history-error", dark = true, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.failed = "history"
            HistoryPage(model, QuietActions)
        }
        shot("received-loading", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.loading = "received"
            HomePage(model, QuietActions)
        }
        shot("file-long", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.history = listOf(
                HistoryRow(3, "file", "out", "quarterly-report-final-version.pdf", "", "sending", 5_000_000, 1),
                HistoryRow(4, "file", "in", "done.pdf", "", "done", 2048, 2),
                HistoryRow(5, "file", "in", "missed.pdf", "", "failed", 100, 3),
            )
            HistoryPage(model, QuietActions)
        }
        shot("link-connected", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.linked = true
            model.linkPhase = "PAIRED"
            model.macName = "Studio"
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
        // 1.3 redesign, round A: the connected hero in dark, and Send while a file is going.
        shot("link-connected-dark", dark = true, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.linked = true
            model.linkPhase = "PAIRED"
            model.macName = "MacBook Air"
            model.phoneName = "OnePlus 9"
            model.phoneBattery = "86%"
            model.macBattery = "70%"
            model.received = listOf(
                ReceivedRow(1, "Contract_draft.pdf", 1_200_000, System.currentTimeMillis() - 120_000),
                ReceivedRow(2, "Office_lobby.jpg", 840_000, System.currentTimeMillis() - 86_400_000),
            )
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
        shot("send-sending", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.linked = true
            model.linkPhase = "PAIRED"
            model.macName = "MacBook Air"
            model.status = "Paired with MacBook Air"
            model.transferDetail = "68% · 1.2 MB/s · 1 s left"
            model.setupDone = true
            model.page = Page.Send
            BridgeApp(model, QuietActions)
        }
        shot("link-connecting", dark = false, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.linkPhase = "CONNECTING"
            model.status = "Reconnecting…"
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
        shot("link-disconnected", dark = true, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.status = "Not connected"
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
        shot("link-failed", dark = true, font = 1f, width = 360, height = 800) {
            val model = PhoneModel()
            model.linkPhase = "FATAL"
            model.status = "Could not reach the Mac"
            model.setupDone = true
            BridgeApp(model, QuietActions)
        }
    }

    private fun shot(
        name: String,
        dark: Boolean,
        font: Float,
        width: Int,
        height: Int,
        content: @Composable () -> Unit,
    ) {
        val file = File("build/outputs/roborazzi/$name.png")
        file.parentFile?.mkdirs()
        captureRoboImage(
            file = file,
            roborazziComposeOptions = RoborazziComposeOptions {
                size(widthDp = width, heightDp = height)
                fontScale(font)
                uiMode(if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            },
            content = content,
        )
        check(file.isFile && file.length() > 800) { "$name was not recorded (${if (file.isFile) file.length() else 0})" }
        val head = file.inputStream().use { it.readNBytes(8) }
        check(head.size == 8 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte()) { "$name is not a png" }
        val bitmap = android.graphics.BitmapFactory.decodeFile(file.path)
        check(bitmap != null && bitmap.width > 40 && bitmap.height > 40) { "$name did not decode" }
        val colors = HashSet<Int>()
        var y = 0
        while (y < bitmap.height && colors.size < 12) {
            var x = 0
            while (x < bitmap.width && colors.size < 12) {
                colors.add(bitmap.getPixel(x, y))
                x += 24
            }
            y += 24
        }
        check(colors.size > 4) { "$name looks blank (${colors.size} colours)" }
    }
}
