package app.bridgelink.android;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Surface;
import android.view.WindowManager;

import java.nio.ByteBuffer;
import java.util.List;

import app.bridgelink.android.protocol.MirrorGate;
import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Frame;
import app.bridgelink.android.protocol.StageSix;

/** Hardware H.264 of the phone screen. The Mac decodes it. Closing the Mac window stops this. */
public final class MirrorCast {
    private MediaCodec codec;
    private Surface surface;
    private MediaProjection projection;
    private android.hardware.display.VirtualDisplay display;
    private Thread drain;
    private Context app;
    private String qualityName = "medium";
    private DisplayManager.DisplayListener listener;
    private int seenW;
    private int seenH;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private volatile boolean stopping;
    private byte[] lastConfig;
    private volatile Ended ended;

    /** Sharing ended on the phone, not by the Mac or the service. The service stops and tells the Mac. */
    public interface Ended {
        void ended(MirrorCast cast, String reason);
    }

    public void setEnded(Ended listener) {
        ended = listener;
    }

    /** A projection is held and this session was not stopped. */
    public boolean alive() {
        return !stopping && projection != null;
    }

    /** The system or the status-bar "Stop sharing" ended the projection. */
    void projectionStopped() {
        endFromPhone(MirrorWords.STOPPED_ON_PHONE);
    }

    private void endFromPhone(String reason) {
        if (stopping) return;
        MirrorGate.end(this);
        stop();
        Ended listener = ended;
        if (listener != null) main.post(() -> listener.ended(this, reason));
    }

