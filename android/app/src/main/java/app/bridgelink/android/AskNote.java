package app.bridgelink.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import app.bridgelink.android.protocol.AskWords;

/** A phone notification when the Mac asks for something the phone has switched off. The tap opens Settings. */
public final class AskNote {
    static final String CHANNEL = "bridgelink.ask";

    private AskNote() {}

    /** Notification id for one feature, so a second ask replaces the first instead of stacking. */
    static int id(String kind) {
        return 60 + (AskWords.feature(kind).hashCode() & 0x0f);
    }

    public static void postOff(Context context, String kind) {
        Context app = context.getApplicationContext();
        NotificationManager manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "BridgeLink asks", NotificationManager.IMPORTANCE_HIGH));
        }
        Intent open = new Intent(app, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra("page", "settings");
        PendingIntent pending = PendingIntent.getActivity(
                app, id(kind), open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String text = AskWords.text(kind, true);
        Notification note = new Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(AskWords.title(kind))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build();
        try {
            manager.notify(id(kind), note);
        } catch (SecurityException ignored) {
            // Notifications are not allowed. The Mac still gets the reason.
        }
    }
}
