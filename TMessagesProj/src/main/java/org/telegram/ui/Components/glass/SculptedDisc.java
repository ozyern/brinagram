package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A solid accent disc lit from above: a soft body gradient and a sheen that fades out by its middle. */
public final class SculptedDisc extends Drawable {

    private static final int TOP = 0xFF3D9FFF, BODY = 0xFF0A84FF, BOTTOM = 0xFF0071E6;

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SculptedDisc() {
        sheen.setStyle(Paint.Style.STROKE);
        sheen.setStrokeWidth(dpf2(0.75f));
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        body.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom, new int[] {TOP, BODY, BOTTOM}, new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        sheen.setShader(new LinearGradient(0, bounds.top, 0, bounds.exactCenterY(), 0x8CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        final float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), radius, body);
        canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), radius - sheen.getStrokeWidth() / 2f, sheen);
    }

    @Override
    public void setAlpha(int alpha) {
        body.setAlpha(alpha);
        sheen.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        body.setColorFilter(filter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
