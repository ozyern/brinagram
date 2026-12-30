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
    private static final int[] DARK_RIM = {0x5CFFFFFF, 0x14FFFFFF, 0x2EFFFFFF};
    private static final float[] STOPS = {0f, 0.55f, 1f};
    private static final int LIGHT_EDGE = 0x21000000, DARK_EDGE = 0x1FFFFFFF;

    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF line = new RectF();
    private final Matrix matrix = new Matrix();
    private LinearGradient light;
    private boolean lightIsDark;
    private float top = Float.NaN, height;

    public GlassFrame() {
        edge.setStyle(Paint.Style.STROKE);
        rim.setStyle(Paint.Style.STROKE);
    }

    public void draw(Canvas canvas, RectF rect, float radius, boolean dark, float alpha) {
        if (alpha <= 0f || rect.isEmpty()) {
            return;
        }
        if (light == null || lightIsDark != dark) {
            lightIsDark = dark;
            light = new LinearGradient(0, 0, 0, 1, dark ? DARK_RIM : LIGHT_RIM, STOPS, Shader.TileMode.CLAMP);
            rim.setShader(light);
            top = Float.NaN;
        }
        if (top != rect.top || height != rect.height()) {
            top = rect.top;
            height = rect.height();
            matrix.setScale(1f, height);
            matrix.postTranslate(0, top);
            light.setLocalMatrix(matrix);
        }
        final float hairline = Math.max(1f, dpf2(0.5f)), width = dpf2(0.85f);
        edge.setStrokeWidth(hairline);
        edge.setColor(Theme.multAlpha(GlassConfig.highContrast ? (dark ? 0xCCFFFFFF : 0x99000000) : dark ? DARK_EDGE : LIGHT_EDGE, alpha));
        line.set(rect);
        line.inset(hairline / 2f, hairline / 2f);
        canvas.drawRoundRect(line, radius - hairline / 2f, radius - hairline / 2f, edge);

        final float inset = hairline + width / 2f;
        rim.setStrokeWidth(width);
        rim.setAlpha(Math.round(255 * Math.min(1f, alpha * Math.min(1f, GlassConfig.rimRatio()))));
        line.set(rect);
        line.inset(inset, inset);
        canvas.drawRoundRect(line, radius - inset, radius - inset, rim);
    }
}
