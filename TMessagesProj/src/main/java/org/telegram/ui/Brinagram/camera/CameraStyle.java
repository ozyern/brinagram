package org.telegram.ui.Brinagram.camera;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.glass.SmokedGlass;

final class CameraStyle {

    static final int FILM = 0x99161619, EDGE = 0x1CFFFFFF, PANEL = 0xFF161619;
    static final int STRONG = 0xFFFFFFFF, QUIET = 0xA6FFFFFF, FAINT = 0x59FFFFFF, INK = 0xFF111114;
    static final int RECORD = 0xFFE8323C;

    /** The finder is dark in every theme, and so is everything that lies on it. */
    static final Theme.ResourcesProvider DARK = new Theme.ResourcesProvider() {
        @Override
        public int getColor(int key) {
            if (key == Theme.key_windowBackgroundWhite) {
                return SmokedGlass.CARD;
            }
            return key == Theme.key_windowBackgroundWhiteGrayText2 ? QUIET : key == Theme.key_windowBackgroundWhiteBlackText ? STRONG : Theme.getColor(key);
        }
    };

    private CameraStyle() {}

    static void feel(HapticTier tier) {
        if (CameraPrefs.is(CameraPrefs.HAPTICS)) {
            HapticEngine.play(tier);
        }
    }

    static float towards(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }
}
