package org.telegram.ui.Components.glass;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/**
 * The launch film, all of it on one grid of dots: the mark comes on from its middle like a string of lights, one
 * fine snowflake grows out behind it, and a little snow falls around the two. A frame is a pure function of time.
 * Ported from Exhale's DotFilm (GPL-3.0).
 */
final class DotFilm {

    /** Everything has come on, in seconds. */
    static final float SETTLED = 1.25f;
    /** The velvet, what it is lit to behind the mark, and what it falls to at the corners. */
    static final int GROUND = 0x21050C, GLOW = 0x4E0E1B, EDGE = 0x160408;

    private static final float ACROSS = 106f, TALL = 142f;
    private static final int MARK_TALL = 43;
    /** How much of its place the mark has to cover for a dot to be there. */
    private static final float INKED = 0.42f;
    /** Dots left bare round the mark, and how far out the snowflake begins. */
    private static final int CLEAR = 3;
    private static final float INSIDE = 25.5f;
    /** How far from the middle the snow begins to show, and how many places there are to a flake of it. */
    private static final float QUIET = 46f, SNOW_ROOM = 210f;

    private static final class Dot {
        final int x, y, color;
        final float size, strength, from, far;

        Dot(int x, int y, int color, float size, float strength, float from) {
            this.x = x;
            this.y = y;
            this.color = color;
            this.size = size;
            this.strength = strength;
            this.from = from;
            this.far = (float) Math.hypot(x, y);
        }
    }

    /** One flake of snow, which stays in its column. */
    private static final class Snow {
        int x;
        float start, speed, size, strength;
    }

    private final int wide;
    private final List<Dot> dots;
    private final List<Snow> snow = new ArrayList<>();
    private int pitch, across, up;

    float atX, atY, atRadius;
    int atColor;

    /** @param pixels the mark, not premultiplied, in rows {@code wide} long */
    DotFilm(int[] pixels, int wide) {
        this.wide = wide;
        dots = mark(pixels);
        final HashSet<Integer> bare = new HashSet<>();
        for (Dot dot : dots) {
            for (int a = -CLEAR; a <= CLEAR; a++) {
                for (int b = -CLEAR; b <= CLEAR; b++) {
                    bare.add((dot.x + a + 200) * 1000 + dot.y + b + 200);
                }
            }
        }
        final DotGrid.Motif flake = DotGrid.Motif.snowflake();
        for (int[] at : flake.dots) {
            final float far = (float) Math.hypot(at[0], at[1]);
            if (far <= INSIDE || bare.contains((at[0] + 200) * 1000 + at[1] + 200)) {
                continue;
            }
            final float out = far / flake.reach;
            dots.add(new Dot(at[0], at[1], DotGrid.between(0xFFF1DE, 0xFF9CAC, smooth(0.55f, 1.05f, out)), 0.30f, 0.88f - 0.25f * out, 0.34f + 0.50f * out));
        }
    }

