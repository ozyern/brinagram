package org.telegram.ui.setup;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

public final class SetupStyle {

    public static final int SIDE_MARGIN = 16;
    public static final int CARD_RADIUS = 22;
    public static final int BUTTON_HEIGHT = 48;
    public static final int BAR_TOP = 16, BAR_BOTTOM = 24, BAR_GAP = 12;
    public static final int HEADER_TOP = 52, CONTENT_TOP = 32;
    public static final int GREETING_TOP = 104, GREETING_SIDE = 32;
    public static final int ARROW_WIDTH = 160, ARROW_HEIGHT = 80, ARROW_BOTTOM = 96;

    private SetupStyle() {}

    public static boolean dark() {
        return Theme.isCurrentThemeDark();
    }

    public static int statusBarDp() {
        return AndroidUtilities.isTablet() ? 0 : (int) Math.ceil(AndroidUtilities.statusBarHeight / AndroidUtilities.density);
    }

    public static int navigationBarDp() {
        return (int) Math.ceil(AndroidUtilities.navigationBarHeight / AndroidUtilities.density);
    }

    public static int accent() {
        return 0xFF0080FF;
    }

    public static int canvas() {
        return dark() ? 0xFF000000 : 0xFFF1F0F3;
    }

    public static int title() {
        return dark() ? 0xFFE9E9E9 : 0xE6000000;
    }

    public static int summary() {
        return dark() ? 0x99FFFFFF : 0x8C000000;
    }

    public static int card() {
        return dark() ? 0x1FFFFFFF : 0xC7FFFFFF;
    }

    public static int cardRim() {
        return dark() ? 0x24FFFFFF : 0x99FFFFFF;
    }

    public static int divider() {
        return dark() ? 0x26FFFFFF : 0x1A000000;
    }

    public static int secondaryButton() {
        return dark() ? 0x26FFFFFF : 0x14000000;
    }

    public static void applyTitle(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        view.setTextColor(title());
    }

    public static void applySummary(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        view.setTypeface(Typeface.DEFAULT);
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        view.setLineSpacing(AndroidUtilities.dp(2), 1f);
        view.setTextColor(summary());
    }
}
