package org.telegram.ui.Components.glass;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A single-colour icon rasterized once: a vector is rendered and uploaded again whenever its tint changes, so blending one costs that every frame. */
public final class StencilDrawable extends Drawable {

    private final Bitmap mask;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private StencilDrawable(Bitmap mask) {
        this.mask = mask;
    }

    public static Drawable of(@NonNull Context context, @DrawableRes int icon) {
        final Drawable source = context.getDrawable(icon);
        if (source == null || source.getIntrinsicWidth() <= 0 || source.getIntrinsicHeight() <= 0) {
            return source;
        }
        final Bitmap mask = Bitmap.createBitmap(source.getIntrinsicWidth(), source.getIntrinsicHeight(), Bitmap.Config.ALPHA_8);
        source.setBounds(0, 0, mask.getWidth(), mask.getHeight());
        source.draw(new Canvas(mask));
        return new StencilDrawable(mask);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        canvas.drawBitmap(mask, null, getBounds(), paint);
    }

    @Override
    public void setAlpha(int alpha) {
        if (paint.getAlpha() != alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        if (paint.getColorFilter() != filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }
    }

    @Override
    public int getIntrinsicWidth() {
        return mask.getWidth();
    }

    @Override
    public int getIntrinsicHeight() {
        return mask.getHeight();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
