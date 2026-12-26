package org.telegram.ui.Components.glass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/**
 * A pane of liquid glass for buttons, keys and fields: an even film and the lit edge of
 * the glass settings. Lights up while pressed.
 */
public class GlassPillDrawable extends Drawable {

    private final RectF rect = new RectF();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim rim = new GlassRim();
    private boolean dark = true;
    private boolean pressed;
    private int alpha = 255;

    public GlassPillDrawable setDark(boolean value) {
        if (dark != value) {
            dark = value;
            invalidateSelf();
        }
        return this;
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
        if (nowPressed != pressed) {
            pressed = nowPressed;
            invalidateSelf();
            return true;
        }
        return false;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        rect.set(b);
        final float a = alpha / 255f, r = Math.min(rect.width(), rect.height()) / 2f;
        fillPaint.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? (pressed ? 0.26f : 0.13f) : (pressed ? 0.95f : 0.72f)) * a));
        canvas.drawRoundRect(rect, r, r, fillPaint);
        rim.draw(canvas, rect, Theme.multAlpha(GlassConfig.barRim(dark), a), AndroidUtilities.dpf2(1f));
    }

    @Override
    public void setAlpha(int value) {
        alpha = value;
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
