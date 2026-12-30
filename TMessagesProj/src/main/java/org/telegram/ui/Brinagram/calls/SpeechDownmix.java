package org.telegram.ui.Brinagram.calls;

import java.nio.ShortBuffer;
import java.util.Arrays;

/** Averages any number of channels at any higher rate down to one channel at the rate a recognizer wants. Keeps its place between blocks. */
final class SpeechDownmix {

    private final int target;
    private long sum;
    private int count, phase;

    SpeechDownmix(int target) {
        this.target = target;
    }

    short[] next(ShortBuffer samples, int channels, int rate) {
        final int frames = samples.remaining() / channels;
        final short[] out = new short[(int) ((long) (frames + 1) * Math.max(target, 1) / rate) + 2];
        int written = 0;
        for (int frame = 0; frame < frames; frame++) {
            int mixed = 0;
            for (int channel = 0; channel < channels; channel++) {
                mixed += samples.get();
            }
            sum += mixed / channels;
            count++;
            phase += target;
            if (phase >= rate) {
                phase -= rate;
                out[written++] = (short) (sum / count);
                sum = 0;
                count = 0;
            }
        }
        return Arrays.copyOf(out, written);
    }
}
