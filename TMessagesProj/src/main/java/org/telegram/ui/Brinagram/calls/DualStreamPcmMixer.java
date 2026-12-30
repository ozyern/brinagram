package org.telegram.ui.Brinagram.calls;

import java.nio.ShortBuffer;

/** Joins both sides of a call on one 48 kHz timeline, whatever rate and channel count each side arrives in. */
final class DualStreamPcmMixer {

    static final int RATE = 48000;

    private static final int RING_POWER = 18;
    private static final int MOST_WAITING = RATE / 4, KEPT_WAITING = RATE * 60 / 1000;
    private static final float KNEE = 0.8f;

    private final Lane near = new Lane(), far = new Lane();
    private final boolean stereo;

    DualStreamPcmMixer(boolean stereo) {
        this.stereo = stereo;
    }

    int channels() {
        return stereo ? 2 : 1;
    }

    boolean offerNear(ShortBuffer pcm, int samples, int rate, int channels) {
        return near.ring.write(pcm, samples, rate, channels);
    }

    boolean offerFar(ShortBuffer pcm, int samples, int rate, int channels) {
        return far.ring.write(pcm, samples, rate, channels);
    }

    int overruns() {
        return near.ring.overruns() + far.ring.overruns();
    }

    /** Fills {@code out} with exactly {@code frames} frames. A side with nothing to say contributes silence. */
    void mix(short[] out, int frames) {
        near.pull();
        far.pull();
        for (int i = 0; i < frames; i++) {
            final float a = near.next(), b = far.next();
            if (stereo) {
                out[i * 2] = toPcm(a);
                out[i * 2 + 1] = toPcm(b);
            } else {
                out[i] = toPcm(soften(a + b));
            }
        }
        near.trim();
        far.trim();
    }

    static float soften(float value) {
        final float size = Math.abs(value);
        if (size <= KNEE) {
            return value;
        }
        final float bent = KNEE + (1f - KNEE) * (float) Math.tanh((size - KNEE) / (1f - KNEE));
        return value < 0 ? -bent : bent;
    }

    private static short toPcm(float value) {
        return (short) Math.round(value * Short.MAX_VALUE);
    }

    private static final class Lane {
        final PcmRing ring = new PcmRing(RING_POWER);
        private final short[] frame = new short[Short.MAX_VALUE];
        private final float[] waiting = new float[1 << RING_POWER];
        private int from, count;
        private float previous;
        private double phase;

        void pull() {
            int samples;
            while ((samples = ring.read(frame)) > 0) {
                append(samples / Math.max(1, ring.channels), Math.max(1, ring.channels), Math.max(1, ring.rate));
            }
        }

        private void append(int frames, int channels, int rate) {
            final double step = (double) rate / RATE;
            for (int i = 0; i < frames; i++) {
                float sum = 0;
                for (int c = 0; c < channels; c++) {
                    sum += frame[i * channels + c];
                }
                final float value = sum / channels / 32768f;
                while (phase < 1) {
                    push((float) (previous + (value - previous) * phase));
                    phase += step;
                }
                phase -= 1;
                previous = value;
            }
        }

        private void push(float value) {
            if (count < waiting.length) {
                waiting[(from + count++) & (waiting.length - 1)] = value;
            }
        }

        float next() {
            if (count == 0) {
                return 0f;
            }
            final float value = waiting[from];
            from = (from + 1) & (waiting.length - 1);
            count--;
            return value;
        }

        /** Two sound devices never tick alike; without a limit the slower reader would fall behind the other side of the call. */
        void trim() {
            if (count > MOST_WAITING) {
                from = (from + count - KEPT_WAITING) & (waiting.length - 1);
                count = KEPT_WAITING;
            }
        }
    }
}
