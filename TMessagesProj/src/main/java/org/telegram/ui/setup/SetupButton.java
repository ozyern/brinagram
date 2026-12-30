package org.telegram.ui.setup;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

import androidx.annotation.NonNull;

import org.telegram.messenger.HapticTier;
import org.telegram.messenger.HapticEngine;
import org.telegram.ui.Components.glass.TouchGlow;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.CubicBezierInterpolator;

@SuppressLint("ViewConstructor")
public class SetupButton extends View {

    private final boolean primary, arrow;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.text.TextPaint text = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path arrowPath = new Path();
    private final TouchGlow touch;
    private String label = "", oldLabel = "";
    private String shownLabel = "", shownOldLabel = "";
    private float change = 1f;
    private boolean loading;
    private final org.telegram.ui.Components.AnimatedFloat loadingShown = new org.telegram.ui.Components.AnimatedFloat(this, 0, 220, CubicBezierInterpolator.EASE_OUT_QUINT);
    private ValueAnimator animator;

    public SetupButton(Context context, boolean primary, boolean arrow) {
        super(context);
        this.primary = primary;
        this.arrow = arrow;
        touch = new TouchGlow(this, 0xFFFFFFFF);
        text.setTextSize(AndroidUtilities.dp(16));
        text.setTypeface(AndroidUtilities.bold());
        text.setTextAlign(Paint.Align.CENTER);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(AndroidUtilities.dpf2(2.4f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        setClickable(true);
        setFocusable(true);
        updateColors();
    }

    public void updateColors() {
        fill.setColor(primary ? SetupStyle.accent() : SetupStyle.secondaryButton());
        text.setColor(primary ? 0xFFFFFFFF : SetupStyle.dark() ? 0xE6FFFFFF : 0xE6000000);
        stroke.setColor(text.getColor());
        invalidate();
    }

    public void setLabel(CharSequence value, boolean animated) {
        final String next = value.toString();
        if (next.equals(label)) {
            return;
        }
        oldLabel = label;
        label = next;
        setContentDescription(next);
        fitLabels();
        if (animator != null) {
            animator.cancel();
        }
        if (!animated || oldLabel.isEmpty()) {
            change = 1f;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(240);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> {
            change = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void setLoading(boolean value) {
        if (loading != value) {
            loading = value;
            invalidate();
        }
    }

    private void fitLabels() {
        final float room = getWidth() - AndroidUtilities.dp(24);
        if (room > 0) {
            shownLabel = TextUtils.ellipsize(label, text, room, TextUtils.TruncateAt.END).toString();
            shownOldLabel = TextUtils.ellipsize(oldLabel, text, room, TextUtils.TruncateAt.END).toString();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        rect.set(0, 0, w, h);
        fitLabels();
        final float s = AndroidUtilities.dp(9), cx = w / 2f, cy = h / 2f, d = LocaleController.isRTL ? -1 : 1;
        arrowPath.rewind();
        arrowPath.moveTo(cx - s * 1.25f * d, cy);
        arrowPath.lineTo(cx + s * 1.25f * d, cy);
        arrowPath.moveTo(cx + s * 0.35f * d, cy - s * 0.9f);
        arrowPath.lineTo(cx + s * 1.25f * d, cy);
        arrowPath.lineTo(cx + s * 0.35f * d, cy + s * 0.9f);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.4f);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        touch.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float radius = getHeight() / 2f;
        canvas.drawRoundRect(rect, radius, radius, fill);
        if (arrow) {
            canvas.drawPath(arrowPath, stroke);
        } else {
            final float cx = getWidth() / 2f, baseline = getHeight() / 2f - (text.ascent() + text.descent()) / 2f;
            final int ink = text.getAlpha();
            final float busy = loadingShown.set(loading ? 1f : 0f);
            final int alpha = (int) (ink * (1f - busy));
            if (change < 1f) {
                text.setAlpha((int) (alpha * (1f - change)));
                canvas.drawText(shownOldLabel, cx, baseline - AndroidUtilities.dp(10) * change, text);
            }
            text.setAlpha((int) (alpha * change));
            canvas.drawText(shownLabel, cx, baseline + AndroidUtilities.dp(10) * (1f - change), text);
            text.setAlpha(ink);
            if (busy > 0f) {
                final float r = AndroidUtilities.dp(9), turn = (android.os.SystemClock.uptimeMillis() % 900) / 900f * 360f;
                stroke.setAlpha((int) (255 * busy));
                canvas.drawArc(cx - r, getHeight() / 2f - r, cx + r, getHeight() / 2f + r, turn, 250, false, stroke);
                stroke.setAlpha(255);
                postInvalidateOnAnimation();
            }
        }
        touch.draw(canvas, radius);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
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
