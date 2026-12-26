package org.telegram.ui.Components.glass;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/**
 * A round key of a PIN pad: a film of glass with a lit edge that floods with white light
 * while pressed. {@link #lightOnly()} leaves out the glass, for keys that have their own.
 */
public final class PinKeyDrawable extends Drawable {

    private static final long LIGHT_IN_MS = 70;
    private static final long LIGHT_OUT_MS = 170;
    /** Strong enough to read as a flood of light, low enough that the digit stays legible. */
    private static final float LIGHT_ALPHA = 0.6f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim rim = new GlassRim();
    private final android.graphics.RectF disc = new android.graphics.RectF();
    private int alpha = 255;
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean dark;
    private boolean lightOnly;
    private boolean pressed;
    private float light;
    private ValueAnimator animator;

    public PinKeyDrawable(boolean dark) {
        this.dark = dark;
    }

    public PinKeyDrawable lightOnly() {
        lightOnly = true;
        return this;
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        final float r = Math.max(1f, Math.min(bounds.width(), bounds.height()) / 2f);
        lightPaint.setShader(new RadialGradient(bounds.exactCenterX(), bounds.exactCenterY(), r,
            new int[] {0xFFFFFFFF, 0xFFFFFFFF, 0xCCDDEEFF}, new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        boolean nowPressed = false;
        for (int s : state) {
            if (s == android.R.attr.state_pressed) {
                nowPressed = true;
                break;
            }
        }
        if (nowPressed == pressed) {
            return false;
        }
        pressed = nowPressed;
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(light, nowPressed ? 1f : 0f);
        animator.setDuration(nowPressed ? LIGHT_IN_MS : LIGHT_OUT_MS);
        animator.addUpdateListener(a -> {
            light = (float) a.getAnimatedValue();
            invalidateSelf();
        });
        animator.start();
        return true;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        final float cx = b.exactCenterX(), cy = b.exactCenterY();
        final float r = Math.min(b.width(), b.height()) / 2f;
        if (!lightOnly) {
            final float a = alpha / 255f;
            fill.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? 0.16f : 0.5f) * a));
            canvas.drawCircle(cx, cy, r, fill);
            disc.set(cx - r, cy - r, cx + r, cy + r);
            rim.draw(canvas, disc, Theme.multAlpha(GlassConfig.barRim(dark), a), AndroidUtilities.dpf2(1f));
        }
        if (light > 0.001f) {
            lightPaint.setAlpha((int) (0xFF * LIGHT_ALPHA * light));
            canvas.drawCircle(cx, cy, r, lightPaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
