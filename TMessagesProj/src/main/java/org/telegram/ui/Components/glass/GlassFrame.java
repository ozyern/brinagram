package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import org.telegram.ui.ActionBar.Theme;

/** The border of a glass surface: a fine edge that holds its shape and a lit rim just inside. */
public final class GlassFrame {

    private static final int[] LIGHT_RIM = {0xFFFFFFFF, 0x99FFFFFF, 0xE6FFFFFF};
    private static final float[] STOPS = {0f, 0.55f, 1f};
    private static final int LIGHT_EDGE = 0x12000000;

    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF line = new RectF();
    private final Matrix matrix = new Matrix();
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient light, hollow;
    private boolean lightIsDark;
    private float left, top = Float.NaN, width, height;
    private final float[] tilt = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    public GlassFrame() {
        edge.setStyle(Paint.Style.STROKE);
        rim.setStyle(Paint.Style.STROKE);
        shade.setStyle(Paint.Style.STROKE);
    }

    public void draw(Canvas canvas, RectF rect, float radius, boolean dark, float alpha) {
        if (alpha <= 0f || rect.isEmpty()) {
            return;
        }
        if (light == null || lightIsDark != dark) {
            lightIsDark = dark;
            light = dark
                ? new LinearGradient(0, 0, 0, 1, SmokedGlass.SHEEN, SmokedGlass.SHEEN_STOPS, Shader.TileMode.CLAMP)
                : new LinearGradient(0, 0, 0, 1, LIGHT_RIM, STOPS, Shader.TileMode.CLAMP);
            rim.setShader(light);
            if (dark && hollow == null) {
                hollow = new LinearGradient(0, 0, 0, SmokedGlass.SHADE_REACH, SmokedGlass.INNER_SHADE, SmokedGlass.INNER_SHADE & 0xFFFFFF, Shader.TileMode.CLAMP);
                shade.setShader(hollow);
            }
            top = Float.NaN;
        }
        if (top != rect.top || left != rect.left || height != rect.height() || width != rect.width()) {
            top = rect.top;
            left = rect.left;
            height = rect.height();
            width = rect.width();
            tilt[Matrix.MSCALE_X] = width;
            tilt[Matrix.MTRANS_X] = left;
            tilt[Matrix.MSKEW_Y] = dark ? -SmokedGlass.SHEEN_TILT * height : 0f;
            tilt[Matrix.MSCALE_Y] = height;
            tilt[Matrix.MTRANS_Y] = top;
            matrix.setValues(tilt);
            light.setLocalMatrix(matrix);
            if (dark) {
                hollow.setLocalMatrix(matrix);
            }
        }
        if (dark && !GlassConfig.highContrast) {
            final float sheen = dpf2(0.7f), depth = dpf2(0.6f);
            shade.setStrokeWidth(depth);
            shade.setAlpha(Math.round(255 * alpha));
            strokeInside(canvas, rect, radius, sheen + depth / 2f, shade);
            rim.setStrokeWidth(sheen);
            rim.setAlpha(Math.round(255 * Math.min(1f, alpha * Math.min(1.4f, GlassConfig.rimRatio()))));
            strokeInside(canvas, rect, radius, sheen / 2f, rim);
            return;
        }
        final float hairline = Math.max(1f, dpf2(0.5f)), rimWidth = dpf2(0.85f);
        edge.setStrokeWidth(hairline);
        edge.setColor(Theme.multAlpha(GlassConfig.highContrast ? (dark ? 0xCCFFFFFF : 0x99000000) : LIGHT_EDGE, alpha));
        strokeInside(canvas, rect, radius, hairline / 2f, edge);
        rim.setStrokeWidth(rimWidth);
        rim.setAlpha(Math.round(255 * Math.min(1f, alpha * Math.min(1f, GlassConfig.rimRatio()))));
        strokeInside(canvas, rect, radius, hairline + rimWidth / 2f, rim);
    }

    private void strokeInside(Canvas canvas, RectF rect, float radius, float inset, Paint paint) {
        line.set(rect);
        line.inset(inset, inset);
        final float r = Math.max(0f, radius - inset);
        canvas.drawRoundRect(line, r, r, paint);
    }
}
