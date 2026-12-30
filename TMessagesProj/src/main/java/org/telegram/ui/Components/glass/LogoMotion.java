package org.telegram.ui.Components.glass;

import org.telegram.messenger.R;

/** How the dots of each logo come alive in the splash. */
public final class LogoMotion {

    public enum Shape {
        CAT(R.drawable.brina_logo_cat_glam, R.drawable.brina_logo_cat_glam_accent),
        KISS(R.drawable.brina_logo_kiss, 0),
        RIBBON(R.drawable.brina_logo_ribbon_b, 0);

        final int mark, accent;

        Shape(int mark, int accent) {
            this.mark = mark;
            this.accent = accent;
        }
    }

    /** At this value of {@link #wipe} nothing is left to unroll. */
    static final float UNROLLED = 1.15f;

    float moveX, moveY, zoom, lid, wipe, ring, ringStrength;

    void at(Shape shape, float t) {
        moveX = moveY = lid = 0f;
        zoom = 1f;
        wipe = UNROLLED;
        ring = (t - 0.1f) * 1.9f;
        ringStrength = 0.5f;
        switch (shape) {
            case CAT: {
                final float away = 1f - overshoot((t - 0.1f) / 0.5f, 1.4f);
                moveX = 0.39f * away;
                moveY = -0.57f * away;
                lid = smooth(0.78f, 0.86f, t) * (1f - smooth(0.9f, 1f, t));
                break;
            }
            case KISS: {
                final float pout = (t - 0.66f) / 0.07f;
                zoom = 0.35f + 0.65f * overshoot((t - 0.08f) / 0.42f, 2.4f) - 0.13f * (float) Math.exp(-pout * pout);
                ring = (t - 0.68f) * 2.6f;
                ringStrength = 1f;
                break;
            }
            case RIBBON:
                wipe = UNROLLED * Math.max(0f, Math.min(1f, (t - 0.12f) / 0.62f));
                break;
        }
        if (ring <= 0f) {
            ringStrength = 0f;
        }
    }

    static float smooth(float from, float to, float x) {
        final float t = Math.max(0f, Math.min(1f, (x - from) / (to - from)));
        return t * t * (3f - 2f * t);
    }

    private static float overshoot(float x, float tension) {
        final float t = Math.max(0f, Math.min(1f, x)) - 1f;
        return t * t * ((tension + 1f) * t + tension) + 1f;
    }
}
