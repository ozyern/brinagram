package org.telegram.ui.Brinagram.calls;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.os.Process;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import org.telegram.messenger.FileLog;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Writes both sides of a call to a file. Only listens: nothing here can reach the microphone path or the speaker. */
public final class CallRecorderEngine {

    interface Done {
        void onSaved(long durationMs);
    }

    private static final int CADENCE_MS = 20;
    private static final int CUSHION_MS = 60;
    private static final int CHUNK = DualStreamPcmMixer.RATE * CADENCE_MS / 1000;

    private static volatile @Nullable CallRecorderEngine active;

    private final File framed, target;
    private final int bitrate;
    private final Done done;
    private final DualStreamPcmMixer mixer;
    private final Tap near = new Tap(), far = new Tap();
    private final long startedAt = SystemClock.elapsedRealtime();
    private volatile long stoppedAt;

    CallRecorderEngine(File framed, File target, boolean stereo, int bitrate, Done done) {
        this.framed = framed;
        this.target = target;
        this.bitrate = bitrate;
        this.done = done;
        mixer = new DualStreamPcmMixer(stereo);
    }

    /** Runs on the capture thread for every 10 ms block. */
    public static void onCaptured(ByteBuffer pcm, int bytes, int rate, int channels) {
        final CallRecorderEngine engine = active;
        if (engine != null) {
            engine.offerNear(pcm, bytes, rate, channels);
        }
    }

    /** Runs on the playout thread for every 10 ms block. */
    public static void onPlayed(ByteBuffer pcm, int bytes, int rate, int channels) {
        final CallRecorderEngine engine = active;
        if (engine != null) {
            engine.offerFar(pcm, bytes, rate, channels);
        }
    }

    void offerNear(ByteBuffer pcm, int bytes, int rate, int channels) {
        mixer.offerNear(near.of(pcm, bytes), bytes / 2, rate, channels);
    }

    void offerFar(ByteBuffer pcm, int bytes, int rate, int channels) {
        mixer.offerFar(far.of(pcm, bytes), bytes / 2, rate, channels);
    }

    void start(boolean attach) {
        if (attach) {
            active = this;
        }
        new Thread(this::run, "call-recorder").start();
    }

    void stop() {
        if (active == this) {
            active = null;
        }
        if (stoppedAt == 0) {
            stoppedAt = SystemClock.elapsedRealtime();
        }
    }

    long elapsedMs() {
        return (stoppedAt == 0 ? SystemClock.elapsedRealtime() : stoppedAt) - startedAt;
    }

    int overruns() {
        return mixer.overruns();
    }

    private void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        long duration = 0;
        try {
            encode();
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            duration = AacContainer.toM4a(framed, target);
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (duration > 0) {
            framed.delete();
        }
        done.onSaved(duration);
    }

    private void encode() throws IOException {
        final int channels = mixer.channels();
        final MediaFormat format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, DualStreamPcmMixer.RATE, channels);
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        format.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK * channels * 2);
        final MediaCodec codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(framed), 1 << 14)) {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            final Sink sink = new Sink(codec, out, channels);
            final short[] chunk = new short[CHUNK * channels];
            long written = 0;
            while (true) {
                final long end = stoppedAt;
                final long due = (end == 0 ? elapsedMs() - CUSHION_MS : end - startedAt) * DualStreamPcmMixer.RATE / 1000;
                while (written + CHUNK <= due) {
                    mixer.mix(chunk, CHUNK);
                    sink.feed(chunk, written, false);
                    written += CHUNK;
                }
                if (end != 0) {
                    break;
                }
                SystemClock.sleep(CADENCE_MS);
            }
            mixer.mix(chunk, CHUNK);
            sink.feed(chunk, written, true);
        } finally {
            codec.release();
        }
    }

    private static final class Sink {
        private static final long WAIT_US = 10_000;

        private final MediaCodec codec;
        private final OutputStream out;
        private final int channels;
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        private final byte[] header = new byte[AacContainer.HEADER];
        private byte[] frame = new byte[2048];

        Sink(MediaCodec codec, OutputStream out, int channels) {
            this.codec = codec;
            this.out = out;
            this.channels = channels;
        }

        void feed(short[] pcm, long frames, boolean last) throws IOException {
            int input;
            while ((input = codec.dequeueInputBuffer(WAIT_US)) < 0) {
                drain(false);
            }
            final ByteBuffer buffer = codec.getInputBuffer(input);
            buffer.clear();
            buffer.order(ByteOrder.nativeOrder()).asShortBuffer().put(pcm);
            codec.queueInputBuffer(input, 0, pcm.length * 2, frames * 1_000_000L / DualStreamPcmMixer.RATE, last ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
            drain(last);
        }

        private void drain(boolean untilEnd) throws IOException {
            while (true) {
                final int output = codec.dequeueOutputBuffer(info, untilEnd ? WAIT_US : 0);
                if (output == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (untilEnd) {
                        continue;
                    }
                    return;
                }
                if (output < 0) {
                    continue;
                }
                if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    write(codec.getOutputBuffer(output));
                }
                codec.releaseOutputBuffer(output, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    return;
                }
            }
        }

        private void write(ByteBuffer encoded) throws IOException {
            if (frame.length < info.size) {
                frame = new byte[info.size];
            }
            encoded.position(info.offset);
            encoded.get(frame, 0, info.size);
            AacContainer.header(header, info.size, channels);
            out.write(header);
            out.write(frame, 0, info.size);
        }
    }

    /** The audio threads reuse one direct buffer, so its view is made once and only rewound afterwards. */
    private static final class Tap {
        private ByteBuffer source;
        private ShortBuffer view;

        ShortBuffer of(ByteBuffer pcm, int bytes) {
            if (source != pcm) {
                source = pcm;
                final ByteBuffer whole = pcm.duplicate();
                whole.clear();
                view = whole.order(ByteOrder.nativeOrder()).asShortBuffer();
            }
            view.position(0);
            return view;
        }
    }
}
