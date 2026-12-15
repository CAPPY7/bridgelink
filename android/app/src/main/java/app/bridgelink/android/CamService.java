package app.bridgelink.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.content.ContextCompat;

import app.bridgelink.android.protocol.CamControl;
import app.bridgelink.android.protocol.ServiceStart;

/** Keeps the phone camera on while the Mac window is open. */
public final class CamService extends Service {
    public static final String ACTION_STOP = "app.bridgelink.android.CAM_STOP";
    private CamCast cast;
    private static volatile CamService running;

    public static boolean live() {
        return running != null;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (ServiceStart.stopFirst(intent == null ? null : intent.getAction(), ACTION_STOP)) {
            stopQuiet();
            return START_NOT_STICKY;
        }
        boolean asked = intent != null && intent.getBooleanExtra("mic", false);
        boolean camera = ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        boolean micGranted = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean mic = ServiceStart.micOn(asked, micGranted);
        if (asked && !mic) LinkService.postStatus("The microphone was not allowed. The picture still works.");
        if (!ServiceStart.cameraReady(camera, mic, micGranted)) {
            LinkService.postStatus("Allow the camera before the Mac can see it.");
            tellMac("Allow the camera on the phone first.");
            stopQuiet();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
                if (micGranted && Build.VERSION.SDK_INT >= 34) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                startForeground(72, note(), type);
            } else {
                startForeground(72, note());
            }
        } catch (SecurityException error) {
            LinkService.postStatus("Allow the camera before the Mac can see it.");
            stopQuiet();
            return START_NOT_STICKY;
        }
        if (cast != null) cast.stop();
        running = this;
        cast = new CamCast();
        cast.setEnded(this::onCastEnded);
        CamControl.attach(cast);
        if (LinkCore.running != null && LinkCore.running.six != null) {
            LinkCore.running.six.noteCamera(true, System.currentTimeMillis());
        }
        cast.start(
                this,
                intent == null ? "back" : intent.getStringExtra("facing"),
                intent == null ? 1 : intent.getIntExtra("zoom", 1),
                intent != null && intent.getBooleanExtra("flash", false),
                mic
        );
        LinkService.postStatus("The Mac can see the camera.");
        LinkCore live = LinkCore.running;
        if (live != null && live.paired && live.six != null) {
            // Socket writes never run on the main thread. The Mac shows the camera and posts a notice.
            live.outbox.submit(live.six::tellCameraOn);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        halt();
        super.onDestroy();
    }

    /** The camera ended on the phone. Drop the notification and tell the Mac, so it stops waiting (W1, W2). */
    void onCastEnded(CamCast which, String reason) {
        if (which == null || which != cast) return;
        tellMac(reason);
        halt();
    }

    private static void tellMac(String reason) {
        LinkCore core = LinkCore.running;
        if (core != null && core.paired && core.six != null) {
            core.outbox.submit(() -> core.six.tellStopped("cam_stop", reason));
        }
    }

    private void stopQuiet() {
        if (running == this) running = null;
        noteOff();
        CamControl.attach(null);
        if (cast != null) cast.stop();
        cast = null;
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (RuntimeException ignored) {
        }
        stopSelf();
    }

    private void halt() {
        if (running == this) running = null;
        noteOff();
        CamControl.attach(null);
        if (cast != null) cast.stop();
        cast = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification note() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager.getNotificationChannel("camera") == null) {
            manager.createNotificationChannel(new NotificationChannel("camera", "Phone camera", NotificationManager.IMPORTANCE_LOW));
        }
        return new Notification.Builder(this, "camera")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("BridgeLink")
                .setContentText("The Mac is using the camera")
                .build();
    }

    private void noteOff() {
        if (LinkCore.running != null && LinkCore.running.six != null) {
            LinkCore.running.six.noteCamera(false, System.currentTimeMillis());
        }
    }
}
