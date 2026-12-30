package org.telegram.ui.Brinagram.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PagerScrubTest {

    private static final class Book implements PagerScrub.Pages {
        final List<String> events = new ArrayList<>();
        int current;

        Book(int current) {
            this.current = current;
        }

        @Override
        public int getCurrent() {
            return current;
        }

        @Override
        public void begin(int next, boolean forward) {
            events.add("begin " + next + (forward ? " forward" : " back"));
        }

        @Override
        public void progress(int next, float progress) {
            if (progress >= 1f) {
                current = next;
                events.add("open " + next);
            }
        }

        @Override
        public void cancel() {
            events.add("cancel");
        }
    }

    @Test
    public void carryingAcrossSeveralPagesOpensEachInTurn() {
        final Book book = new Book(0);
        final PagerScrub scrub = new PagerScrub(book);
        scrub.scrub(0.5f);
        scrub.scrub(2.25f);
        assertEquals(Arrays.asList("begin 1 forward", "open 1", "begin 2 forward", "open 2", "begin 3 forward"), book.events);
        assertEquals(2, book.current);
        assertTrue(scrub.isActive());
    }

    @Test
    public void turningBackDropsThePageThatHadStarted() {
        final Book book = new Book(1);
        final PagerScrub scrub = new PagerScrub(book);
        scrub.scrub(1.3f);
        scrub.scrub(0.8f);
        assertEquals(Arrays.asList("begin 2 forward", "cancel", "begin 0 back"), book.events);
        assertEquals(1, book.current);
    }

    @Test
    public void returningExactlyHomeLeavesNothingOpen() {
        final Book book = new Book(1);
        final PagerScrub scrub = new PagerScrub(book);
        scrub.scrub(1.4f);
        scrub.scrub(1f);
        assertEquals(Arrays.asList("begin 2 forward", "cancel"), book.events);
        assertFalse(scrub.isActive());
    }
}
