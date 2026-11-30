package app.bridgelink.android;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.ByteBuffer;

import app.bridgelink.android.protocol.Frame;
import app.bridgelink.android.protocol.MediaQueue;
import app.bridgelink.android.protocol.StageSix;

/**
 * Encodes one frame with the platform H.264 encoder and offers it to MediaQueue.
 * This does not cover MediaProjection or a real phone display. The emulator has no user consent dialog.
 */
@RunWith(AndroidJUnit4.class)
public class MirrorEncoderDeviceTest {
    @Test(timeout = 60_000)
    public void firstOutputHasSetsAndAKeyframe() throws Exception {
        MediaCodec codec = MediaCodec.createEncoderByType("video/avc");
        MediaFormat format = MediaFormat.createVideoFormat("video/avc", 320, 240);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        format.setInteger(MediaFormat.KEY_BIT_RATE, 400_000);
        format.setInteger(MediaFormat.KEY_FRAME_RATE, 15);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        codec.start();
        try {
            int in = codec.dequeueInputBuffer(2_000);
            Assert.assertTrue("encoder gave no input buffer", in >= 0);
            ByteBuffer input = codec.getInputBuffer(in);
            Assert.assertNotNull(input);
            byte[] yuv = new byte[input.capacity()];
            input.clear();
            input.put(yuv);
            codec.queueInputBuffer(in, 0, yuv.length, 0, 0);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean sawConfig = false;
            boolean sawKey = false;
            MediaQueue queue = new MediaQueue();
            long end = System.currentTimeMillis() + 8_000;
            while (System.currentTimeMillis() < end && !(sawConfig && sawKey)) {
                int out = codec.dequeueOutputBuffer(info, 500);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat changed = codec.getOutputFormat();
                    ByteBuffer csd0 = changed.getByteBuffer("csd-0");
                    ByteBuffer csd1 = changed.getByteBuffer("csd-1");
                    if (csd0 != null && csd1 != null && csd0.remaining() > 0 && csd1.remaining() > 0) {
                        sawConfig = true;
                        int n0 = csd0.remaining();
                        int n1 = csd1.remaining();
                        byte[] sets = new byte[n0 + n1];
                        csd0.get(sets, 0, n0);
                        csd1.get(sets, n0, n1);
                        byte[] packed = StageSix.pack(1, 2, 0, 1, sets);
                        MediaQueue.Result kept = queue.offer(Frame.encode(Frame.BINARY, packed), false);
                        Assert.assertTrue("parameter sets were dropped", kept.kept);
                    }
                    continue;
                }
                if (out < 0) continue;
                ByteBuffer data = codec.getOutputBuffer(out);
                boolean config = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                boolean key = (info.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0;
                if (data != null && info.size > 0) {
                    byte[] raw = new byte[info.size];
                    data.position(info.offset);
                    data.get(raw);
                    if (config) sawConfig = true;
                    if (key) {
                        sawKey = true;
                        byte[] packed = StageSix.pack(1, 1, 0, 1, raw);
                        MediaQueue.Result kept = queue.offer(Frame.encode(Frame.BINARY, packed), true);
                        Assert.assertTrue("keyframe was dropped", kept.kept);
                    }
                }
                codec.releaseOutputBuffer(out, false);
            }
            Assert.assertTrue("no csd-0/csd-1", sawConfig);
            Assert.assertTrue("no keyframe", sawKey);
        } finally {
            codec.stop();
            codec.release();
        }
    }
}
