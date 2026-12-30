package org.telegram.ui.Brinagram.calls;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import android.util.Log;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;
import java.util.Locale;

/** Sends one tone in as the microphone and another as the other side, then listens to the saved file. */
public final class CallRecorderCheck {

    private static final String TAG = "CallRecorderCheck";
    private static final int NEAR_HZ = 440, FAR_HZ = 880, QUIET_HZ = 1500;
    private static final int SECONDS = 6, BLOCK = 480;

    private CallRecorderCheck() {}

    public static void run(int account, String name, boolean stereo, Utilities.Callback<String> report) {
        final CallRecording recording = new CallRecording(System.currentTimeMillis(), UserConfig.getInstance(account).getClientUserId(), 0, 0, name, true);
        final CallRecordingStore store = CallRecordingStore.getInstance();
        store.begin(recording);
        final int[] fed = new int[2];
        final CallRecorderEngine[] engine = new CallRecorderEngine[1];
        engine[0] = new CallRecorderEngine(CallRecordingStore.framedFile(recording), CallRecordingStore.finishedFile(recording), stereo, CallRecordConfig.bitrate(), duration -> {
            String result;
            try {
                result = inspect(CallRecordingStore.finishedFile(recording), stereo, duration, engine[0].overruns(), fed);
            } catch (Exception e) {
                FileLog.e(e);
                result = "FAILED " + e;
            }
            final String text = result;
            Log.i(TAG, text);
            store.finish(recording, duration, () -> report.run(text));
        });
        engine[0].start(true);
        final Thread near = feeder(true, fed), far = feeder(false, fed);
        near.start();
        far.start();
        AndroidUtilities.runOnUIThread(engine[0]::stop, SECONDS * 1000L);
    }

    private static Thread feeder(boolean near, int[] changedBlocks) {
        return new Thread(() -> {
            final ByteBuffer block = ByteBuffer.allocateDirect(BLOCK * 2).order(ByteOrder.nativeOrder());
            final short[] sent = new short[BLOCK];
            final long start = SystemClock.elapsedRealtime();
            for (int n = 0; n < (SECONDS + 1) * 100; n++) {
                for (int i = 0; i < BLOCK; i++) {
                    sent[i] = (short) (9000 * Math.sin(2 * Math.PI * (near ? NEAR_HZ : FAR_HZ) * (n * (long) BLOCK + i) / DualStreamPcmMixer.RATE));
                    block.putShort(i * 2, sent[i]);
                }
                if (near) {
                    CallRecorderEngine.onCaptured(block, BLOCK * 2, DualStreamPcmMixer.RATE, 1);
                } else {
                    CallRecorderEngine.onPlayed(block, BLOCK * 2, DualStreamPcmMixer.RATE, 1);
                }
                for (int i = 0; i < BLOCK; i++) {
                    if (block.getShort(i * 2) != sent[i]) {
                        changedBlocks[near ? 0 : 1]++;
                        break;
                    }
                }
                SystemClock.sleep(Math.max(0, start + (n + 1) * 10L - SystemClock.elapsedRealtime()));
            }
        }, near ? "check-near" : "check-far");
    }

    private static String inspect(File file, boolean stereo, long duration, int overruns, int[] changed) throws Exception {
        final MediaExtractor extractor = new MediaExtractor();
        extractor.setDataSource(file.getAbsolutePath());
        final MediaFormat format = extractor.getTrackFormat(0);
        extractor.selectTrack(0);
        final int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
        final short[] sound = decode(extractor, format);
        extractor.release();
        final int frames = sound.length / channels;
        final StringBuilder text = new StringBuilder();
        boolean good = Math.abs(duration - SECONDS * 1000L) < 200 && overruns == 0 && changed[0] == 0 && changed[1] == 0 && channels == (stereo ? 2 : 1);
        for (int c = 0; c < channels; c++) {
            final double a = level(sound, channels, c, NEAR_HZ), b = level(sound, channels, c, FAR_HZ), rest = level(sound, channels, c, QUIET_HZ);
            text.append(String.format(Locale.US, "\n%s: %d Hz %.3f, %d Hz %.3f, %d Hz %.4f", stereo ? c == 0 ? "left" : "right" : "mix", NEAR_HZ, a, FAR_HZ, b, QUIET_HZ, rest));
            good &= rest < 0.01 && (stereo ? (c == 0 ? a > 0.2 && b < 0.01 : b > 0.2 && a < 0.01) : a > 0.2 && b > 0.2);
        }
        return String.format(Locale.US, "%s %s %d ms, %d frames, %d bytes, overruns %d, altered blocks %d/%d%s",
            good ? "PASS" : "FAILED", stereo ? "stereo" : "mono", duration, frames, file.length(), overruns, changed[0], changed[1], text);
    }

    private static short[] decode(MediaExtractor extractor, MediaFormat format) throws Exception {
        final MediaCodec codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        short[] sound = new short[1 << 20];
        int count = 0;
        try {
            codec.configure(format, null, null, 0);
            codec.start();
            final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean fed = false;
            while ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) == 0) {
                final int input = fed ? -1 : codec.dequeueInputBuffer(5000);
                if (input >= 0) {
                    final int size = extractor.readSampleData(codec.getInputBuffer(input), 0);
                    fed = size < 0;
                    codec.queueInputBuffer(input, 0, Math.max(0, size), Math.max(0, extractor.getSampleTime()), fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    extractor.advance();
                }
                final int output = codec.dequeueOutputBuffer(info, 5000);
                if (output >= 0) {
                    final ShortBuffer pcm = codec.getOutputBuffer(output).order(ByteOrder.nativeOrder()).asShortBuffer();
                    final int size = info.size / 2;
                    if (count + size > sound.length) {
                        sound = Arrays.copyOf(sound, sound.length * 2);
                    }
                    pcm.get(sound, count, size);
                    count += size;
                    codec.releaseOutputBuffer(output, false);
                }
            }
        } finally {
            codec.release();
        }
        return Arrays.copyOf(sound, count);
    }

    /** Strength of one tone in the second half of the first four seconds, 1 being full scale. */
    private static double level(short[] sound, int channels, int channel, int hz) {
        final int from = DualStreamPcmMixer.RATE * 2, frames = Math.min(DualStreamPcmMixer.RATE * 2, sound.length / channels - from);
        final double turn = 2 * Math.PI * hz / DualStreamPcmMixer.RATE;
        double real = 0, imaginary = 0;
        for (int i = 0; i < frames; i++) {
            final double value = sound[(from + i) * channels + channel] / 32768.0;
            real += value * Math.cos(turn * i);
            imaginary += value * Math.sin(turn * i);
        }
        return 2 * Math.hypot(real, imaginary) / Math.max(1, frames);
    }
}
