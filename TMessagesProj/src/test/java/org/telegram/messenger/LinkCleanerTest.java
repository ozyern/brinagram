package org.telegram.messenger;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LinkCleanerTest {

    @Test
    public void removesCampaignParametersAndKeepsTheRest() {
        assertEquals("https://example.com/a?id=5&x=%20y#top", LinkCleaner.clean("https://example.com/a?utm_source=tg&id=5&fbclid=abc&x=%20y#top"));
    }

    @Test
    public void dropsTheQuestionMarkWhenNothingIsLeft() {
        assertEquals("https://youtu.be/dQw4", LinkCleaner.clean("https://youtu.be/dQw4?si=token"));
        assertEquals("https://www.instagram.com/p/x/", LinkCleaner.clean("https://www.instagram.com/p/x/?igshid=1"));
    }

    @Test
    public void keepsMeaningfulParametersOnOtherSites() {
        assertEquals("https://shop.example/?si=1&s=2&t=3", LinkCleaner.clean("https://shop.example/?si=1&s=2&t=3"));
        assertEquals("https://notx.com/?s=2", LinkCleaner.clean("https://notx.com/?s=2"));
        assertEquals("https://www.youtube.com/watch?v=abc&t=42", LinkCleaner.clean("https://www.youtube.com/watch?v=abc&t=42&feature=shared"));
    }

    @Test
    public void leavesFragmentsAndPlainLinksAlone() {
        assertEquals("https://a.b/#x?utm_source=1", LinkCleaner.clean("https://a.b/#x?utm_source=1"));
        assertEquals("https://a.b/c", LinkCleaner.clean("https://a.b/c"));
    }

    @Test
    public void cleansLinksInsideText() {
        assertEquals("see https://a.b/c and https://d.e/?q=1 ok", LinkCleaner.cleanAll("see https://a.b/c?utm_medium=x and https://d.e/?q=1&gclid=2 ok"));
    }
}
