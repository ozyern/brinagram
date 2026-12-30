package org.telegram.ui.Components.glass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.ui.ActionBar.Theme;

/** A tinted plate with the same border as the glass surfaces, for controls that have nothing to blur. */
public class GlassFieldDrawable extends Drawable {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassFrame frame = new GlassFrame();
    private final RectF rect = new RectF();
    private final float radius, frameAlpha;
    private final int color;
    private final boolean dark;
    private int alpha = 255;

    public GlassFieldDrawable(float radius, int color, boolean dark, float frameAlpha) {
        this.radius = radius;
        this.color = color;
        this.dark = dark;
        this.frameAlpha = frameAlpha;
    }

    public static GlassFieldDrawable field(float radius, boolean dark) {
        return new GlassFieldDrawable(radius, dark ? 0x24EBEBF5 : 0x0F20283A, dark, 0.6f);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (alpha == 0) {
            return;
        }
        rect.set(getBounds());
        final float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2f);
        fill.setColor(Theme.multAlpha(color, alpha / 255f));
        canvas.drawRoundRect(rect, r, r, fill);
        frame.draw(canvas, rect, r, dark, frameAlpha * alpha / 255f);
    }

    @Override
    public void setAlpha(int alpha) {
        if (this.alpha != alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
