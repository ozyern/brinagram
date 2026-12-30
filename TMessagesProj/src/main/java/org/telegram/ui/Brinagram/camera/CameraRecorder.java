package org.telegram.ui.Brinagram.camera;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Surface;

import androidx.annotation.NonNull;

import org.telegram.messenger.FileLog;

import java.io.File;
import java.nio.ByteBuffer;

/**
 * Writes camera frames and the microphone into one mp4.
 * Some video chips start up accepting every frame and returning nothing. So the encoder is fed as soon as the camera opens, long before
 * a recording is asked for, and is replaced until real pictures come out of it. After that it idles, ready to start at once.
 */
final class CameraRecorder {

    interface Done {
        void run(File file, long durationMs);
    }

    /** Told where frames should go now, or null while none are needed. Called on the encoder's thread. */
    interface Host {
        void onEncoder(Surface surface);
    }

    private static final int RATE = 48000, HARDWARE_TRIES = 4, MOST_TRIES = 8;
    private static final long PROOF_MS = 500;

    private final HandlerThread thread = new HandlerThread("camera-encode");
    private final Handler handler;
    private final CameraCapabilityProvider.VideoMode mode;
    private final boolean hevc;
    private final int audioBitrate;
    private final Host host;
    private MediaCodec video;
    private Surface surface;
    private int tries;
    private boolean proven;

    private final Object lock = new Object();
    private MediaMuxer muxer;
    private File file;
    private int videoTrack = -1, audioTrack = -1;
    private boolean muxing, sound, paused, awaitingKey, started, released;
    private MediaFormat videoFormat, audioFormat;
    private long firstUs = -1, cutUs, lastVideoUs = -1, lastAudioUs = -1, clockShiftUs;
    private boolean clockKnown;
    private volatile boolean listening;
    private Thread audioThread;
    private Done done;

    CameraRecorder(CameraCapabilityProvider.VideoMode mode, boolean wantHevc, int audioBitrate, Host host) {
        this.mode = mode;
        this.audioBitrate = audioBitrate;
        this.host = host;
        final boolean avc = CameraCapabilityProvider.encodes(MediaFormat.MIMETYPE_VIDEO_AVC, mode.width, mode.height, mode.fps);
        hevc = (wantHevc || !avc) && CameraCapabilityProvider.encodes(MediaFormat.MIMETYPE_VIDEO_HEVC, mode.width, mode.height, mode.fps);
        thread.start();
        handler = new Handler(thread.getLooper());
        handler.post(this::open);
    }

