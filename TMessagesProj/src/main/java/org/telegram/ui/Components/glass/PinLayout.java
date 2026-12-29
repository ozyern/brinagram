package org.telegram.ui.Components.glass;

import android.content.res.Configuration;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;

public final class PinLayout {

    private PinLayout() {}

    public static final float LOCK_Y = 0.074f;
    public static final float LOCK_SCALE = 0.45f;
    public static final float MESSAGE_Y = 0.233f;
    public static final float MESSAGE_WIDTH = 0.77f;
    public static final float MESSAGE_TEXT_SP = 18f;
    public static final float DOTS_Y = 0.322f;
    public static final float DOT_STEP = 0.0628f;
    public static final float DOT_RADIUS = 0.0149f;
    public static final float FIRST_ROW_Y = 0.477f;
    public static final float ROW_STEP = 0.1064f;
    public static final float COLUMN_STEP = 0.2545f;
    public static final float KEY_SIZE = 0.192f;
    public static final float DIGIT_SP = 30f;

    public static boolean applies(@NonNull Configuration configuration) {
        return !AndroidUtilities.isTablet() && configuration.orientation != Configuration.ORIENTATION_LANDSCAPE;
    }

    public static int rowStep(int screenWidth, int screenHeight) {
        return Math.max((int) (ROW_STEP * screenHeight), (int) (KEY_SIZE * screenWidth) + AndroidUtilities.dp(4));
    }

    public static int keypadHeight(int screenWidth, int screenHeight) {
        final int keySize = (int) (KEY_SIZE * screenWidth);
        final int rows = rowStep(screenWidth, screenHeight) * 3 + keySize;
        return Math.max((int) ((1f - FIRST_ROW_Y) * screenHeight + keySize / 2f), rows + AndroidUtilities.dp(16)) + AndroidUtilities.dp(KEYPAD_TOP_INSET_DP);
    }

    public static final int KEYPAD_TOP_INSET_DP = 6;

    public static int estimatedScreenHeight() {
        return AndroidUtilities.displaySize.y + AndroidUtilities.statusBarHeight;
    }
}
