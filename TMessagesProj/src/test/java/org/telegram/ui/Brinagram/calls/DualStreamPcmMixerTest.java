package org.telegram.ui.Brinagram.calls;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DualStreamPcmMixerTest {

    private static final int RATE = DualStreamPcmMixer.RATE;

    private static short[] tone(int hz, int rate, int channels, int block) {
        final int frames = rate / 100;
        final short[] pcm = new short[frames * channels];
        for (int i = 0; i < frames; i++) {
            final short value = (short) (9000 * Math.sin(2 * Math.PI * hz * ((long) block * frames + i) / rate));
            Arrays.fill(pcm, i * channels, (i + 1) * channels, value);
        }
        return pcm;
    }

    private static double level(short[] sound, int channels, int channel, int hz) {
        final int from = RATE / 4, frames = RATE / 2;
        double real = 0, imaginary = 0;
        for (int i = 0; i < frames; i++) {
            final double value = sound[(from + i) * channels + channel] / 32768.0, turn = 2 * Math.PI * hz * i / RATE;
            real += value * Math.cos(turn);
            imaginary += value * Math.sin(turn);
        }
        return 2 * Math.hypot(real, imaginary) / frames;
    }

    private static short[] record(DualStreamPcmMixer mixer, int nearRate, int farRate, int farChannels) {
        final int frames = RATE / 50, channels = mixer.channels();
        final short[] sound = new short[RATE * channels], chunk = new short[frames * channels];
        for (int block = 0; block < 100; block++) {
            final short[] near = tone(440, nearRate, 1, block), far = tone(880, farRate, farChannels, block);
            assertTrue(mixer.offerNear(ShortBuffer.wrap(near), near.length, nearRate, 1));
            assertTrue(mixer.offerFar(ShortBuffer.wrap(far), far.length, farRate, farChannels));
            if (block % 2 == 1) {
                mixer.mix(chunk, frames);
                System.arraycopy(chunk, 0, sound, block / 2 * chunk.length, chunk.length);
            }
        }
        return sound;
    }

    @Test
    public void monoCarriesBothSides() {
        final DualStreamPcmMixer mixer = new DualStreamPcmMixer(false);
        final short[] sound = record(mixer, RATE, RATE, 1);
        assertEquals(9000 / 32768.0, level(sound, 1, 0, 440), 0.01);
        assertEquals(9000 / 32768.0, level(sound, 1, 0, 880), 0.01);
        assertEquals(0, level(sound, 1, 0, 1500), 0.002);
        assertEquals(0, mixer.overruns());
    }

    @Test
    public void stereoKeepsSidesApartWhateverTheirFormat() {
        final short[] sound = record(new DualStreamPcmMixer(true), 16000, RATE, 2);
        assertEquals(9000 / 32768.0, level(sound, 2, 0, 440), 0.01);
        assertEquals(0, level(sound, 2, 0, 880), 0.002);
        assertEquals(9000 / 32768.0, level(sound, 2, 1, 880), 0.01);
        assertEquals(0, level(sound, 2, 1, 440), 0.002);
    }

    @Test
    public void silentSideDoesNotStopTheOther() {
        final DualStreamPcmMixer mixer = new DualStreamPcmMixer(false);
        final short[] out = new short[480];
        mixer.mix(out, 480);
        assertArrayEquals(new short[480], out);
        final short[] near = tone(440, RATE, 1, 0);
        mixer.offerNear(ShortBuffer.wrap(near), near.length, RATE, 1);
        mixer.mix(out, 480);
        assertTrue(Arrays.stream(toInts(out)).max().getAsInt() > 8000);
    }

    @Test
    public void loudSidesNeverWrapAround() {
        float before = -2f;
        for (float value = -2f; value <= 2f; value += 0.01f) {
            final float soft = DualStreamPcmMixer.soften(value);
            assertTrue(Math.abs(soft) <= 1f && soft >= before);
            before = soft;
        }
        assertEquals(0.5f, DualStreamPcmMixer.soften(0.5f), 0f);
    }

    @Test
    public void fullRingSkipsTheFrameInsteadOfWaiting() {
        final PcmRing ring = new PcmRing(10);
        final short[] pcm = tone(440, RATE, 1, 0), out = new short[480];
        assertTrue(ring.write(ShortBuffer.wrap(pcm), 480, RATE, 1));
        assertTrue(ring.write(ShortBuffer.wrap(pcm), 480, RATE, 1));
        assertFalse(ring.write(ShortBuffer.wrap(pcm), 480, RATE, 1));
        assertEquals(1, ring.overruns());
        assertEquals(480, ring.read(out));
        assertArrayEquals(pcm, out);
        assertTrue(ring.write(ShortBuffer.wrap(pcm), 480, RATE, 1));
        assertEquals(480, ring.read(out));
        assertEquals(480, ring.read(out));
        assertArrayEquals(pcm, out);
        assertEquals(RATE, ring.rate);
        assertEquals(0, ring.read(out));
    }

    @Test
    public void framedHeaderCarriesItsSize() {
        final byte[] header = new byte[AacContainer.HEADER];
        AacContainer.header(header, 777, 2);
        assertEquals(777 + AacContainer.HEADER, (header[3] & 3) << 11 | (header[4] & 0xFF) << 3 | (header[5] & 0xFF) >> 5);
        assertEquals(2, (header[2] & 1) << 2 | (header[3] & 0xFF) >> 6);
    }

    @Test
    public void automaticRules() {
        assertFalse(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_OFF, false, true));
        assertTrue(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_ALL, true, false));
        assertTrue(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_UNKNOWN, false, false));
        assertFalse(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_UNKNOWN, true, true));
        assertTrue(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_SELECTED, true, true));
        assertFalse(CallRecordConfig.shouldRecord(CallRecordConfig.AUTO_SELECTED, true, false));
        assertEquals(Arrays.asList(5L, 7L), CallRecordConfig.parse("5,7,x,"));
    }

    @Test
    public void limitsRemoveOldestFirst() {
        final long day = 86_400_000L, now = 100 * day;
        final List<CallRecording> all = new ArrayList<>();
        for (int age : new int[] {1, 10, 40}) {
            final CallRecording recording = new CallRecording(now - age * day, 1, 2, age, "", true);
            recording.bytes = 300L * 1024 * 1024;
            all.add(recording);
        }
        assertEquals(0, CallRecordingStore.expired(all, now, 0, 0).size());
        assertEquals(all.subList(2, 3), CallRecordingStore.expired(all, now, 30, 0));
        assertEquals(all.subList(1, 3), CallRecordingStore.expired(all, now, 0, 500));
    }

    private static int[] toInts(short[] values) {
        final int[] ints = new int[values.length];
        for (int i = 0; i < ints.length; i++) {
            ints[i] = values[i];
        }
        return ints;
    }
}
