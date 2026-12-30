package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.BrinaBrand;

public class BrinaWordmarkDrawable extends Drawable {

    private static final float STROKE = 18f;
    private static final float CAP = 100f;
    private static final float R = 28.5f;
    private static final float X = 2f * R + STROKE;
    private static final float GAP = 8.5f;
    private static final float DESCENT = 28f;
    private static final float CAP_OF_TEXT_SIZE = 0.72f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float unit;
    private float width;
    private float dotX;

    public BrinaWordmarkDrawable(float capHeightDp) {
        unit = dpf2(capHeightDp) / CAP;
        paint.setColor(0xFFFFFFFF);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
        dotPaint.setColor(0xFFFFFFFF);
        build();
    }

    private void build() {
        final float s = STROKE / 2f;
        float x = 0;
        final float top = -CAP + s, foot = -s, waist = -CAP * 0.53f;
        final float upper = (waist - top) / 2f, lower = (foot - waist) / 2f;
        final float left = x + s;
        path.moveTo(left, waist);
        path.lineTo(left, top);
        path.lineTo(left + 23f, top);
        path.arcTo(left + 23f - upper, top, left + 23f + upper, waist, -90, 180, false);
        path.lineTo(left, waist);
        path.lineTo(left, foot);
        path.lineTo(left + 27f, foot);
        path.arcTo(left + 27f - lower, waist, left + 27f + lower, foot, 90, -180, false);
        x = left + 27f + lower + s + GAP;
        x = r(x);
        x = i(x);
        x = n(x);
        x = a(x, false);
        x = a(x, true);
        x = r(x);
        x = a(x, false);
        final float arch = 21.5f;
        stem(x + s, -X);
        arch(x + s, arch);
        arch(x + s + 2 * arch, arch);
        width = x + 4 * arch + STROKE;
    }

    private void stem(float x, float top) {
        path.moveTo(x, 0);
        path.lineTo(x, top);
    }

    private void arch(float x, float radius) {
        final float top = -X + STROKE / 2f;
        path.moveTo(x, top + radius);
        path.arcTo(x, top, x + 2 * radius, top + 2 * radius, 180, 180, false);
        path.lineTo(x + 2 * radius, 0);
    }

    private float r(float x) {
        final float s = STROKE / 2f, top = -X + s, radius = 24f;
        path.moveTo(x + s, 0);
        path.lineTo(x + s, top + radius);
        path.arcTo(x + s, top, x + s + 2 * radius, top + 2 * radius, 180, 90, false);
        path.lineTo(x + s + radius + 2.5f, top);
        return x + s + radius + 2.5f + GAP * 0.72f;
    }

    private float i(float x) {
        stem(x + STROKE / 2f, -X);
        dotX = x + STROKE / 2f;
        return x + STROKE + GAP;
    }

    private float n(float x) {
        final float s = STROKE / 2f, radius = 25f;
        stem(x + s, -X);
        arch(x + s, radius);
        return x + STROKE + 2 * radius + GAP * 0.85f;
    }

    private float a(float x, boolean tail) {
        final float s = STROKE / 2f, cy = -X / 2f, right = x + s + 2 * R;
        path.addOval(x + s, cy - R, right, cy + R, Path.Direction.CW);
        path.moveTo(right, -X);
        if (tail) {
            final float bottom = DESCENT - s;
            path.lineTo(right, bottom - R);
            path.arcTo(right - 2 * R, bottom - 2 * R, right, bottom, 0, 140, false);
        } else {
            path.lineTo(right, 0);
        }
        return right + s + GAP;
    }

    public static SpannableStringBuilder asText(float capHeightDp) {
        final BrinaWordmarkDrawable mark = new BrinaWordmarkDrawable(capHeightDp);
        final SpannableStringBuilder text = new SpannableStringBuilder(BrinaBrand.APP_NAME);
        text.setSpan(new ReplacementSpan() {
            @Override
            public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
                return mark.getIntrinsicWidth();
            }

            @Override
            public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
                mark.paint.setColor(paint.getColor());
                mark.dotPaint.setColor(paint.getColor());
                canvas.save();
                canvas.translate(x, y);
                canvas.scale(mark.unit, mark.unit);
                mark.drawLetters(canvas);
                canvas.restore();
            }
        }, 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    /** The wordmark as a page title: it takes its height from the text around it, so it shrinks with a collapsing header. */
    public static CharSequence asTitle() {
        final BrinaWordmarkDrawable mark = new BrinaWordmarkDrawable(1f);
        final SpannableStringBuilder text = new SpannableStringBuilder(BrinaBrand.APP_NAME);
        text.setSpan(new ReplacementSpan() {
            private float unitOf(Paint paint) {
                return paint.getTextSize() * CAP_OF_TEXT_SIZE / CAP;
            }

            @Override
            public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
                return (int) Math.ceil(mark.width * unitOf(paint));
            }

            @Override
            public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
                mark.paint.setColor(paint.getColor());
                mark.dotPaint.setColor(paint.getColor());
                canvas.save();
                canvas.translate(x, y);
                canvas.scale(unitOf(paint), unitOf(paint));
                mark.drawLetters(canvas);
                canvas.restore();
            }
        }, 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private void drawLetters(Canvas canvas) {
        canvas.drawPath(path, paint);
        canvas.drawCircle(dotX, -CAP + STROKE * 0.62f, STROKE * 0.62f, dotPaint);
    }

    @Override
    public int getIntrinsicWidth() {
        return (int) Math.ceil(width * unit);
    }

    @Override
    public int getIntrinsicHeight() {
        return (int) Math.ceil((CAP + DESCENT) * unit);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        final float scale = unit * Math.min(1f, Math.min(b.width() / (float) Math.max(1, getIntrinsicWidth()), b.height() / (float) Math.max(1, getIntrinsicHeight())));
        canvas.save();
        canvas.translate(b.left, b.exactCenterY() + (CAP - DESCENT) / 2f * scale);
        canvas.scale(scale, scale);
        drawLetters(canvas);
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        dotPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        dotPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
