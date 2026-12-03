package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BridgePartsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingReservesTheLabelSpace() {
        compose.setContent {
            MaterialTheme {
                Column {
                    BigButton("Save", tag = "rest", onClick = {})
                    BigButton("Save", tag = "busy", onClick = {}, loading = true)
                }
            }
        }
        val rest = compose.onNodeWithTag("rest").fetchSemanticsNode().size.height
        val busy = compose.onNodeWithTag("busy").fetchSemanticsNode().size.height
        assertEquals(rest, busy)
    }

    @Test
    fun disabledButtonDoesNotClick() {
        var taps = 0
        compose.setContent {
            MaterialTheme {
                BigButton("Save", tag = "off", onClick = { taps += 1 }, enabled = false)
            }
        }
        compose.onNodeWithTag("off").assertIsNotEnabled()
        assertEquals(0, taps)
    }
}
