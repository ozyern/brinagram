package org.telegram.ui.Brinagram.camera;

import androidx.annotation.RequiresApi;
import android.media.ImageWriter;
import android.media.ImageReader;
import android.media.Image;
import android.hardware.HardwareBuffer;
import android.graphics.ImageFormat;
import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Surface;

import androidx.annotation.NonNull;

import org.telegram.messenger.FileLog;

import java.io.File;
import java.nio.ByteBuffer;

/** Writes camera frames and the microphone into one mp4. The input surface exists before the recording starts, so the session never has to be rebuilt for it. */
final class CameraRecorder {

    interface Done {
        void run(File file, long durationMs);
    }

    private static final int RATE = 48000;

    private final HandlerThread thread = new HandlerThread("camera-encode");
    private final Handler handler;
    private final CameraCapabilityProvider.VideoMode mode;
    private final MediaCodec video;
    private final int audioBitrate;
    final Surface surface;
    private final Surface input;
    private ImageReader fromCamera;
    private ImageWriter toEncoder;
    private long nextFrameNs = Long.MIN_VALUE;

    private final Object lock = new Object();
    private MediaMuxer muxer;
    private File file;
    private int videoTrack = -1, audioTrack = -1;
    private boolean muxing, sound, paused, awaitingKey, started, released;
    private MediaFormat videoFormat, audioFormat;
    private long firstUs = -1, cutUs, lastVideoUs = -1, lastAudioUs = -1, clockShiftUs;
    private boolean clockKnown;
    private volatile boolean listening, stopping;
    private Thread audioThread;
    private Done done;

    CameraRecorder(CameraCapabilityProvider.VideoMode mode, boolean wantHevc, int audioBitrate) throws Exception {
        this.mode = mode;
        this.audioBitrate = audioBitrate;
        thread.start();
        handler = new Handler(thread.getLooper());
        final boolean avc = CameraCapabilityProvider.encodes(MediaFormat.MIMETYPE_VIDEO_AVC, mode.width, mode.height, mode.fps);
        final boolean hevc = (wantHevc || !avc) && CameraCapabilityProvider.encodes(MediaFormat.MIMETYPE_VIDEO_HEVC, mode.width, mode.height, mode.fps);
        final String type = hevc ? MediaFormat.MIMETYPE_VIDEO_HEVC : MediaFormat.MIMETYPE_VIDEO_AVC;
        final MediaFormat format = MediaFormat.createVideoFormat(type, mode.width, mode.height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE, mode.bitrate(hevc));
        format.setInteger(MediaFormat.KEY_FRAME_RATE, mode.fps);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        format.setInteger(MediaFormat.KEY_PRIORITY, 0);
        format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709);
        format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED);
        format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
        video = MediaCodec.createEncoderByType(type);
        try {
            video.setCallback(new MediaCodec.Callback() {
                @Override
                public void onInputBufferAvailable(@NonNull MediaCodec codec, int index) {}

                @Override
                public void onOutputBufferAvailable(@NonNull MediaCodec codec, int index, @NonNull MediaCodec.BufferInfo info) {
                    onVideo(codec, index, info);
                }

                @Override
                public void onError(@NonNull MediaCodec codec, @NonNull MediaCodec.CodecException e) {
                    FileLog.e(e);
                    finish();
                }

                @Override
                public void onOutputFormatChanged(@NonNull MediaCodec codec, @NonNull MediaFormat format) {
                    synchronized (lock) {
                        videoFormat = format;
                        startMuxer();
                    }
                }
            }, handler);
            video.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            input = video.createInputSurface();
            surface = mode.captureFps > mode.fps && Build.VERSION.SDK_INT >= 29 ? thin() : input;
        } catch (Exception e) {
            video.release();
            thread.quitSafely();
            throw e;
        }
    }

    /** Hands every second buffer of a high speed session on to the encoder, untouched. Encoders may ignore a frame rate limit of their own. */
    @RequiresApi(29)
    private Surface thin() {
        fromCamera = ImageReader.newInstance(mode.width, mode.height, ImageFormat.PRIVATE, 12, HardwareBuffer.USAGE_VIDEO_ENCODE);
        toEncoder = ImageWriter.newInstance(input, 6, ImageFormat.PRIVATE);
        final long step = 1_000_000_000L / mode.fps, slack = step / 4;
        fromCamera.setOnImageAvailableListener(reader -> {
            Image image = null;
            try {
                while ((image = reader.acquireNextImage()) != null) {
                    final long time = image.getTimestamp();
                    if (stopping || time < nextFrameNs - slack) {
                        image.close();
                        continue;
                    }
                    nextFrameNs = nextFrameNs == Long.MIN_VALUE || time > nextFrameNs + step ? time + step : nextFrameNs + step;
                    toEncoder.queueInputImage(image);
                }
            } catch (IllegalStateException e) {
                if (image != null) {
                    image.close();
                }
                FileLog.e(e);
            }
        }, handler);
        return fromCamera.getSurface();
    }

    boolean isStarted() {
        return started;
    }

    void start(File file, int orientation, boolean sound) throws Exception {
        this.file = file;
        this.sound = sound;
        muxer = new MediaMuxer(file.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        muxer.setOrientationHint(orientation);
        video.start();
        started = true;
        if (sound) {
            listening = true;
            audioThread = new Thread(this::recordSound, "camera-sound");
            audioThread.start();
        }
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
        final Bundle sync = new Bundle();
        sync.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
        video.setParameters(sync);
    }

    void stop(Done done) {
        if (released) {
            done.run(null, 0);
            return;
        }
        this.done = done;
        listening = false;
        stopping = true;
        try {
            video.signalEndOfInputStream();
        } catch (Exception e) {
            FileLog.e(e);
            handler.post(this::finish);
        }
        handler.postDelayed(this::finish, 1500);
    }

    void release() {
        if (!started) {
            handler.post(this::finish);
        }
    }

    private void onVideo(MediaCodec codec, int index, MediaCodec.BufferInfo info) {
        try {
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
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
            final Bundle sync = new Bundle();
            sync.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
            video.setParameters(sync);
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
        try {
            video.release();
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (toEncoder != null) {
            toEncoder.close();
            fromCamera.close();
        }
        surface.release();
        input.release();
        if (!whole && file != null) {
            file.delete();
        }
        if (done != null) {
            done.run(whole ? file : null, lastVideoUs / 1000);
        }
        thread.quitSafely();
    }
}
