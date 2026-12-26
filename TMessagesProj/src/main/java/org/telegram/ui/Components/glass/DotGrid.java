package org.telegram.ui.Components.glass;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knitted snowflakes set out on one grid of round dots. Ported from Exhale's DotMatrix (GPL-3.0). The grid is a
 * whole number of pixels wide and counted from the right edge, so no dot is softer than the next.
 */
final class DotGrid {

    static final float PITCH_DP = 8.2f;
    static final float RADIUS = 0.225f;
    private static final int CHAMPAGNE = 0xFFE0AE;
    private static final int IVORY = 0xFFF1DE;
    private static final int BLUSH = 0xFF93A6;
    private static final int PINK = 0xE85A74;
    private static final float CORE = 0.36f;
    private static final float ARM = 0.62f;

    /** A knitted snowflake, the same in all eight directions from its middle. */
    static final class Motif {
        /** Dots as x, y (from the middle) and whether it is an ivory one. */
        final List<int[]> dots = new ArrayList<>();
        /** From the middle to the tip of an arm. */
        final int reach;

        private Motif(Map<Integer, Boolean> eighth) {
            final Map<Integer, Boolean> all = new HashMap<>();
            int max = 0;
            for (Map.Entry<Integer, Boolean> e : eighth.entrySet()) {
                final int x = e.getKey() / 1000 - 100, y = e.getKey() % 1000 - 100;
                for (int turn = 0; turn < 8; turn++) {
                    final int a = (turn & 1) == 0 ? x : y, b = (turn & 1) == 0 ? y : x;
                    all.put(key((turn & 2) == 0 ? a : -a, (turn & 4) == 0 ? b : -b), e.getValue());
                }
            }
            for (Map.Entry<Integer, Boolean> e : all.entrySet()) {
                final int x = e.getKey() / 1000 - 100, y = e.getKey() % 1000 - 100;
                dots.add(new int[] {x, y, e.getValue() ? 1 : 0});
                max = Math.max(max, Math.max(Math.abs(x), Math.abs(y)));
            }
            reach = max;
        }

        private static int key(int x, int y) {
            return (x + 100) * 1000 + y + 100;
        }

        /** Eight petals round an open cross, a diamond in every notch: the star on a winter jumper. */
        static Motif rose(int petal) {
            final Map<Integer, Boolean> m = new HashMap<>();
            m.put(key(0, 0), true);
            for (int b = 1; b <= petal; b++) {
                for (int d = 1; d <= petal; d++) {
                    m.put(key(b + d, b), b == 1 || b == petal || d == 1 || d == petal);
                }
            }
            for (int a = -2; a <= 2; a++) {
                for (int b = 0; b <= 2; b++) {
                    if (Math.abs(a) + b <= 2) m.put(key(petal + 5 + a, b), Math.abs(a) + b == 2);
                }
            }
            final int corner = petal + 3;
            for (int[] at : new int[][] {{0, 0}, {1, 1}, {1, 0}, {2, 1}}) {
                m.put(key(corner + at[0], corner + at[1]), false);
            }
            return new Motif(m);
        }

        /** Long bare arms that branch at their tips. */
        static Motif crystal() {
            final Map<Integer, Boolean> m = new HashMap<>();
            for (int a = 0; a <= 15; a++) m.put(key(a, 0), true);
            for (int[] twig : new int[][] {{12, 2}, {9, 4}, {4, 3}}) {
                for (int k = 1; k <= twig[1]; k++) m.put(key(twig[0] + k, k), k < twig[1] || twig[1] < 3);
            }
            for (int d = 2; d <= 8; d++) m.put(key(d, d), d % 2 == 0);
            for (int k = 1; k <= 2; k++) m.put(key(6 + k, 6), false);
            return new Motif(m);
        }

