package org.telegram.ui.Brinagram.calls;

import java.nio.ShortBuffer;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** One writer, one reader. The writer is an audio thread, so it never waits: a frame that does not fit is counted and skipped. */
final class PcmRing {

    static final int RATE_UNIT = 25;

    private static final int HEADER = 3;

    private final short[] data;
    private final int mask;
    private final AtomicLong head = new AtomicLong(), tail = new AtomicLong();
    private final AtomicInteger overruns = new AtomicInteger();

    int rate, channels;

    PcmRing(int powerOfTwo) {
        data = new short[1 << powerOfTwo];
        mask = data.length - 1;
    }

    boolean write(ShortBuffer source, int samples, int rate, int channels) {
        final long at = tail.get();
        if (samples <= 0 || samples > Short.MAX_VALUE || data.length - (at - head.get()) < samples + HEADER) {
            overruns.incrementAndGet();
            return false;
        }
        data[(int) at & mask] = (short) samples;
        data[(int) (at + 1) & mask] = (short) (rate / RATE_UNIT);
        data[(int) (at + 2) & mask] = (short) channels;
        final int from = (int) (at + HEADER) & mask;
        final int first = Math.min(samples, data.length - from);
        source.get(data, from, first);
        if (first < samples) {
            source.get(data, 0, samples - first);
        }
        tail.lazySet(at + HEADER + samples);
        return true;
    }

    /** Copies the next frame and leaves its format in {@link #rate} and {@link #channels}. Returns 0 when empty. */
    int read(short[] out) {
        final long at = head.get();
        if (at == tail.get()) {
            return 0;
        }
        final int samples = data[(int) at & mask];
        rate = data[(int) (at + 1) & mask] * RATE_UNIT;
        channels = data[(int) (at + 2) & mask];
        final int from = (int) (at + HEADER) & mask;
        final int first = Math.min(samples, data.length - from);
        System.arraycopy(data, from, out, 0, first);
        System.arraycopy(data, 0, out, first, samples - first);
        head.lazySet(at + HEADER + samples);
        return samples;
    }

    int overruns() {
        return overruns.get();
    }
}
