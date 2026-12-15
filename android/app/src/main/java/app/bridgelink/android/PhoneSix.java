package app.bridgelink.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.google.gson.JsonObject;

import app.bridgelink.android.protocol.AskWords;
import app.bridgelink.android.protocol.AutoClock;
import app.bridgelink.android.protocol.CamControl;
import app.bridgelink.android.protocol.ControlGate;
import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Features;
import app.bridgelink.android.protocol.StageSix;

/** Screen mirror, camera, and touches. The link service only forwards. */
public final class PhoneSix {
    public interface Out {
        void frame(String type, JsonObject payload) throws Exception;

        void status(String line);
    }

    private final Context context;
    private final Out out;
    private final Gates gates;
    private final AutoClock clock = new AutoClock(10);
    private final AutoClock.Feature camera = new AutoClock.Feature("Camera");
    private final AutoClock.Feature mirror = new AutoClock.Feature("Mirror");

    public interface Gates {
        boolean paired();

        String flags();

        boolean mirrorActive();
    }

    public PhoneSix(Context context, Out out) {
        this(context, out, new Gates() {
            @Override
            public boolean paired() {
                return false;
            }

            @Override
            public String flags() {
                return "";
            }

            @Override
            public boolean mirrorActive() {
                return false;
            }
        });
    }

    public PhoneSix(Context context, Out out, Gates gates) {
        this.context = context.getApplicationContext();
        this.out = out;
        this.gates = gates == null ? new Gates() {
            @Override
            public boolean paired() {
                return false;
            }

            @Override
            public String flags() {
                return "";
            }

            @Override
            public boolean mirrorActive() {
                return false;
            }
        } : gates;
    }

    public void noteCamera(boolean on, long nowMs) {
        camera.running = on;
        if (on) {
            camera.startedMs = nowMs;
            camera.lastUsedMs = nowMs;
        }
    }

    public void noteMirror(boolean on, long nowMs) {
        mirror.running = on;
        if (on) {
            mirror.startedMs = nowMs;
            mirror.lastUsedMs = nowMs;
        }
    }

    /** Safety net if the Mac goes away. Uses the same stop path as the Stop button. */
    public java.util.List<String> autoTick(long nowMs) {
        int idle = 10;
        try {
            String saved = Prefs.open(context).getString("autoStopMin", "10");
            idle = Integer.parseInt(saved == null ? "10" : saved);
        } catch (Exception ignored) {
        }
        clock.setIdleMin(idle);
        java.util.ArrayList<String> stopped = new java.util.ArrayList<>();
        for (AutoClock.Hit hit : clock.tick(nowMs, mirror, camera)) {
            if (hit.decision != app.bridgelink.android.protocol.AutoStop.Decision.STOP_IDLE
                    && hit.decision != app.bridgelink.android.protocol.AutoStop.Decision.STOP_MAX) {
                continue;
            }
            stopped.add(hit.name);
            if ("Camera".equals(hit.name)) command("cam_stop", "");
            if ("Mirror".equals(hit.name)) command("mirror_stop", "");
        }
        return stopped;
    }

    public boolean known(String kind) {
        return "mirror_stop".equals(kind) || "cam_stop".equals(kind) || "ask_no".equals(kind);
    }

    /** The phone ended the camera or the screen share. The Mac stops waiting and shows why. */
    public void tellStopped(String type, String body) {
        if (!"cam_stop".equals(type) && !"mirror_stop".equals(type)) return;
        try {
            JsonObject payload = new JsonObject();
            if (body != null && !body.isEmpty()) payload.addProperty("body", body);
            out.frame(type, payload);
        } catch (Exception ignored) {
        }
        out.status(body == null || body.isEmpty() ? "Stopped." : body);
    }

    /** The phone started its camera from its own screen. The Mac shows it and tells you. */
    public void tellCameraOn() {
        try {
            JsonObject state = new JsonObject();
            state.addProperty("on", "1");
            state.addProperty("body", AskWords.PHONE_CAMERA_ON);
            out.frame("cam_state", state);
        } catch (Exception ignored) {
        }
    }

    public void command(String kind, String body) {
        if ("ask_no".equals(kind)) {
            // You tapped no (or closed the Android screen-share dialog). Tell the Mac so it stops waiting.
            String feature = AskWords.feature(body);
            try {
                JsonObject error = new JsonObject();
                error.addProperty("code", AskWords.CODE_DENIED);
                error.addProperty("feature", feature);
                error.addProperty("body", AskWords.denied(feature));
                out.frame("error", error);
            } catch (Exception ignored) {
            }
            out.status(AskWords.denied(feature));
            return;
        }
        if ("mirror_stop".equals(kind)) {
            context.stopService(new android.content.Intent(context, MirrorService.class));
            reply("mirror_stop", "");
            out.status("Stopped sharing the screen.");
            return;
        }
        if ("cam_stop".equals(kind)) {
            context.stopService(new android.content.Intent(context, CamService.class));
            reply("cam_stop", "");
            out.status("Camera is off.");
            return;
        }
    }

