package org.telegram.ui.Components.glass;

import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import org.telegram.ui.ActionBar.Theme;

/** The borderless highlight behind a selected tab on dark glass. */
public final class ActiveTabFill {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private LinearGradient shader;
    private float top = Float.NaN, height, strength = -1f;
    private int tint;

    public Paint paint(RectF rect) {
        final float wanted = GlassConfig.puckOpacity / GlassConfig.DEFAULT_PUCK_OPACITY;
        if (shader == null || strength != wanted || tint != GlassConfig.puckColor) {
            strength = wanted;
            tint = GlassConfig.puckColor;
            final int fill = GlassConfig.lensFill(true);
            shader = tint != 0
                ? new LinearGradient(0, 0, 0, 1, fill, fill, Shader.TileMode.CLAMP)
                : new LinearGradient(0, 0, 0, 1, Theme.multAlpha(SmokedGlass.LENS_TOP, strength), Theme.multAlpha(SmokedGlass.LENS_BOTTOM, strength), Shader.TileMode.CLAMP);
            paint.setShader(shader);
            top = Float.NaN;
        }
        if (top != rect.top || height != rect.height()) {
            top = rect.top;
            height = rect.height();
            matrix.setScale(1f, height);
            matrix.postTranslate(0, top);
            shader.setLocalMatrix(matrix);
        }
        return paint;
    }
}
