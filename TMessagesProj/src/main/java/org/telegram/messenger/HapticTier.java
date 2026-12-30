package org.telegram.messenger;

/** Strengths are fractions of the motor's full stroke; fallbacks serve motors without composed primitives. */
public enum HapticTier {
    MICRO_TICK(0.16f, 5, 24, 34),
    SOFT_TAP(0.25f, 7, 36, 50),
    TOGGLE_FLIP(0.31f, 8, 44, 60),
    THRESHOLD_SNAP(0.38f, 10, 58, 160),
    SOFT_REJECT(0.26f, 7, 38, 160);

    public static final int REJECT_GAP_MS = 45;
    public static final float REJECT_ECHO = 0.20f / 0.26f;

    public final float scale;
    public final int fallbackMs;
    public final int fallbackAmplitude;
    public final int cooldownMs;

    HapticTier(float scale, int fallbackMs, int fallbackAmplitude, int cooldownMs) {
        this.scale = scale;
        this.fallbackMs = fallbackMs;
        this.fallbackAmplitude = fallbackAmplitude;
        this.cooldownMs = cooldownMs;
    }

    public float scaleAt(int strength) {
        return Math.max(0f, Math.min(1f, scale * strength / 100f));
    }

    public int amplitudeAt(int strength) {
        return Math.max(1, Math.min(255, Math.round(fallbackAmplitude * strength / 100f)));
    }
}