    public boolean handle(Envelope message) {
        switch (message.type) {
            case "mirror_start" -> {
                if (!mayAsk("mirror")) {
                    out.status("Screen share is off on the phone.");
                    refuse(AskWords.MIRROR, app.bridgelink.android.protocol.ScreenAsk.MIRROR_HINT);
                    AskNote.postOff(context, AskWords.MIRROR);
                    return true;
                }
                ask("mirror", StageSix.qualityName(message.text("quality")), "back", 1, false, false);
                waiting(AskWords.MIRROR);
                out.status("Allow screen share");
                return true;
            }
            case "mirror_stop" -> {
                context.stopService(new android.content.Intent(context, MirrorService.class));
                out.status("The Mac closed the mirror.");
                return true;
            }
            case "cam_start" -> {
                if (!mayAsk("cam")) {
                    out.status("The camera is off on the phone.");
                    refuse(AskWords.CAMERA, app.bridgelink.android.protocol.ScreenAsk.CAM_HINT);
                    AskNote.postOff(context, AskWords.CAMERA);
                    return true;
                }
                int zoom = 1;
                try {
                    zoom = Integer.parseInt(message.text("zoom"));
                } catch (NumberFormatException ignored) {
                }
                ask("cam", "medium", StageSix.facing(message.text("facing")), StageSix.zoom(zoom),
                        "1".equals(message.text("flash")), "1".equals(message.text("mic")));
                waiting(AskWords.CAMERA);
                out.status("Allow the camera");
                return true;
            }
            case "cam_stop" -> {
                context.stopService(new android.content.Intent(context, CamService.class));
                out.status("The Mac closed the camera.");
                return true;
            }
            case "mirror_key" -> {
                Runnable ask = LinkCore.keyRequester();
                if (ask != null) ask.run();
                return true;
            }
            case "cam_set" -> {
                CamControl.Session control = CamControl.live();
                if (control == null || !CamService.live()) {
                    reply("cam_state", "The camera is not on. Press Start camera.");
                    return true;
                }
                String[] applied = control.update(
                        message.text("facing"), message.text("zoom"), message.text("flash"), message.text("mic"));
                JsonObject state = new JsonObject();
                state.addProperty("facing", applied != null && applied.length > 0 ? applied[0] : "");
                state.addProperty("zoom", applied != null && applied.length > 1 ? applied[1] : "");
                state.addProperty("flash", applied != null && applied.length > 2 ? applied[2] : "");
                state.addProperty("mic", applied != null && applied.length > 3 ? applied[3] : "");
                state.addProperty("body", applied != null && applied.length > 4 ? applied[4] : "");
                try {
                    out.frame("cam_state", state);
                } catch (Exception ignored) {
                    out.status("Could not answer the Mac.");
                }
                return true;
            }
            case "control" -> {
                if (!shouldTouch(gates.paired(), gates.flags(), gates.mirrorActive())) {
                    out.status(ControlGate.OFF);
                    try {
                        JsonObject error = new JsonObject();
                        error.addProperty("code", "control_off");
                        error.addProperty("body", ControlGate.OFF);
                        out.frame("error", error);
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                StageSix.Tap tap = StageSix.control(
                        message.text("kind"),
                        number(message.text("x")),
                        number(message.text("y")),
                        number(message.text("x2")),
                        number(message.text("y2")),
                        message.text("text")
                );
                out.status(TouchGate.perform(context, tap));
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    public void onMacSleep() {
        context.stopService(new android.content.Intent(context, MirrorService.class));
        context.stopService(new android.content.Intent(context, CamService.class));
    }

    static boolean shouldTouch(boolean paired, String flags, boolean mirrorActive) {
        return ControlGate.allow(paired, Features.enabled(flags, "control", false), mirrorActive);
    }

    private void refuse(String feature, String line) {
        try {
            JsonObject error = new JsonObject();
            error.addProperty("code", AskWords.CODE_OFF);
            error.addProperty("feature", feature);
            error.addProperty("body", line);
            out.frame("error", error);
        } catch (Exception ignored) {
        }
    }

    /** The phone is showing the Allow screen. The Mac shows "tap Allow on the phone" instead of a silent wait. */
    private void waiting(String feature) {
        try {
            JsonObject wait = new JsonObject();
            wait.addProperty("code", AskWords.CODE_WAIT);
            wait.addProperty("feature", feature);
            wait.addProperty("body", AskWords.WAIT);
            out.frame("error", wait);
        } catch (Exception ignored) {
        }
    }

    private boolean mayAsk(String kind) {
        String flags = gates.flags();
        if ("mirror".equals(kind)) return Features.enabled(flags, "mirror", false);
        if ("cam".equals(kind)) return Features.enabled(flags, "camera", false);
        return false;
    }

    private void ask(String kind, String quality, String facing, int zoom, boolean flash, boolean mic) {
        Intent open = new Intent(context, ConsentActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra("kind", kind);
        open.putExtra("quality", quality);
        open.putExtra("facing", facing);
        open.putExtra("zoom", zoom);
        open.putExtra("flash", flash);
        open.putExtra("mic", mic);
        PendingIntent pending = PendingIntent.getActivity(
                context, kind.hashCode(), open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel("bridgelink.ask", "BridgeLink asks", NotificationManager.IMPORTANCE_HIGH);
            manager.createNotificationChannel(channel);
        }
        boolean fullScreen = true;
        if (Build.VERSION.SDK_INT >= 34 && manager != null && !manager.canUseFullScreenIntent()) {
            fullScreen = false;
        }
        Notification.Builder builder = new Notification.Builder(context, "bridgelink.ask")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("mirror".equals(kind) ? "Mac wants to see your screen" : "Mac wants the camera")
                .setContentText(AskWords.text(kind, false))
                .setContentIntent(pending)
                .setAutoCancel(true);
        if (fullScreen) builder.setFullScreenIntent(pending, true);
        if (manager != null) manager.notify(40 + kind.hashCode(), builder.build());
        try {
            context.startActivity(open);
        } catch (Exception ignored) {
        }
    }

    public void reply(String type, String body) {
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty("body", body == null ? "" : body);
            out.frame(type, payload);
        } catch (Exception error) {
            out.status("Could not answer the Mac.");
        }
    }

    private static int number(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception error) {
            return 0;
        }
    }
}
