package org.telegram.ui.Components;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

import org.telegram.messenger.BrinaConfig;

public final class Haptics {

    private Haptics() {}

    public static void tick(View view) {
        perform(view, Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
    }

    public static void snap(View view) {
        perform(view, HapticFeedbackConstants.KEYBOARD_TAP);
    }

    public static void lift(View view) {
        perform(view, HapticFeedbackConstants.LONG_PRESS);
    }

    private static void perform(View view, int effect) {
        if (view != null && BrinaConfig.haptics) {
            view.performHapticFeedback(effect);
        }
    }
}
