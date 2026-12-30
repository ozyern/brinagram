package org.telegram.ui.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.RadioButton;

import androidx.annotation.NonNull;

import org.telegram.messenger.HapticTier;
import org.telegram.messenger.HapticEngine;
import org.telegram.ui.Components.glass.TouchGlow;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;

@SuppressLint("ViewConstructor")
final class SetupTile extends View {

    static final int LIGHT = 0, DARK = 1, OLED = 2, DOCK_FOLDS = 3, DOCK_STAYS = 4;

    private final int kind, pictureHeight;
    private final String label;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path check = new Path();
    private final TouchGlow touch;
    private final AnimatedFloat shown = new AnimatedFloat(this, 0, 260, CubicBezierInterpolator.EASE_OUT_QUINT);
    private String fitted = "";
    private boolean selected;

    SetupTile(Context context, int kind, int pictureHeightDp, String label) {
        super(context);
        this.kind = kind;
        this.label = label;
        pictureHeight = AndroidUtilities.dp(pictureHeightDp);
        touch = new TouchGlow(this, 0xFF6FB6FF);
        text.setTextSize(AndroidUtilities.dp(14));
        text.setTextAlign(Paint.Align.CENTER);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(label);
        setClickable(true);
        setFocusable(true);
    }

    void setChosen(boolean value, boolean animated) {
        if (selected != value) {
            selected = value;
            sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED);
        }
        if (!animated) {
            shown.set(value ? 1f : 0f, true);
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), pictureHeight + AndroidUtilities.dp(12 + 20 + 8 + 24 + 4));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        fitted = TextUtils.ellipsize(label, text, w, TextUtils.TruncateAt.END).toString();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        touch.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float on = shown.set(selected ? 1f : 0f), cx = getWidth() / 2f;
        final float pictureWidth = Math.min(getWidth() - AndroidUtilities.dp(6), pictureHeight * 0.62f);
        rect.set(cx - pictureWidth / 2f, AndroidUtilities.dp(3), cx + pictureWidth / 2f, AndroidUtilities.dp(3) + pictureHeight);
        drawPhone(canvas, rect.left, rect.top, rect.width(), rect.height());
        rect.set(cx - pictureWidth / 2f, AndroidUtilities.dp(3), cx + pictureWidth / 2f, AndroidUtilities.dp(3) + pictureHeight);
        final float radius = AndroidUtilities.dp(14);
        stroke.setStrokeWidth(AndroidUtilities.dpf2(1f + on));
        stroke.setColor(androidx.core.graphics.ColorUtils.blendARGB(SetupStyle.divider(), SetupStyle.accent(), on));
        canvas.drawRoundRect(rect, radius, radius, stroke);

        float y = rect.bottom + AndroidUtilities.dp(12);
        text.setColor(SetupStyle.title());
        canvas.drawText(fitted, cx, y + AndroidUtilities.dp(14), text);
        y += AndroidUtilities.dp(20 + 8 + 11);
        drawCheck(canvas, cx, y, on);
        touch.draw(canvas, AndroidUtilities.dp(18));
    }

    private void drawCheck(Canvas canvas, float cx, float cy, float on) {
        final float r = AndroidUtilities.dp(10);
        stroke.setStrokeWidth(AndroidUtilities.dpf2(1.6f));
        stroke.setColor(SetupStyle.dark() ? 0x66FFFFFF : 0x40000000);
        stroke.setAlpha((int) (stroke.getAlpha() * (1f - on)));
        canvas.drawCircle(cx, cy, r - stroke.getStrokeWidth() / 2f, stroke);
        if (on > 0f) {
            paint.setColor(SetupStyle.accent());
            canvas.drawCircle(cx, cy, r * on, paint);
            check.rewind();
            check.moveTo(cx - r * 0.42f, cy + r * 0.02f);
            check.lineTo(cx - r * 0.10f, cy + r * 0.34f);
            check.lineTo(cx + r * 0.44f, cy - r * 0.30f);
            stroke.setStrokeWidth(AndroidUtilities.dpf2(1.8f));
            stroke.setColor(0xFFFFFFFF);
            stroke.setAlpha((int) (255 * on));
            canvas.drawPath(check, stroke);
        }
    }

    private void drawPhone(Canvas canvas, float left, float top, float w, float h) {
        final boolean dark = kind == DARK || kind == OLED || kind != LIGHT && SetupStyle.dark();
        final int page = kind == OLED ? 0xFF000000 : dark ? 0xFF161616 : 0xFFF1F0F3;
        final int card = kind == OLED ? 0xFF101010 : dark ? 0xFF2A2A2A : 0xFFFFFFFF;
        final int ink = dark ? 0x59FFFFFF : 0x33000000;
        final float r = AndroidUtilities.dp(14), pad = w * 0.10f;
        paint.setColor(page);
        rect.set(left, top, left + w, top + h);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setColor(dark ? 0xCCFFFFFF : 0xB3000000);
        bar(canvas, left + pad, top + h * 0.09f, w * 0.38f, h * 0.035f);
        final float row = h * 0.135f;
        for (int i = 0; i < 4; i++) {
            final float y = top + h * 0.19f + i * row;
            paint.setColor(card);
            rect.set(left + pad * 0.6f, y, left + w - pad * 0.6f, y + row * 0.86f);
            canvas.drawRoundRect(rect, row * 0.26f, row * 0.26f, paint);
            paint.setColor(i == 0 ? SetupStyle.accent() : ink);
            canvas.drawCircle(left + pad * 0.6f + row * 0.45f, y + row * 0.43f, row * 0.25f, paint);
            paint.setColor(ink);
            bar(canvas, left + pad * 0.6f + row * 0.9f, y + row * 0.36f, w * (i % 2 == 0 ? 0.42f : 0.34f), row * 0.15f);
        }
        final float dockHeight = h * 0.105f, dockTop = top + h * 0.855f;
        paint.setColor(dark ? 0x40FFFFFF : 0xE6FFFFFF);
        if (kind == DOCK_FOLDS) {
            canvas.drawCircle(left + pad + dockHeight / 2f, dockTop + dockHeight / 2f, dockHeight / 2f, paint);
            paint.setColor(SetupStyle.accent());
            canvas.drawCircle(left + pad + dockHeight / 2f, dockTop + dockHeight / 2f, dockHeight * 0.2f, paint);
            return;
        }
        rect.set(left + pad, dockTop, left + w - pad, dockTop + dockHeight);
        canvas.drawRoundRect(rect, dockHeight / 2f, dockHeight / 2f, paint);
        for (int i = 0; i < 4; i++) {
            paint.setColor(i == 0 ? SetupStyle.accent() : ink);
            canvas.drawCircle(left + pad + (w - 2 * pad) * (i + 0.5f) / 4f, dockTop + dockHeight / 2f, dockHeight * 0.17f, paint);
        }
    }

    private void bar(Canvas canvas, float x, float y, float w, float h) {
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, h / 2f, h / 2f, paint);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(RadioButton.class.getName());
        info.setCheckable(true);
        info.setChecked(selected);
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
