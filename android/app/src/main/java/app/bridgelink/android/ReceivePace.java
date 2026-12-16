package app.bridgelink.android;

import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.ProgressPace;
import app.bridgelink.android.protocol.TransferEnd;
import app.bridgelink.android.protocol.TransferMath;
import app.bridgelink.android.protocol.TransferWords;

/**
 * Round feedback2: a file from the Mac now shows its bar, percent, speed and "MB left" on the phone,
 * like a send does, and Cancel on the phone stops it on both devices and deletes the partial file.
 * Before this, the phone showed nothing until the file was saved.
 */
final class ReceivePace {
    private final LinkCore core;
    /** File id to {started, last shown} in milliseconds. */
    private final Map<String, long[]> clocks = new HashMap<>();

    ReceivePace(LinkCore core) {
        this.core = core;
    }

    synchronized void began(String id) {
        if (core.files == null || core.files.progress(id) == null) return;
        long now = System.currentTimeMillis();
        clocks.put(id, new long[] {now, 0});
        show(id, now, true);
    }

    synchronized void chunk(String id) {
        if (!clocks.containsKey(id)) return;
        show(id, System.currentTimeMillis(), false);
    }

    /** Returns true when this id was a file arriving here, so the caller clears the card. */
    synchronized boolean ended(String id) {
        return clocks.remove(id) != null;
    }

    synchronized boolean active() {
        return !clocks.isEmpty();
    }

    private void show(String id, long now, boolean first) {
        long[] clock = clocks.get(id);
        long[] got = core.files == null ? null : core.files.progress(id);
        if (clock == null || got == null) return;
        int percent = TransferMath.percent(got[0], got[1]);
        if (!first && !ProgressPace.show(clock[1], now, percent)) return;
        clock[1] = now;
        long elapsed = Math.max(1, now - clock[0]);
        String detail = TransferMath.detail(percent, TransferMath.speed(got[0], elapsed), TransferMath.left(got[0], got[1], elapsed));
        core.publish(TransferWords.receiving(core.files.incomingName(id), percent), null, detail + "\n" + TransferMath.amount(got[0], got[1]));
    }

    /** Cancel on the phone: stop every file arriving from the Mac, tell the Mac, and drop the partial. */
    void cancelAll() {
        FileBridge files = core.files;
        if (files == null) return;
        for (String id : files.incomingIds()) {
            String name = files.incomingName(id);
            ended(id);
            files.cancel(id);
            core.outbox.submit(() -> {
                try {
                    JsonObject payload = new JsonObject();
                    payload.addProperty("id", id);
                    core.writeEnvelope(Envelope.make("file_cancel", "android", payload));
                } catch (Exception ignored) {
                }
            });
            core.publish(TransferWords.stopped(name), null, TransferEnd.CLEAR);
        }
    }
}
