package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import org.telegram.messenger.AndroidUtilities;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.Brinagram.motion.ElasticTouchController;
import org.telegram.ui.Brinagram.motion.MotionTokens;

/** A round glass button of the call deck. Switched on, it turns to lit silver with a dark glyph. */
@SuppressLint("ViewConstructor")
public class CallControlButtonView extends View {

    public static final int SIZE_DP = 68, HEIGHT_DP = 100;
    public static final int LABEL_COLOR = 0xBFFFFFFF;
    public static final float LABEL_SIZE_DP = 13f;
    private static final int GLYPH_DP = 30, INK = 0xFF1C1C1E;
    private static final float LABEL_BASELINE_DP = 19.5f, DISABLED = 0.38f;

    public int animationDelay;

    protected final CallGlass glass = new CallGlass();
    protected final RectF circle = new RectF();
    protected final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final @Nullable CallBackdropView backdrop;
    private final Glyph glyph = new Glyph(), leaving = new Glyph();
    private @Nullable CharSequence label, shownLabel;
    private boolean on, toggle;
    private float lit, swapped = 1f;
    private @Nullable CallMorePopoverView popover;

    private final SpringAnimation litSpring = spring(new FloatPropertyCompat<CallControlButtonView>("lit") {
        @Override
        public float getValue(CallControlButtonView view) {
            return view.lit;
        }

        @Override
        public void setValue(CallControlButtonView view, float value) {
            view.lit = value;
            view.invalidate();
        }
    });
    private final SpringAnimation swapSpring = spring(new FloatPropertyCompat<CallControlButtonView>("swapped") {
        @Override
        public float getValue(CallControlButtonView view) {
            return view.swapped;
        }

        @Override
        public void setValue(CallControlButtonView view, float value) {
            view.swapped = value;
            view.invalidate();
        }
    });

    private static final class Glyph {
        private int res;
        private @Nullable Drawable light, dark;

        void load(Context context, int res) {
            this.res = res;
            light = tinted(context, res, 0xFFFFFFFF);
            dark = tinted(context, res, INK);
        }

        void take(Glyph other) {
            res = other.res;
            light = other.light;
            dark = other.dark;
        }

        private static @Nullable Drawable tinted(Context context, int res, int color) {
            if (res == 0) {
                return null;
            }
            final Drawable drawable = context.getResources().getDrawable(res).mutate();
            drawable.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            return drawable;
        }

        void draw(Canvas canvas, float cx, float cy, float scale, float alpha, float lit) {
            if (light == null || dark == null || alpha <= 0f) {
                return;
            }
            final float halfHeight = dpf2(GLYPH_DP) / 2f * scale, halfWidth = halfHeight * light.getIntrinsicWidth() / Math.max(1, light.getIntrinsicHeight());
            layer(canvas, light, cx, cy, halfWidth, halfHeight, alpha * (1f - lit));
            layer(canvas, dark, cx, cy, halfWidth, halfHeight, alpha * lit);
        }

        private static void layer(Canvas canvas, Drawable drawable, float cx, float cy, float halfWidth, float halfHeight, float alpha) {
            if (alpha > 0.004f) {
                drawable.setBounds(Math.round(cx - halfWidth), Math.round(cy - halfHeight), Math.round(cx + halfWidth), Math.round(cy + halfHeight));
                drawable.setAlpha(Math.round(255 * alpha));
                drawable.draw(canvas);
            }
        }
    }

    public CallControlButtonView(Context context, @Nullable CallBackdropView backdrop, int glyphRes, String label) {
        super(context);
        this.backdrop = backdrop;
        labelPaint.setTextSize(dpf2(LABEL_SIZE_DP));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(AndroidUtilities.bold());
        glyph.load(context, glyphRes);
        setClickable(true);
        setLabel(label);
        setContentDescription(label);
        ElasticTouchController.attach(this);
    }

    private SpringAnimation spring(FloatPropertyCompat<CallControlButtonView> property) {
        return new SpringAnimation(this, property).setMinimumVisibleChange(0.004f)
            .setSpring(new SpringForce().setStiffness(MotionTokens.MORPH.stiffness()).setDampingRatio(MotionTokens.MORPH.ratio));
    }

