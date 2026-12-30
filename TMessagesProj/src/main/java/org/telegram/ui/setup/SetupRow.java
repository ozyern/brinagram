package org.telegram.ui.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.HapticTier;
import org.telegram.messenger.HapticEngine;
import org.telegram.ui.Components.glass.TouchGlow;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Switch;

@SuppressLint("ViewConstructor")
public final class SetupRow extends FrameLayout {

    final TextView title, value;
    private final Paint divider = new Paint();
    private final TouchGlow touch;
    private final Switch toggle;
    private final boolean needDivider;

    public SetupRow(Context context, int icon, int iconColor, CharSequence name, CharSequence detail, boolean withSwitch, boolean needDivider) {
        super(context);
        this.needDivider = needDivider;
        touch = new TouchGlow(this, 0xFF6FB6FF);
        setWillNotDraw(false);
        setClickable(true);
        setFocusable(true);
        divider.setColor(SetupStyle.divider());
        final int start = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT, end = LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT;
        final int textStart = icon != 0 ? 56 : 16;
        if (icon != 0) {
            final ImageView image = new ImageView(context);
            image.setImageResource(icon);
            image.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.SRC_IN));
            addView(image, LayoutHelper.createFrameRelatively(24, 24, Gravity.START | Gravity.CENTER_VERTICAL, 16, 0, 0, 0));
        }
        final LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        title = new TextView(context);
        title.setText(name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        title.setTextColor(SetupStyle.title());
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setGravity(start);
        lines.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        if (detail != null) {
            final TextView second = new TextView(context);
            second.setText(detail);
            second.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            second.setTextColor(SetupStyle.summary());
            second.setGravity(start);
            lines.addView(second, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
        }
        lines.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
        addView(lines, LayoutHelper.createFrameRelatively(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, textStart, 0, withSwitch ? 76 : 40, 0));
        setMinimumHeight(AndroidUtilities.dp(detail != null ? 68 : 52));

        value = new TextView(context);
        value.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        value.setTextColor(SetupStyle.summary());
        value.setSingleLine(true);
        value.setGravity(end | Gravity.CENTER_VERTICAL);
        if (withSwitch) {
            toggle = new Switch(context);
            toggle.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            toggle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(toggle, LayoutHelper.createFrameRelatively(44, 24, Gravity.END | Gravity.CENTER_VERTICAL, 0, 0, 16, 0));
        } else {
            toggle = null;
            final ImageView chevron = new ImageView(context);
            chevron.setImageResource(R.drawable.brina_chevron);
            chevron.setColorFilter(new PorterDuffColorFilter(SetupStyle.summary(), PorterDuff.Mode.SRC_IN));
            if (LocaleController.isRTL) {
                chevron.setScaleX(-1);
            }
            addView(chevron, LayoutHelper.createFrameRelatively(12, 24, Gravity.END | Gravity.CENTER_VERTICAL, 0, 0, 16, 0));
            addView(value, LayoutHelper.createFrameRelatively(180, LayoutHelper.MATCH_PARENT, Gravity.END, 0, 0, 34, 0));
        }
    }

    void setChecked(boolean checked, boolean animated) {
        toggle.setChecked(checked, animated);
    }

    boolean isChecked() {
        return toggle != null && toggle.isChecked();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        touch.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (needDivider) {
            canvas.drawRect(AndroidUtilities.dp(16), getHeight() - Math.max(1, AndroidUtilities.dpf2(0.33f)), getWidth() - AndroidUtilities.dp(16), getHeight(), divider);
        }
        touch.draw(canvas, AndroidUtilities.dp(16));
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName((toggle != null ? android.widget.Switch.class : View.class).getName());
        if (toggle != null) {
            info.setCheckable(true);
            info.setChecked(toggle.isChecked());
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        touch.release();
    }

    @Override
    public boolean performClick() {
        HapticEngine.play(HapticTier.SOFT_TAP);
        return super.performClick();
    }
}