    /** The mark in dots, each in the colour of the part of it that it stands for. */
    private List<Dot> mark(int[] pixels) {
        final List<Dot> list = new ArrayList<>();
        final int tall = pixels.length / wide;
        int left = wide, top = tall, right = -1, foot = -1;
        for (int y = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++) {
                if (pixels[y * wide + x] >>> 24 > 12) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    foot = Math.max(foot, y);
                }
            }
        }
        if (right < 0) {
            return list;
        }
        final float cell = (foot - top + 1f) / MARK_TALL;
        final int side = Math.max(1, Math.round(cell));
        final float midX = (left + right + 1) / 2f, midY = (top + foot + 1) / 2f;
        for (int row = -MARK_TALL; row <= MARK_TALL; row++) {
            for (int column = -MARK_TALL; column <= MARK_TALL; column++) {
                final int x0 = (int) Math.floor(midX + (column - 0.5f) * cell), y0 = (int) Math.floor(midY + (row - 0.5f) * cell);
                float sumA = 0, sumR = 0, sumG = 0, sumB = 0;
                for (int y = Math.max(0, y0); y < Math.min(tall, y0 + side); y++) {
                    for (int x = Math.max(0, x0); x < Math.min(wide, x0 + side); x++) {
                        final int pixel = pixels[y * wide + x];
                        final float a = (pixel >>> 24) / 255f;
                        sumA += a;
                        sumR += a * (pixel >>> 16 & 0xFF) / 255f;
                        sumG += a * (pixel >>> 8 & 0xFF) / 255f;
                        sumB += a * (pixel & 0xFF) / 255f;
                    }
                }
                final float cover = sumA / (side * side);
                if (cover < INKED) {
                    continue;
                }
                // Its deep reds brought up: a dot covers about half its place, so it needs more light.
                final int color = lift(sumR / sumA) << 16 | lift(sumG / sumA) << 8 | lift(sumB / sumA);
                final float far = (float) Math.hypot(column, row);
                list.add(new Dot(column, row, color, 0.30f + 0.12f * smooth(INKED, 0.9f, cover), 1f, 0.04f + 0.42f * far / MARK_TALL));
            }
        }
        return list;
    }

    private static int lift(float part) {
        return Math.round((float) Math.pow(Math.min(1f, part), 0.72f) * 255f);
    }

    /** Fits the grid to the screen: the whole snowflake, with room to either side of it. */
    void fit(float w, float h) {
        final int wanted = Math.max(3, Math.round(Math.min(w / ACROSS, h / TALL)));
        final int columns = (int) Math.ceil(w / 2f / wanted), rows = (int) Math.ceil(h / 2f / wanted);
        if (wanted == pitch && columns == across && rows == up) {
            return;
        }
        pitch = wanted;
        across = columns;
        up = rows;
        snow.clear();
        final Random random = new Random(24);
        final int count = Math.round(columns * 2f * rows / SNOW_ROOM);
        for (int i = 0; i < count; i++) {
            final boolean near = i % 4 == 0;
            final Snow flake = new Snow();
            flake.x = random.nextInt(columns * 2 + 1) - columns;
            flake.start = random.nextFloat();
            flake.speed = (near ? 9f : 5.5f) * (0.85f + 0.3f * random.nextFloat());
            flake.size = near ? 0.42f : 0.30f;
            flake.strength = near ? 0.70f : 0.42f;
            snow.add(flake);
        }
    }

    int count() {
        return dots.size() + snow.size() * 2;
    }

    /** Works out dot {@code i} at {@code t} seconds, {@code gone} of the way out; false if there is nothing of it to see. */
    boolean work(int i, float t, float gone) {
        final float strength;
        if (i < dots.size()) {
            final Dot dot = dots.get(i);
            final float on = settle((t - dot.from) / 0.38f);
            if (on <= 0f) {
                return false;
            }
            atX = dot.x * pitch;
            atY = dot.y * pitch;
            atRadius = dot.size * on * (1f - leaving(gone, dot.far)) * pitch;
            strength = dot.strength;
            // Each one comes on in champagne and settles into its own colour.
            atColor = DotGrid.argb(strength, DotGrid.between(0xFFE0AE, dot.color, smooth(0.05f, 0.45f, t - dot.from)));
        } else {
            // Snow goes from dot to dot down its column: one dims while the next one comes on.
            final Snow flake = snow.get((i - dots.size()) / 2);
            final int second = (i - dots.size()) % 2;
            final int rows = up * 2 + 3;
            final float at = (flake.start * rows + t * flake.speed) % rows;
            final float next = smooth(0f, 1f, at - (int) at);
            final float share = second == 1 ? next : 1f - next;
            final int y = (int) at + second - up - 1;
            final float far = (float) Math.hypot(flake.x, y);
            // None behind the mark and its snowflake: that part stays quiet.
            strength = flake.strength * share * smooth(QUIET, QUIET + 10f, far) * smooth(0.35f, 1.1f, t);
            atX = flake.x * pitch;
            atY = y * pitch;
            atRadius = flake.size * (0.7f + 0.3f * share) * (1f - leaving(gone, far)) * pitch;
            atColor = DotGrid.argb(strength, 0xFFEBDD);
        }
        return atRadius > 0.2f && strength > 0.004f;
    }

    /** On the way out the dots close up from the middle, a little ahead of the ground's own fade. */
    private static float leaving(float gone, float far) {
        return gone <= 0f ? 0f : smooth(0f, 0.6f, gone * 1.2f - 0.4f * Math.min(1f, far / 70f));
    }

    static float smooth(float from, float to, float x) {
        if (x <= from) return 0f;
        if (x >= to) return 1f;
        final float u = (x - from) / (to - from);
        return u * u * (3f - 2f * u);
    }

    /** Quickly most of the way, and gently the rest. */
    private static float settle(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        final float u = 1f - x;
        return 1f - u * u * u;
    }
}
