package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import app.bridgelink.android.protocol.ActivityTidy;
import app.bridgelink.android.ui.PhoneActions;
import app.bridgelink.android.ui.PhoneModel;

/**
 * Round feedback2, item 2: every important phone button answers with a short pop-up.
 * Each entry presses the real PhoneActions that the screen buttons call, then checks the pop-up changed.
 * Item 3: the phone's Recent lists and History fold progress and repeat rows.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ButtonPopUpWiringTest {
    private interface Press {
        void run(PhoneActions actions);
    }

    private static final class Named {
        final String name;
        final Press press;
        Named(String name, Press press) {
            this.name = name;
            this.press = press;
        }
    }

    private static List<Named> buttons() {
        List<Named> list = new ArrayList<>();
        list.add(new Named("Connect", a -> a.connect()));
        list.add(new Named("Codes match", a -> a.confirm()));
        list.add(new Named("Send note, empty", a -> a.sendNote()));
        list.add(new Named("Open link on Mac, empty", a -> a.sendLink()));
        list.add(new Named("Find my Mac", a -> a.ringMac()));
        list.add(new Named("Stop Mac ringing", a -> a.stopRing()));
        list.add(new Named("Forget this Mac", a -> a.forget()));
        list.add(new Named("Cancel send", a -> a.cancelFile()));
        list.add(new Named("Clipboard sync on or off", a -> a.toggleClipboard()));
        list.add(new Named("Always open links", a -> a.toggleLinks()));
        list.add(new Named("Rename this Mac", a -> a.renameMac()));
        list.add(new Named("Switch to this saved Mac", a -> a.useSavedMac()));
        list.add(new Named("Block this app, empty", a -> a.blockNotify()));
        list.add(new Named("Clipboard history on or off", a -> a.toggleClipHistory()));
        list.add(new Named("Clear clipboard history", a -> a.clearClips()));
        list.add(new Named("I am at my desk", a -> a.toggleDesk()));
        list.add(new Named("Save lock settings", a -> a.saveLock()));
        list.add(new Named("Refresh texts", a -> a.refreshSms()));
        list.add(new Named("Send text, empty", a -> a.sendSms()));
        list.add(new Named("Phone trackpad switch", a -> a.toggleTrackpad()));
        list.add(new Named("Stop sharing", a -> a.stopShare()));
        list.add(new Named("Stop camera", a -> a.stopCamera()));
        list.add(new Named("Phone photos switch", a -> a.togglePhotos()));
        list.add(new Named("Call alerts switch", a -> a.toggleCalls()));
        list.add(new Named("Screen share switch", a -> a.toggleScreenShare()));
        list.add(new Named("Delete history row", a -> a.deleteHistory(1)));
        list.add(new Named("Clear history", a -> a.clearHistory()));
        list.add(new Named("Show setup again", a -> a.showSetup()));
        return list;
    }

    @Test
    public void everyImportantPhoneButtonAnswersWithAPopUp() {
        List<String> silent = new ArrayList<>();
        for (Named button : buttons()) {
            ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create();
            MainActivity activity = controller.get();
            PhoneModel model = activity.getModel();
            int before = model.getToastSeq();
            try {
                button.press.run(activity);
            } catch (RuntimeException error) {
                silent.add(button.name + " (crashed: " + error + ")");
                controller.destroy();
                continue;
            }
            if (model.getToastSeq() == before || model.getToast().trim().isEmpty()) silent.add(button.name);
            controller.destroy();
        }
        assertEquals("these buttons gave no pop-up", new ArrayList<String>(), silent);
        assertTrue(buttons().size() >= 28);
    }

    @Test
    public void recentListsDropProgressAndRepeats() {
        assertTrue(ActivityTidy.isProgress("Sending big.bin — 40%"));
        assertTrue(ActivityTidy.isProgress("Receiving film.mov — 100%"));
        assertFalse(ActivityTidy.isProgress("Sent big.bin"));
        List<String> lines = new ArrayList<>();
        lines.add("Sent b.txt");
        lines.add("Sent b.txt");
        lines.add("Cancelling the file send");
        lines.add("Receiving a.bin — 20%");
        lines.add("Receiving a.bin — 10%");
        lines.add("Paired with the Mac");
        List<String> tidy = ActivityTidy.tidyLines(lines);
        assertEquals(2, tidy.size());
        assertEquals("Sent b.txt", tidy.get(0));
        assertEquals("Paired with the Mac", tidy.get(1));
    }

    @Test
    public void historyRowsDropOldProgressLinesButKeepNotesAndFiles() {
        List<app.bridgelink.android.ui.HistoryRow> rows = new ArrayList<>();
        rows.add(new app.bridgelink.android.ui.HistoryRow(5, "text", "in", "Sending big.bin — 40%", "", "done", 0, 5));
        rows.add(new app.bridgelink.android.ui.HistoryRow(4, "text", "in", "Renamed the phone", "", "done", 0, 4));
        rows.add(new app.bridgelink.android.ui.HistoryRow(3, "text", "in", "Renamed the phone", "", "done", 0, 3));
        rows.add(new app.bridgelink.android.ui.HistoryRow(2, "file", "out", "Receiving notes — 10%", "", "done", 0, 2));
        rows.add(new app.bridgelink.android.ui.HistoryRow(1, "file", "out", "a.pdf", "", "done", 0, 1));
        List<app.bridgelink.android.ui.HistoryRow> tidy = ActivityTidy.tidyRows(rows, r -> r.getKind(), r -> r.getTitle());
        assertEquals(3, tidy.size());
        assertEquals("Renamed the phone", tidy.get(0).getTitle());
        assertEquals("Receiving notes — 10%", tidy.get(1).getTitle());
        assertEquals("a.pdf", tidy.get(2).getTitle());
    }

    static Context app() {
        return ApplicationProvider.getApplicationContext();
    }
}