        /** A diamond riding on each arm. */
        static Motif frost() {
            final Map<Integer, Boolean> m = new HashMap<>();
            for (int a = 0; a <= 13; a++) m.put(key(a, 0), true);
            for (int a = -3; a <= 3; a++) {
                for (int b = 1; b <= 3; b++) {
                    if (Math.abs(a) + b <= 3) m.put(key(9 + a, b), Math.abs(a) + b == 3);
                }
            }
            for (int d = 1; d <= 9; d++) m.put(key(d, d), true);
            for (int from : new int[] {5, 8}) {
                for (int k = 1; k <= 3; k++) m.put(key(from + k, from), k == 3);
            }
            for (int[] at : new int[][] {{5, 1}, {5, 2}, {4, 1}}) m.put(key(at[0], at[1]), false);
            return new Motif(m);
        }

        /** One large flake in single lines: eight arms, the longer four with three pairs of twigs. */
        static Motif snowflake() {
            final Map<Integer, Boolean> m = new HashMap<>();
            for (int a = 0; a <= 46; a++) m.put(key(a, 0), true);
            for (int[] twig : new int[][] {{28, 6}, {34, 6}, {40, 4}}) {
                for (int k = 1; k <= twig[1]; k++) m.put(key(twig[0] + k, k), true);
            }
            for (int d = 0; d <= 31; d++) m.put(key(d, d), true);
            for (int[] twig : new int[][] {{22, 6}, {26, 5}}) {
                for (int k = 1; k <= twig[1]; k++) m.put(key(twig[0] + k, twig[0]), true);
            }
            return new Motif(m);
        }

        static Motif star() {
            final Map<Integer, Boolean> m = new HashMap<>();
            m.put(key(0, 0), true);
            m.put(key(1, 0), true);
            m.put(key(2, 0), false);
            m.put(key(3, 0), true);
            m.put(key(4, 0), false);
            m.put(key(1, 1), false);
            m.put(key(2, 2), true);
            return new Motif(m);
        }
    }

    /** A motif with its middle this many dots in from the right and down from the top, or from the left and up from the foot. */
    static final class Flake {
        final Motif motif;
        final int across, down;
        final float strength;
        final boolean fromLeft, fromFoot;

        Flake(Motif motif, int across, int down, float strength, boolean fromLeft, boolean fromFoot) {
            this.motif = motif;
            this.across = across;
            this.down = down;
            this.strength = strength;
            this.fromLeft = fromLeft;
            this.fromFoot = fromFoot;
        }
    }

    private final float w, h;
    final int pitch;
    final float radius;
    final int columns, rows;
    /** Each dot's colour and strength, row by row from the top right; 0 where there is none. */
    final int[] cells;

    /** Exhale's page: flakes come in from the edges, and more of them down the length of a tall one. */
    static DotGrid page(float w, float h, float density) {
        final float unit = density * clamp(Math.min(w, h) / density / 560f, 0.36f, 1f);
        final DotGrid grid = new DotGrid(w, h, unit);
        final Motif rose = Motif.rose(7), crystal = Motif.crystal(), frost = Motif.frost(), star = Motif.star();
        final List<Flake> flakes = new ArrayList<>(Arrays.asList(
            new Flake(rose, 14, 17, 1f, false, false),
            new Flake(crystal, 53, 9, 0.86f, false, false),
            new Flake(frost, 3, 58, 0.95f, false, false),
            new Flake(crystal, 6, 5, 0.80f, true, true),
            new Flake(star, 34, 29, 0.90f, false, false),
            new Flake(star, 79, 9, 0.80f, false, false),
            new Flake(star, 4, 9, 0.86f, false, true)
        ));
        if (grid.rows - 1 > 110) {
            flakes.addAll(Arrays.asList(
                new Flake(frost, 2, 46, 0.90f, true, false),
                new Flake(star, 13, 70, 0.86f, true, false),
                new Flake(rose, 4, 92, 0.95f, true, false),
                new Flake(star, 9, 84, 0.86f, false, false),
                new Flake(crystal, 5, 110, 0.90f, false, false),
                new Flake(star, 31, 112, 0.90f, false, false),
                new Flake(frost, 21, 134, 0.95f, false, false),
                new Flake(star, 8, 121, 0.86f, true, false)
            ));
        }
        for (Flake flake : flakes) {
            grid.add(flake);
        }
        grid.frost();
        return grid;
    }