    public void start(Context context, MediaProjection mediaProjection, String quality) {
        stop();
        stopping = false;
        app = context.getApplicationContext();
        qualityName = quality;
        projection = mediaProjection;
        projection.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                projectionStopped();
            }
        }, main);
        listen();
        try {
            beginPicture();
        } catch (Exception error) {
            LinkService.postStatus("This phone could not start the screen encoder.");
            tellMac("mirror_error", "This phone could not start the screen encoder.", 0, 0, 0);
            stop();
        }
    }

    /** Opens the virtual display once. Turning the phone must not call this again. */
    private void beginPicture() throws Exception {
        int[] screen = screen(app);
        seenW = screen[0];
        seenH = screen[1];
        StageSix.Picture shaped = openEncoder(screen[0], screen[1]);
        tellMac("mirror_on", "", shaped.width, shaped.height, shaped.fps);
        DisplayMetrics metrics = app.getResources().getDisplayMetrics();
        display = projection.createVirtualDisplay(
                "BridgeLink",
                shaped.width,
                shaped.height,
                metrics.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
        );
        running = true;
        LinkService.onNeedKey(this::requestKey);
        startDrain();
    }

    private StageSix.Picture openEncoder(int width, int height) throws Exception {
        StageSix.Picture shaped = StageSix.fit16(StageSix.quality(qualityName), width, height);
        try {
            return configure(shaped, true);
        } catch (Exception first) {
            releaseCodec();
            try {
                return configure(new StageSix.Picture(1280, 720, StageSix.bitrateFor(1280, 720, 15), 15), false);
            } catch (Exception second) {
                releaseCodec();
                return configure(new StageSix.Picture(640, 360, StageSix.bitrateFor(640, 360, 15), 15), false);
            }
        }
    }

    private StageSix.Picture configure(StageSix.Picture shaped, boolean allowHigh) throws Exception {
        MediaFormat format = MediaFormat.createVideoFormat("video/avc", shaped.width, shaped.height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE, StageSix.bitrateFor(shaped.width, shaped.height, shaped.fps));
        format.setInteger(MediaFormat.KEY_FRAME_RATE, shaped.fps);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        if (Build.VERSION.SDK_INT >= 29) {
            format.setInteger(MediaFormat.KEY_PREPEND_HEADER_TO_SYNC_FRAMES, 1);
        }
        format.setInteger(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000);
        if (Build.VERSION.SDK_INT >= 31) {
            format.setInteger(MediaFormat.KEY_MAX_FPS_TO_ENCODER, shaped.fps);
        }
        codec = MediaCodec.createEncoderByType("video/avc");
        if (allowHigh) {
            MediaCodecInfo.CodecProfileLevel high = highProfile(codec.getCodecInfo());
            if (high != null) {
                format.setInteger(MediaFormat.KEY_PROFILE, high.profile);
                if (high.level > 0) format.setInteger(MediaFormat.KEY_LEVEL, high.level);
            }
        } else {
            format.setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
            format.setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel31);
        }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        surface = codec.createInputSurface();
        codec.start();
        return shaped;
    }

    private void releaseCodec() {
        if (codec != null) {
            try {
                codec.release();
            } catch (Exception ignored) {
            }
            codec = null;
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }

    private static MediaCodecInfo.CodecProfileLevel highProfile(MediaCodecInfo info) {
        if (info == null) return null;
        MediaCodecInfo.CodecCapabilities caps;
        try {
            caps = info.getCapabilitiesForType("video/avc");
        } catch (Exception error) {
            return null;
        }
        if (caps.profileLevels == null) return null;
        MediaCodecInfo.CodecProfileLevel best = null;
        for (MediaCodecInfo.CodecProfileLevel level : caps.profileLevels) {
            if (level.profile != MediaCodecInfo.CodecProfileLevel.AVCProfileHigh) continue;
            if (best == null || level.level > best.level) best = level;
        }
        return best;
    }

    private void startDrain() {
        drain = new Thread(this::drain, "bridgelink-mirror");
        drain.start();
    }

    private void listen() {
        if (app == null) return;
        DisplayManager manager = (DisplayManager) app.getSystemService(Context.DISPLAY_SERVICE);
        if (manager == null) return;
        listener = new DisplayManager.DisplayListener() {
            @Override
            public void onDisplayAdded(int displayId) {
            }

            @Override
            public void onDisplayRemoved(int displayId) {
            }

            @Override
            public void onDisplayChanged(int displayId) {
                if (displayId != Display.DEFAULT_DISPLAY || !running) return;
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    new Thread(MirrorCast.this::rebuild, "bridgelink-mirror-rebuild").start();
                    return;
                }
                rebuild();
            }
        };
        manager.registerDisplayListener(listener, main);
    }

    private void unlisten() {
        if (app == null || listener == null) return;
        DisplayManager manager = (DisplayManager) app.getSystemService(Context.DISPLAY_SERVICE);
        if (manager != null) manager.unregisterDisplayListener(listener);
        listener = null;
    }

    private void rebuild() {
        if (stopping || !running || projection == null || app == null || display == null) return;
        int[] next = screen(app);
        if (next[0] == seenW && next[1] == seenH) return;
        if (next[0] < 2 || next[1] < 2) return;
        Thread oldDrain = drain;
        MediaCodec oldCodec = codec;
        Surface oldSurface = surface;
        running = false;
        drain = null;
        codec = null;
        surface = null;
        if (oldDrain != null) oldDrain.interrupt();
        MirrorStop.joinDrain(oldDrain, MirrorStop.JOIN_MS);
        if (stopping || projection == null || display == null) {
            releaseEncoder(oldCodec, oldSurface);
            return;
        }
        try {
            StageSix.Picture shaped = openEncoder(next[0], next[1]);
            DisplayMetrics metrics = app.getResources().getDisplayMetrics();
            display.resize(shaped.width, shaped.height, metrics.densityDpi);
            display.setSurface(surface);
            releaseEncoder(oldCodec, oldSurface);
            seenW = next[0];
            seenH = next[1];
            running = true;
            startDrain();
            requestKey();
        } catch (Exception error) {
            releaseEncoder(oldCodec, oldSurface);
            LinkService.postStatus("This phone could not start the screen encoder.");
            endFromPhone("This phone could not start the screen encoder.");
        }
    }

    private static void releaseEncoder(MediaCodec dying, Surface dyingSurface) {
        if (dyingSurface != null) {
            try {
                dyingSurface.release();
            } catch (Exception ignored) {
            }
        }
        if (dying != null) {
            try {
                dying.stop();
            } catch (Exception ignored) {
            }
            try {
                dying.release();
            } catch (Exception ignored) {
            }
        }
    }

    private void releasePicture() {
        Thread thread = drain;
        drain = null;
        if (thread != null) thread.interrupt();
        MediaCodec dying = codec;
        android.hardware.display.VirtualDisplay dyingDisplay = display;
        Surface dyingSurface = surface;
        codec = null;
        display = null;
        surface = null;
        MirrorStop.stopEncoder(thread, MirrorStop.JOIN_MS, () -> {
            if (dyingDisplay != null) dyingDisplay.release();
            if (dyingSurface != null) dyingSurface.release();
            if (dying != null) {
                try {
                    dying.stop();
                } catch (Exception ignored) {
                }
                dying.release();
            }
        });
    }

    @SuppressWarnings("deprecation")
    private static int[] screen(Context context) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowManager manager = context.getSystemService(WindowManager.class);
            if (manager != null) {
                Rect bounds = manager.getMaximumWindowMetrics().getBounds();
                return new int[]{bounds.width(), bounds.height()};
            }
        }
        WindowManager manager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (manager != null) {
            Display display = manager.getDefaultDisplay();
            DisplayMetrics metrics = new DisplayMetrics();
            display.getRealMetrics(metrics);
            return new int[]{metrics.widthPixels, metrics.heightPixels};
        }
        return new int[]{0, 0};
    }

    public void stop() {
        if (stopping) return;
        stopping = true;
        running = false;
        unlisten();
        LinkService.onNeedKey(null);
        releasePicture();
        MediaProjection dyingProjection = projection;
        projection = null;
        app = null;
        if (dyingProjection != null) {
            try {
                dyingProjection.stop();
            } catch (Exception ignored) {
            }
        }
    }

    public void requestKey() {
        MediaCodec live = codec;
        if (live == null) return;
        try {
            android.os.Bundle params = new android.os.Bundle();
            params.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
            live.setParameters(params);
        } catch (Exception ignored) {
        }
    }

    private void drain() {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean sentSets = false;
        while (running) {
            MediaCodec live = codec;
            if (live == null) break;
            int index;
            try {
                index = live.dequeueOutputBuffer(info, 20_000);
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !sentSets) {
                    sentSets = sendSets(live.getOutputFormat());
                }
                if (index < 0) continue;
                ByteBuffer buffer = live.getOutputBuffer(index);
                if (buffer != null && info.size > 0) {
                    byte[] data = new byte[info.size];
                    buffer.position(info.offset);
                    buffer.limit(info.offset + info.size);
                    buffer.get(data);
                    boolean config = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                    if (config) {
                        sentSets = sendSets(data) || sentSets;
                    } else {
                        int flags = (info.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0 ? 1 : 0;
                        if (flags == 1 && lastConfig != null) sendSets(lastConfig);
                        sendPieces(1, flags, data);
                    }
                }
                live.releaseOutputBuffer(index, false);
            } catch (Exception error) {
                // The encoder died. Close control at once, then stop and tell the Mac (M3).
                if (running && !stopping && Thread.currentThread() == drain) {
                    MirrorGate.end(this);
                    main.post(() -> endFromPhone(MirrorWords.ENCODER_DIED));
                }
                break;
            }
        }
    }

    private boolean sendSets(MediaFormat format) {
        ByteBuffer csd0 = format.getByteBuffer("csd-0");
        ByteBuffer csd1 = format.getByteBuffer("csd-1");
        if (csd0 == null && csd1 == null) return false;
        byte[] first = copy(csd0);
        byte[] second = copy(csd1);
        byte[] data = new byte[first.length + second.length];
        System.arraycopy(first, 0, data, 0, first.length);
        System.arraycopy(second, 0, data, first.length, second.length);
        return sendSets(data);
    }

    private static byte[] copy(ByteBuffer buffer) {
        if (buffer == null) return new byte[0];
        ByteBuffer view = buffer.duplicate();
        byte[] data = new byte[view.remaining()];
        view.get(data);
        return data;
    }

    private boolean sendSets(byte[] data) {
        if (data != null && data.length > 0) lastConfig = data;
        byte[][] sets = StageSix.parameterSets(data);
        if (sets == null) return false;
        sendPieces(1, 2, StageSix.toAvcc(sets[0]));
        sendPieces(1, 2, StageSix.toAvcc(sets[1]));
        return true;
    }

    private void sendPieces(int stream, int flags, byte[] data) {
        if (data == null || data.length == 0) return;
        List<byte[]> parts = StageSix.chunks(data);
        for (int i = 0; i < parts.size(); i++) {
            byte[] packed = StageSix.pack(stream, flags, i, parts.size(), parts.get(i));
            if (packed != null) LinkService.sendRaw(Frame.encode(Frame.BINARY, packed));
        }
    }

    private static void tellMac(String type, String body, int w, int h, int fps) {
        LinkCore live = LinkCore.running;
        if (live == null || !live.paired) return;
        try {
            com.google.gson.JsonObject payload = new com.google.gson.JsonObject();
            if (body != null && !body.isEmpty()) payload.addProperty("body", body);
            if (w > 0) payload.addProperty("w", Integer.toString(w));
            if (h > 0) payload.addProperty("h", Integer.toString(h));
            if (fps > 0) payload.addProperty("fps", Integer.toString(fps));
            live.writeEnvelope(Envelope.make(type, "android", payload));
        } catch (Exception ignored) {
        }
    }
}