    private void go(SpringAnimation spring, float target) {
        spring.getSpring().setStiffness(MotionTokens.MORPH.stiffness());
        spring.animateToFinalPosition(target);
    }

    public CallControlButtonView asToggle() {
        toggle = true;
        return this;
    }

    public void set(int glyphRes, String label, boolean on) {
        setLabel(label);
        setContentDescription(label);
        final boolean animated = isAttachedToWindow() && isLaidOut() && !MotionTokens.reduced();
        if (glyph.res != glyphRes) {
            leaving.take(glyph);
            glyph.load(getContext(), glyphRes);
            swapped = animated ? 0f : 1f;
            if (animated) {
                go(swapSpring, 1f);
            }
            invalidate();
        }
        setOn(on);
    }

    public void setOn(boolean on) {
        if (this.on == on) {
            return;
        }
        this.on = on;
        if (isAttachedToWindow() && isLaidOut() && !MotionTokens.reduced()) {
            go(litSpring, on ? 1f : 0f);
        } else {
            litSpring.cancel();
            lit = on ? 1f : 0f;
            invalidate();
        }
    }

    public boolean isOn() {
        return on;
    }

    protected void setLabel(CharSequence text) {
        if (!TextUtils.equals(label, text)) {
            label = text;
            fitLabel();
            invalidate();
        }
    }

    private void fitLabel() {
        shownLabel = getWidth() == 0 ? label : TextUtils.ellipsize(label, labelPaint, getWidth(), TextUtils.TruncateAt.END);
    }

    @Override
    public void setEnabled(boolean enabled) {
        if (enabled != isEnabled()) {
            super.setEnabled(enabled);
            invalidate();
        }
    }

    public void openByHold(CallMorePopoverView popover, Runnable open) {
        this.popover = popover;
        setOnLongClickListener(v -> {
            HapticEngine.play(HapticTier.THRESHOLD_SNAP);
            open.run();
            popover.beginDrag();
            return true;
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (popover != null && popover.isDragged()) {
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                setPressed(false);
            }
            popover.drag(event);
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        HapticEngine.play(toggle ? HapticTier.TOGGLE_FLIP : HapticTier.SOFT_TAP);
        return super.performClick();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(HEIGHT_DP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final float r = dp(SIZE_DP) / 2f;
        circle.set(w / 2f - r, 0, w / 2f + r, 2 * r);
        setPivotX(w / 2f);
        setPivotY(r);
        fitLabel();
    }

    @Override
    protected final void onDraw(Canvas canvas) {
        final float shown = Math.max(0f, Math.min(1f, lit));
        drawBody(canvas, shown);
        final float strength = isEnabled() ? 1f : DISABLED;
        drawGlyph(canvas, circle.centerX(), circle.centerY(), strength, shown);
        drawLabel(canvas, circle.centerX(), circle.bottom + dpf2(LABEL_BASELINE_DP), strength);
    }

    protected void drawBody(Canvas canvas, float lit) {
        if (lit < 1f) {
            glass.frosted(canvas, backdrop, this, circle.centerX(), circle.centerY(), circle.width() / 2f);
            drawOnGlass(canvas, 1f - lit);
        }
        if (lit > 0f) {
            glass.silver(canvas, circle, circle.width() / 2f, lit);
        }
    }

    protected void drawOnGlass(Canvas canvas, float strength) {}

    protected void drawGlyph(Canvas canvas, float cx, float cy, float strength, float lit) {
        final float in = Math.max(0f, Math.min(1f, swapped));
        if (in < 1f) {
            leaving.draw(canvas, cx, cy, 1f - 0.4f * in, strength * (1f - in), lit);
        }
        glyph.draw(canvas, cx, cy, 0.6f + 0.4f * swapped, strength * in, lit);
    }

    protected void drawLabel(Canvas canvas, float cx, float baseline, float strength) {
        if (shownLabel != null) {
            labelPaint.setColor(LABEL_COLOR);
            labelPaint.setAlpha(Math.round((LABEL_COLOR >>> 24) * strength));
            canvas.drawText(shownLabel, 0, shownLabel.length(), cx, baseline, labelPaint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(toggle ? "android.widget.ToggleButton" : "android.widget.Button");
        info.setCheckable(toggle);
        info.setChecked(on);
    }
}