    private DotGrid(float w, float h, float unit) {
        this.w = w;
        this.h = h;
        pitch = Math.max(3, Math.round(PITCH_DP * unit));
        radius = pitch * RADIUS;
        columns = (int) (w / pitch) + 1;
        rows = (int) (h / pitch) + 1;
        cells = new int[columns * rows];
    }

    private void put(int column, int row, float strength, int color) {
        if (column < 0 || column >= columns || row < 0 || row >= rows) {
            return;
        }
        final int at = row * columns + column;
        final float x = centreX(column) / w, y = centreY(row) / h;
        // quietest where there is something to read
        final float deep = clamp(Math.min(Math.min(x, 1f - x) / 0.40f, Math.min(y, 1f - y) / 0.34f), 0f, 1f);
        final float shown = strength * (1f - 0.52f * deep * deep * (3f - 2f * deep));
        if (shown < 0.012f || cells[at] != 0) {
            return;
        }
        cells[at] = argb(shown, color);
    }

    private void add(Flake flake) {
        final int lastColumn = columns - 1, lastRow = rows - 1;
        for (int[] dot : flake.motif.dots) {
            final int column = flake.fromLeft ? lastColumn - flake.across - dot[0] : flake.across - dot[0];
            final int row = flake.fromFoot ? lastRow - flake.down + dot[1] : flake.down + dot[1];
            final float out = Math.min(1f, (float) Math.hypot(dot[0], dot[1]) / (flake.motif.reach * 1.1f));
            put(column, row, flake.strength * weight(out), tone(dot[2] == 1, out));
        }
    }

    /** Frost along the top hangs in shallow waves, brightest a little right of the middle. */
    private void frost() {
        for (int column = 0; column < columns; column++) {
            final float along = (w - column * pitch) / w - 0.58f;
            final float light = 0.22f + 0.78f * (float) Math.exp(-along * along / 0.10f);
            final float deep = 7.5f + 1.5f * (float) Math.cos(column * Math.PI / 9f);
            for (int row = 0; row <= 8; row++) {
                final float thin = Math.max(0f, 1f - (row + 0.5f) / deep);
                put(column, row, 0.42f * light * thin * thin, (column + row) % 2 == 0 ? IVORY : BLUSH);
            }
        }
    }

    float centreX(int column) {
        return (float) Math.floor(w - (column + 0.5f) * pitch) + 0.5f;
    }

    float centreY(int row) {
        return (float) Math.floor((row + 0.5f) * pitch) + 0.5f;
    }

    static int argb(float alpha, int rgb) {
        return (int) (clamp(alpha, 0f, 1f) * 255f + 0.5f) << 24 | rgb;
    }

    static int between(int from, int to, float at) {
        return part(from, to, at, 16) | part(from, to, at, 8) | part(from, to, at, 0);
    }

    private static int part(int from, int to, float at, int shift) {
        final int a = from >> shift & 0xFF, b = to >> shift & 0xFF;
        return (int) (a + (b - a) * at) << shift;
    }

    /** Ivory and champagne in the middle of a flake, blush along its arms, pink at their tips. */
    private static int tone(boolean ivory, float out) {
        final int core = ivory ? IVORY : CHAMPAGNE;
        if (out < CORE) return core;
        if (out < ARM) return between(core, BLUSH, (out - CORE) / (ARM - CORE));
        return between(BLUSH, PINK, (out - ARM) / (1f - ARM));
    }

    private static float weight(float out) {
        if (out < CORE) return 0.84f - 0.22f * out / CORE;
        if (out < ARM) return 0.62f - 0.18f * (out - CORE) / (ARM - CORE);
        return 0.44f - 0.16f * (out - ARM) / (1f - ARM);
    }

    static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
