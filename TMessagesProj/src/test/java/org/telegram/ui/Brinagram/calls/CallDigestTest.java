package org.telegram.ui.Brinagram.calls;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.ShortBuffer;
import java.util.Arrays;
import java.util.List;

public class CallDigestTest {

    @Test
    public void keepsTheRecurringTopicInSpokenOrder() {
        final List<String> points = CallDigest.keyPoints("Hello there. The budget review moved to Friday. It rained a bit. Please send the budget before the review.", 2);
        assertEquals(Arrays.asList("The budget review moved to Friday.", "Please send the budget before the review."), points);
    }

    @Test
    public void emptyTextHasNoPoints() {
        assertTrue(CallDigest.keyPoints("", 4).isEmpty());
    }

    @Test
    public void unpunctuatedSpeechIsCutIntoParts() {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < 90; i++) {
            text.append("word").append(i).append(' ');
        }
        final List<String> parts = CallDigest.sentences(text.toString());
        assertEquals(5, parts.size());
        assertTrue(parts.get(4).endsWith("word89"));
    }

    @Test
    public void downmixKeepsLengthAndLevelAcrossBlocks() {
        final SpeechDownmix downmix = new SpeechDownmix(16_000);
        final short[] stereo = new short[2 * 441];
        for (int i = 0; i < stereo.length; i += 2) {
            stereo[i] = 1000;
            stereo[i + 1] = 3000;
        }
        int total = 0;
        for (int block = 0; block < 100; block++) {
            for (short sample : downmix.next(ShortBuffer.wrap(stereo), 2, 44_100)) {
                assertEquals(2000, sample);
                total++;
            }
        }
        assertEquals(16_000, total, 1);
    }
}
