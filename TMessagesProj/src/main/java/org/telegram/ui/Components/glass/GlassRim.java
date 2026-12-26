package org.telegram.ui.Components.glass;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;

import org.telegram.ui.ActionBar.Theme;

/**
 * The lit edge of a pill or disc as the glass shader draws it: light from the top left and its
 * reflection at the bottom right, fading where the edge turns away. For surfaces drawn without the
 * shader.
 */
public final class GlassRim {

    /** |dot(normal, light)|^3 every 45 degrees, clockwise from the right. */
    private static final float[] LIT = {0.354f, 1f, 0.354f, 0f, 0.354f, 1f, 0.354f, 0f, 0.354f};

    private final Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private int shaderColor;

    public GlassRim() {
        cap.setStyle(Paint.Style.STROKE);
        line.setStyle(Paint.Style.STROKE);
    }

    public void draw(Canvas canvas, RectF rect, int color, float width) {
        final float r = Math.min(rect.width(), rect.height()) / 2f - width / 2f;
        if (r <= 0f || color >>> 24 == 0) {
            return;
        }
        if (shaderColor != color) {
            shaderColor = color;
            final int[] colors = new int[LIT.length];
            for (int i = 0; i < colors.length; i++) {
                colors[i] = Theme.multAlpha(color, LIT[i]);
            }
            cap.setShader(new SweepGradient(0, 0, colors, null));
            line.setColor(colors[0]);
        }
        cap.setStrokeWidth(width);
        line.setStrokeWidth(width);
        final float left = rect.left + width / 2f + r, right = rect.right - width / 2f - r;
        final float top = rect.top + width / 2f + r, bottom = rect.bottom - width / 2f - r;
        arc.set(-r, -r, r, r);
        if (rect.width() >= rect.height()) {
            drawCap(canvas, right, top, -90);
            drawCap(canvas, left, top, 90);
            if (right > left) {
                canvas.drawLine(left, top - r, right, top - r, line);
                canvas.drawLine(left, top + r, right, top + r, line);
            }
        } else {
            drawCap(canvas, left, bottom, 0);
            drawCap(canvas, left, top, 180);
            canvas.drawLine(left - r, top, left - r, bottom, line);
            canvas.drawLine(left + r, top, left + r, bottom, line);
        }
    }

    private void drawCap(Canvas canvas, float cx, float cy, float start) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.drawArc(arc, start, 180, false, cap);
        canvas.restore();
    }
}
