package org.telegram.ui.setup;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;

public final class SetupCardDrawable extends Drawable {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;

    public SetupCardDrawable(int radiusDp) {
        radius = AndroidUtilities.dp(radiusDp);
        fill.setColor(SetupStyle.card());
        rim.setStyle(Paint.Style.STROKE);
        setFocus(0f);
    }

    public void setFocus(float focus) {
        rim.setStrokeWidth(AndroidUtilities.dpf2(0.7f + 0.9f * focus));
        rim.setColor(androidx.core.graphics.ColorUtils.blendARGB(SetupStyle.cardRim(), SetupStyle.accent(), focus));
        invalidateSelf();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final float r = Math.min(radius, getBounds().height() / 2f), inset = rim.getStrokeWidth() / 2f;
        rect.set(getBounds());
        canvas.drawRoundRect(rect, r, r, fill);
        rect.inset(inset, inset);
        canvas.drawRoundRect(rect, r - inset, r - inset, rim);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
