package app.bridgelink.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** Pure rules behind the round B pages. */
class RoundBWordsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val noon = 1_764_849_600_000L // 2025-12-04 12:00 UTC

    @Test
    fun recentItemsMergeHistoryAndMacFilesNewestFirstWithoutDuplicates() {
        val history = listOf(
            HistoryRow(1, "file", "out", "a.pdf", "", "done", 1, 100),
            HistoryRow(2, "file", "in", "b.jpg", "", "done", 1, 300),
        )
        val received = listOf(ReceivedRow(2, "b.jpg", 1, 300), ReceivedRow(3, "c.zip", 1, 200))
        val items = RecentItems.merge(history, received, 5)
        assertEquals(listOf(2L, 3L, 1L), items.map { it.id })
        assertTrue(items.first { it.id == 1L }.sent)
        assertFalse(items.first { it.id == 3L }.sent)
        assertEquals(2, RecentItems.merge(history, received, 2).size)
    }

    @Test
    fun historyGroupsUseTheClock() {
        assertEquals("Last hour", HistoryGroups.label(noon - 10 * 60_000, noon, utc))
        assertEquals("Earlier today", HistoryGroups.label(noon - 3 * 3_600_000, noon, utc))
        assertEquals("Yesterday", HistoryGroups.label(noon - 20 * 3_600_000, noon, utc))
        assertEquals("Older", HistoryGroups.label(noon - 72 * 3_600_000, noon, utc))
        val groups = HistoryGroups.group(listOf(noon - 1, noon - 3 * 3_600_000, noon - 2), { it }, noon, utc)
        assertEquals(listOf("Last hour", "Earlier today"), groups.map { it.first })
        assertEquals(2, groups[0].second.size)
        assertTrue(HistoryGroups.matches("files", "photo"))
        assertTrue(HistoryGroups.matches("notes", "text"))
        assertFalse(HistoryGroups.matches("links", "file"))
    }

    @Test
    fun textsGroupByNumberAndShowOldestFirstInTheThread() {
        val messages = listOf(
            SmsRow("1", "+1 555 1212", "first", true, 10),
            SmsRow("2", "+15551212", "second", false, 30),
            SmsRow("3", "Mom", "hi", true, 20),
        )
        val list = TextsWords.conversations(messages)
        assertEquals(listOf("+15551212", "Mom"), list.map { it.address })
        assertEquals(2, list[0].count)
        assertEquals(listOf("1", "2"), TextsWords.thread(messages, "+15551212").map { it.id })
        assertEquals(1, TextsWords.search(list, "mom").size)
        assertEquals("AS", TextsWords.initials("Ananya Sharma"))
        assertEquals("H", TextsWords.initials("HDFCBK"))
        assertEquals("", TextsWords.initials("+91 98765 43210"))
        assertEquals(TextsWords.colorIndex("+1 555 1212", 7), TextsWords.colorIndex("+15551212", 7))
    }

    @Test
    fun textsClockReadsLikeAPhone() {
        assertEquals("11:30", TextsWords.clock(noon - 30 * 60_000, noon, utc))
        assertEquals("Yesterday", TextsWords.clock(noon - 24 * 3_600_000, noon, utc))
        assertEquals("Mon", TextsWords.clock(noon - 3 * 24 * 3_600_000, noon, utc))
        assertEquals("20 Nov", TextsWords.clock(noon - 14 * 24 * 3_600_000, noon, utc))
        assertEquals("", TextsWords.clock(0, noon, utc))
        assertEquals("Today", ThreadWords.day(noon - 60_000, noon, utc))
        assertEquals("11:59", ThreadWords.time(noon - 60_000, utc))
    }

    @Test
    fun filesFilterByChipAndName() {
        val items = listOf(
            ActivityItem(1, "file", true, "report.pdf", 10, 3, "done"),
            ActivityItem(2, "file", false, "beach.jpg", 10, 2, "done"),
            ActivityItem(3, "text", true, "a note", 4, 1, "done"),
        )
        assertEquals(listOf(1L, 2L), FilesWords.filter(items, "all", "").map { it.id })
        assertEquals(listOf(2L), FilesWords.filter(items, "received", "").map { it.id })
        assertEquals(listOf(1L), FilesWords.filter(items, "sent", "").map { it.id })
        assertEquals(listOf(2L), FilesWords.filter(items, "photos", "").map { it.id })
        assertEquals(listOf(1L), FilesWords.filter(items, "all", "REP").map { it.id })
        assertEquals("10 B · sent", FilesWords.line(items[0].copy(at = 0), noon, utc))
    }

    @Test
    fun bannersMirrorAndRemoteWords() {
        assertEquals("Connected to Studio", BannerWords.more(true, "PAIRED", "", "Studio"))
        assertEquals("Not connected", BannerWords.more(false, "IDLE", "Not connected", "Studio"))
        assertEquals("Connecting to your Mac…", BannerWords.more(false, "CONNECTING", "", ""))
        assertEquals("", BannerWords.battery(true, "—"))
        assertEquals("", BannerWords.battery(false, "80%"))
        assertEquals("80%", BannerWords.battery(true, "80%"))
        assertEquals(listOf("720p", "24 fps", "2.5 Mb/s"), MirrorWords.stats("medium").map { it.first })
        assertEquals(listOf("1080p", "30 fps", "6 Mb/s"), MirrorWords.stats("high").map { it.first })
        assertTrue(MirrorWords.sharing("Sharing the screen with the Mac."))
        assertFalse(MirrorWords.sharing("Screen sharing is off."))
        assertEquals(8, MirrorWords.zoom("12"))
        assertEquals(1, MirrorWords.zoom("x"))
        assertTrue(RemoteWords.macLines(false, false, false).isEmpty())
        assertTrue(RemoteWords.macLines(true, true, true).isEmpty())
        assertEquals(1, RemoteWords.macLines(true, false, true).size)
        assertEquals("Sunny - Ada", RemoteWords.title("Playing Sunny - Ada"))
        assertEquals("Off · turn on", FolderWords.state(false, false))
    }

    @Test
    fun morePagesAreTheOnesBehindTheBackArrow() {
        val under = Page.entries.filter { it.underMore() }
        assertEquals(listOf(Page.Files, Page.History, Page.Remote, Page.Mirror, Page.Settings), under)
        assertFalse(Page.More.showsLinkLine())
        assertFalse(Page.Settings.showsLinkLine())
        assertTrue(Page.Send.showsLinkLine())
        assertEquals("Alerts", Page.Notifications.header())
        assertEquals("Texts", Page.Messages.header())
    }
}
