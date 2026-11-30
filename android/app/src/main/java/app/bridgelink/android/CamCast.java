package app.bridgelink.android;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.HandlerThread;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.List;

import app.bridgelink.android.protocol.CamControl;
import app.bridgelink.android.protocol.Frame;
import app.bridgelink.android.protocol.MicGuard;
import app.bridgelink.android.protocol.MicOwner;
import app.bridgelink.android.protocol.StageSix;
import app.bridgelink.android.protocol.TorchPick;

/** Phone camera as JPEGs, plus optional mic audio. The Mac shows them in a window. */
public final class CamCast implements CamControl.Session {
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private final Object micLock = new Object();
    private AudioRecord mic;
    private MicOwner micOwner = new MicOwner();
    private HandlerThread thread;
    private volatile boolean running;
    private long lastFrame;
    private int sensorDegrees;
    private boolean frontCamera;
    private Context app;
    private String facingNow = "back";
    private int zoomNow = 1;
    private boolean flashNow;
    private boolean micNow;
    private CameraCharacteristics infoNow;
    private Handler handlerNow;

    public void start(Context context, String facing, int zoom, boolean flash, boolean withMic) {
        stop();
        micOwner = new MicOwner();
        app = context.getApplicationContext();
        facingNow = StageSix.facing(facing);
        zoomNow = StageSix.zoom(zoom);
        flashNow = flash;
        micNow = withMic;
        CameraManager manager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (manager == null) {
            LinkService.postStatus("This phone has no camera.");
            return;
        }
        try {
            TorchPick.Choice choice = choose(manager, StageSix.facing(facing), flash);
            if (choice.id == null) {
                LinkService.postStatus("That camera is not on this phone.");
                return;
            }
            if (choice.status != null) LinkService.postStatus(choice.status);
            String id = choice.id;
            flashNow = choice.flashOn;
            CameraCharacteristics info = manager.getCameraCharacteristics(id);
            Integer sensor = info.get(CameraCharacteristics.SENSOR_ORIENTATION);
            Integer lens = info.get(CameraCharacteristics.LENS_FACING);
            frontCamera = lens != null && lens == CameraCharacteristics.LENS_FACING_FRONT;
            sensorDegrees = sensor == null ? 0 : sensor;
            thread = new HandlerThread("bridgelink-cam");
            thread.start();
            Handler handler = new Handler(thread.getLooper());
            reader = ImageReader.newInstance(960, 540, ImageFormat.YUV_420_888, 2);
            reader.setOnImageAvailableListener(imageReader -> sendJpeg(imageReader, StageSix.jpegQuality("medium")), handler);
            running = true;
            manager.openCamera(id, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice device) {
                    camera = device;
                    infoNow = info;
                    handlerNow = handler;
                    begin(device, info, zoomNow, flashNow, handler);
                }

                @Override
                public void onDisconnected(CameraDevice device) {
                    stop();
                }

                @Override
                public void onError(CameraDevice device, int error) {
                    LinkService.postStatus("The camera stopped.");
                    stop();
                }
            }, handler);
            if (withMic) startMic();
        } catch (SecurityException error) {
            LinkService.postStatus("Camera was not allowed.");
            stop();
        } catch (Exception error) {
            LinkService.postStatus("The camera could not start.");
            stop();
        }
    }

    @Override
    public String[] update(String facing, String zoom, String flash, String mic) {
        String[] clamped = CamControl.clamp(facing, zoom, flash, mic);
        String body = "front".equals(clamped[0]) && "1".equals(flash) && "0".equals(clamped[2])
                ? "The front camera has no flash."
                : "Camera updated.";
        int level = 1;
        try {
            level = Integer.parseInt(clamped[1]);
        } catch (NumberFormatException ignored) {
        }
        boolean torch = "1".equals(clamped[2]);
        boolean wantMic = "1".equals(clamped[3]);
        if (!clamped[0].equals(facingNow) && app != null) {
            Context ctx = app;
            start(ctx, clamped[0], level, torch, wantMic);
        } else {
            facingNow = clamped[0];
            zoomNow = level;
            flashNow = torch;
            if (wantMic && !micNow) startMic();
            if (!wantMic && micNow) stopMic();
            micNow = wantMic;
            reconfigure();
        }
        return new String[] {clamped[0], clamped[1], clamped[2], wantMic ? "1" : "0", body};
    }

    private void reconfigure() {
        CameraCaptureSession live = session;
        CameraDevice device = camera;
        CameraCharacteristics info = infoNow;
        Handler handler = handlerNow;
        if (live == null || device == null || info == null || handler == null || reader == null) return;
        try {
            Rect crop = crop(info, zoomNow);
            CaptureRequest.Builder request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            request.addTarget(reader.getSurface());
            if (crop != null) request.set(CaptureRequest.SCALER_CROP_REGION, crop);
            request.set(CaptureRequest.FLASH_MODE, flashNow ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
            live.setRepeatingRequest(request.build(), null, handler);
        } catch (Exception error) {
            LinkService.postStatus("The camera preview stopped.");
        }
    }

    private void stopMic() {
        synchronized (micLock) {
            if (mic == null) return;
            micOwner.release(() -> {
                try {
                    mic.stop();
                } catch (Exception ignored) {
                }
                mic.release();
                mic = null;
            });
        }
    }

    public void stop() {
        running = false;
        synchronized (micLock) {
            if (session != null) {
                session.close();
                session = null;
            }
            if (camera != null) {
                camera.close();
                camera = null;
            }
            if (reader != null) {
                reader.close();
                reader = null;
            }
            if (mic != null) {
                micOwner.release(() -> {
                    try {
                        mic.stop();
                    } catch (Exception ignored) {
                    }
                    mic.release();
                    mic = null;
                });
            } else {
                micOwner.release(null);
            }
        }
        if (thread != null) {
            thread.quitSafely();
            thread = null;
        }
    }

    private void begin(CameraDevice device, CameraCharacteristics info, int zoom, boolean flash, Handler handler) {
        try {
            Rect crop = crop(info, zoom);
            device.createCaptureSession(java.util.Collections.singletonList(reader.getSurface()), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession next) {
                    session = next;
                    try {
                        CaptureRequest.Builder request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        request.addTarget(reader.getSurface());
                        if (crop != null) request.set(CaptureRequest.SCALER_CROP_REGION, crop);
                        request.set(CaptureRequest.FLASH_MODE, flash
                                ? CaptureRequest.FLASH_MODE_TORCH
                                : CaptureRequest.FLASH_MODE_OFF);
                        next.setRepeatingRequest(request.build(), null, handler);
                    } catch (Exception error) {
                        LinkService.postStatus("The camera preview stopped.");
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession next) {
                    LinkService.postStatus("The camera preview was refused.");
                }
            }, handler);
        } catch (Exception error) {
            LinkService.postStatus("The camera preview stopped.");
        }
    }

    private void sendJpeg(ImageReader imageReader, int quality) {
        Image image = null;
        try {
            image = imageReader.acquireLatestImage();
            if (image == null || !running) return;
            long now = System.currentTimeMillis();
            if (now - lastFrame < 100) return;
            lastFrame = now;
            byte[] nv21 = nv21(image);
            if (nv21 == null) return;
            int angle = StageSix.cameraAngle(sensorDegrees, displayTurn(), frontCamera);
            byte[] turned = StageSix.rotateNv21(nv21, image.getWidth(), image.getHeight(), angle, frontCamera);
            int width = image.getWidth();
            int height = image.getHeight();
            if (angle == 90 || angle == 270) {
                int swap = width;
                width = height;
                height = swap;
            }
            YuvImage yuv = new YuvImage(turned, ImageFormat.NV21, width, height, null);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            yuv.compressToJpeg(new Rect(0, 0, width, height), quality, out);
            byte[] jpeg = out.toByteArray();
            if (jpeg.length > 400_000) return;
            List<byte[]> parts = StageSix.chunks(jpeg);
            for (int i = 0; i < parts.size(); i++) {
                byte[] packed = StageSix.pack(2, 0, i, parts.size(), parts.get(i));
                if (packed != null) LinkService.sendRaw(Frame.encode(Frame.BINARY, packed));
            }
        } catch (Exception ignored) {
        } finally {
            if (image != null) image.close();
        }
    }

    private void startMic() {
        synchronized (micLock) {
            if (!running) return;
            int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) return;
            try {
                mic = new AudioRecord(MediaRecorder.AudioSource.MIC, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2);
                if (mic.getState() != AudioRecord.STATE_INITIALIZED) {
                    mic.release();
                    mic = null;
                    return;
                }
                mic.startRecording();
                Thread worker = new Thread(() -> {
                    byte[] buf = new byte[640];
                    while (true) {
                        int n = micOwner.read(() -> {
                            if (!MicGuard.read(running, mic != null)) return Integer.MIN_VALUE;
                            AudioRecord current = mic;
                            if (current == null) return Integer.MIN_VALUE;
                            return current.read(buf, 0, buf.length);
                        });
                        if (n == Integer.MIN_VALUE) return;
                        if (n <= 0) continue;
                        byte[] packed = StageSix.pack(3, 0, 0, 1, n == buf.length ? buf : java.util.Arrays.copyOf(buf, n));
                        if (packed != null) LinkService.sendRaw(Frame.encode(Frame.BINARY, packed));
                    }
                }, "bridgelink-mic");
                worker.start();
            } catch (SecurityException error) {
                LinkService.postStatus("The microphone was not allowed. The picture still works.");
            }
        }
    }

    private static TorchPick.Choice choose(CameraManager manager, String facing, boolean needFlash) throws Exception {
        java.util.ArrayList<TorchPick.Cam> cameras = new java.util.ArrayList<>();
        for (String id : manager.getCameraIdList()) {
            CameraCharacteristics info = manager.getCameraCharacteristics(id);
            Integer lens = info.get(CameraCharacteristics.LENS_FACING);
            Boolean flash = info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            String side = lens != null && lens == CameraCharacteristics.LENS_FACING_FRONT ? "front" : "back";
            cameras.add(new TorchPick.Cam(id, side, Boolean.TRUE.equals(flash)));
        }
        return TorchPick.pick(facing, needFlash, cameras);
    }

    @SuppressWarnings("deprecation")
    private int displayTurn() {
        if (app == null) return 0;
        android.view.WindowManager manager = (android.view.WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
        if (manager == null) return 0;
        return manager.getDefaultDisplay().getRotation() * 90;
    }

    private static Rect crop(CameraCharacteristics info, int zoom) {
        Rect full = info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        if (full == null || zoom <= 1) return full;
        int width = full.width() / zoom;
        int height = full.height() / zoom;
        int x = full.centerX() - width / 2;
        int y = full.centerY() - height / 2;
        return new Rect(x, y, x + width, y + height);
    }

    private static byte[] nv21(Image image) {
        Image.Plane y = image.getPlanes()[0];
        Image.Plane u = image.getPlanes()[1];
        Image.Plane v = image.getPlanes()[2];
        ByteBuffer yb = y.getBuffer();
        ByteBuffer ub = u.getBuffer();
        ByteBuffer vb = v.getBuffer();
        int width = image.getWidth();
        int height = image.getHeight();
        byte[] out = new byte[width * height * 3 / 2];
        int pos = 0;
        int yRow = y.getRowStride();
        for (int row = 0; row < height; row++) {
            yb.position(row * yRow);
            yb.get(out, pos, width);
            pos += width;
        }
        int cRow = v.getRowStride();
        int cPix = v.getPixelStride();
        for (int row = 0; row < height / 2; row++) {
            for (int col = 0; col < width / 2; col++) {
                int offset = row * cRow + col * cPix;
                out[pos++] = vb.get(offset);
                out[pos++] = ub.get(offset);
            }
        }
        return out;
    }
}