    private void open() {
        if (released) {
            return;
        }
        proven = false;
        final String software = tries < HARDWARE_TRIES ? null : CameraCapabilityProvider.softwareEncoder(MediaFormat.MIMETYPE_VIDEO_AVC, mode.width, mode.height, mode.fps);
        try {
            final String type = hevc && software == null ? MediaFormat.MIMETYPE_VIDEO_HEVC : MediaFormat.MIMETYPE_VIDEO_AVC;
            video = software != null ? MediaCodec.createByCodecName(software) : MediaCodec.createEncoderByType(type);
            video.setCallback(output, handler);
            video.configure(format(type), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            surface = video.createInputSurface();
            video.start();
        } catch (Exception e) {
            FileLog.e(e);
            replace();
            return;
        }
        host.onEncoder(surface);
    }

    private MediaFormat format(String type) {
        final MediaFormat format = MediaFormat.createVideoFormat(type, mode.width, mode.height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE, mode.bitrate(MediaFormat.MIMETYPE_VIDEO_HEVC.equals(type)));
        format.setInteger(MediaFormat.KEY_FRAME_RATE, mode.fps);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        format.setInteger(MediaFormat.KEY_PRIORITY, 0);
        format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709);
        format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED);
        format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
        return format;
    }

    /** The first frame has gone into the encoder, so an answer is due. */
    void onFed() {
        handler.removeCallbacks(doubt);
        handler.postDelayed(doubt, PROOF_MS);
    }

    private final Runnable doubt = () -> {
        if (!proven) {
            replace();
        }
    };

    private void replace() {
        handler.removeCallbacks(doubt);
        host.onEncoder(null);
        dropEncoder();
        synchronized (lock) {
            videoFormat = null;
        }
        if (++tries < MOST_TRIES) {
            FileLog.d("camera encoder replaced, try " + tries);
            handler.post(this::open);
        } else if (started) {
            finish();
        }
    }

    private void dropEncoder() {
        if (video != null) {
            try {
                video.release();
            } catch (Exception e) {
                FileLog.e(e);
            }
            video = null;
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }

    private final MediaCodec.Callback output = new MediaCodec.Callback() {
        @Override
        public void onInputBufferAvailable(@NonNull MediaCodec codec, int index) {}

        @Override
        public void onOutputBufferAvailable(@NonNull MediaCodec codec, int index, @NonNull MediaCodec.BufferInfo info) {
            if (codec == video) {
                onVideo(codec, index, info);
            }
        }

        @Override
        public void onError(@NonNull MediaCodec codec, @NonNull MediaCodec.CodecException e) {
            if (codec != video) {
                return;
            }
            FileLog.e(e);
            if (muxing || done != null) {
                finish();
            } else {
                replace();
            }
        }

        @Override
        public void onOutputFormatChanged(@NonNull MediaCodec codec, @NonNull MediaFormat format) {
            if (codec == video) {
                synchronized (lock) {
                    videoFormat = format;
                }
            }
        }
    };

    void start(File file, int orientation, boolean sound) throws Exception {
        synchronized (lock) {
            this.file = file;
            this.sound = sound;
            muxer = new MediaMuxer(file.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            muxer.setOrientationHint(orientation);
            started = true;
        }
        if (sound) {
            listening = true;
            audioThread = new Thread(this::recordSound, "camera-sound");
            audioThread.start();
        }
        handler.post(() -> {
            if (tries >= MOST_TRIES) {
                finish();
            } else if (proven) {
                synchronized (lock) {
                    startMuxer();
                }
                host.onEncoder(surface);
            }
        });
    }

    void pause() {
        synchronized (lock) {
            paused = true;
        }
    }

    void resume() {
        synchronized (lock) {
            paused = false;
            awaitingKey = true;
        }
        handler.post(this::askForKey);
    }

    private void askForKey() {
        if (video != null) {
            final Bundle sync = new Bundle();
            sync.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
            video.setParameters(sync);
        }
    }

    void stop(Done done) {
        listening = false;
        handler.post(() -> {
            this.done = done;
            if (released) {
                done.run(null, 0);
                return;
            }
            try {
                video.signalEndOfInputStream();
                handler.postDelayed(this::finish, 1500);
            } catch (Exception e) {
                FileLog.e(e);
                finish();
            }
        });
    }

    void release() {
        if (!started) {
            handler.post(this::finish);
        }
    }

    private void onVideo(MediaCodec codec, int index, MediaCodec.BufferInfo info) {
        try {
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                if (!proven) {
                    proven = true;
                    handler.removeCallbacks(doubt);
                    if (started) {
                        synchronized (lock) {
                            startMuxer();
                        }
                    } else {
                        host.onEncoder(null);
                    }
                }
                final long time = info.presentationTimeUs + clockShift(info.presentationTimeUs);
                synchronized (lock) {
                    writeVideo(codec.getOutputBuffer(index), info, time);
                }
            }
            codec.releaseOutputBuffer(index, false);
        } catch (IllegalStateException e) {
            FileLog.e(e);
        }
        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            finish();
        }
    }

    private void writeVideo(ByteBuffer data, MediaCodec.BufferInfo info, long time) {
        if (!muxing || paused) {
            return;
        }
        final boolean key = (info.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0;
        if (firstUs < 0) {
            if (!key) {
                return;
            }
            firstUs = time;
        } else if (awaitingKey) {
            if (!key) {
                return;
            }
            cutUs = time - firstUs - lastVideoUs - 1_000_000L / mode.fps;
            awaitingKey = false;
        }
        info.presentationTimeUs = Math.max(lastVideoUs + 1, time - firstUs - cutUs);
        lastVideoUs = info.presentationTimeUs;
        muxer.writeSampleData(videoTrack, data, info);
    }

    /** Frames are stamped with either of the two system clocks, depending on the sensor. Sound uses the monotonic one. */
    private long clockShift(long us) {
        if (!clockKnown) {
            clockKnown = true;
            final long mono = System.nanoTime() / 1000, boot = SystemClock.elapsedRealtimeNanos() / 1000;
            clockShiftUs = Math.abs(us - boot) < Math.abs(us - mono) ? mono - boot : 0;
        }
        return clockShiftUs;
    }

    private void startMuxer() {
        if (muxing || muxer == null || videoFormat == null || sound && audioFormat == null) {
            return;
        }
        videoTrack = muxer.addTrack(videoFormat);
        if (sound) {
            audioTrack = muxer.addTrack(audioFormat);
        }
        muxer.start();
        muxing = true;
        if (firstUs < 0) {
            askForKey();
        }
    }

    @SuppressLint("MissingPermission")
    private void recordSound() {
        AudioRecord record = null;
        MediaCodec codec = null;
        try {
            final int size = Math.max(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE / 5 * 2);
            record = new AudioRecord(MediaRecorder.AudioSource.CAMCORDER, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
            final MediaFormat format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 1);
            format.setInteger(MediaFormat.KEY_BIT_RATE, audioBitrate);
            format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            record.startRecording();
            final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (listening) {
                final int in = codec.dequeueInputBuffer(10_000);
                if (in >= 0) {
                    final ByteBuffer buffer = codec.getInputBuffer(in);
                    buffer.clear();
                    final int read = record.read(buffer, Math.min(buffer.remaining(), 2048));
                    codec.queueInputBuffer(in, 0, Math.max(0, read), System.nanoTime() / 1000 - Math.max(0, read) / 2 * 1_000_000L / RATE, 0);
                }
                drainSound(codec, info);
            }
        } catch (Exception e) {
            FileLog.e(e);
            synchronized (lock) {
                if (audioFormat == null) {
                    sound = false;
                    startMuxer();
                }
            }
        } finally {
            if (codec != null) {
                codec.release();
            }
            if (record != null) {
                record.release();
            }
        }
    }

    private void drainSound(MediaCodec codec, MediaCodec.BufferInfo info) {
        int out;
        while ((out = codec.dequeueOutputBuffer(info, 0)) != MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized (lock) {
                    audioFormat = codec.getOutputFormat();
                    startMuxer();
                }
            } else if (out >= 0) {
                synchronized (lock) {
                    final long time = info.presentationTimeUs - firstUs - cutUs;
                    if (muxing && !paused && !awaitingKey && firstUs >= 0 && time > lastAudioUs && info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        info.presentationTimeUs = lastAudioUs = time;
                        muxer.writeSampleData(audioTrack, codec.getOutputBuffer(out), info);
                    }
                }
                codec.releaseOutputBuffer(out, false);
            }
        }
    }

    private void finish() {
        if (released) {
            return;
        }
        released = true;
        handler.removeCallbacksAndMessages(null);
        listening = false;
        try {
            if (audioThread != null) {
                audioThread.join(500);
            }
        } catch (InterruptedException ignore) {
        }
        boolean whole = false;
        synchronized (lock) {
            if (muxer != null) {
                try {
                    if (muxing) {
                        muxing = false;
                        muxer.stop();
                        whole = lastVideoUs > 0;
                    }
                    muxer.release();
                } catch (Exception e) {
                    FileLog.e(e);
                    whole = false;
                }
                muxer = null;
            }
        }
        dropEncoder();
        if (!whole && file != null) {
            file.delete();
        }
        if (done != null) {
            done.run(whole ? file : null, lastVideoUs / 1000);
            thread.quitSafely();
        } else if (!started) {
            thread.quitSafely();
        } else {
            host.onEncoder(null);
        }
    }
}
