package org.telegram.messenger;

import androidx.annotation.Nullable;

public enum HapticIntensityPreset {
    FEATHER(65, R.string.BrinaHapticFeather),
    SOFT(100, R.string.BrinaHapticSoft),
    BALANCED(135, R.string.BrinaHapticBalanced),
    OFF(0, R.string.BrinaHapticOff);

    public static final int LEAST = 50;
    public static final int MOST = 150;

    public final int strength;
    public final int title;

    HapticIntensityPreset(int strength, int title) {
        this.strength = strength;
        this.title = title;
    }

    @Nullable
    public static HapticIntensityPreset of(int strength) {
        for (HapticIntensityPreset preset : values()) {
            if (preset.strength == strength) {
                return preset;
            }
        }
        return null;
    }

    public static int clamp(int strength) {
        return strength <= 0 ? 0 : Math.max(LEAST, Math.min(MOST, strength));
    }
}
