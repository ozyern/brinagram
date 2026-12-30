package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.Nullable;

/** The materials of the call screen: frosted glass, lit silver and solid coloured glass, all lit from above. */
public final class CallGlass {

    public static final int[] CORAL = {0xFFF25A4E, 0xFFE8362B, 0xFFD92B20, 0xFFEE5548};
    public static final int[] EMERALD = {0xFF52D67B, 0xFF2FBF5B, 0xFF1FA64A, 0xFF4BCB72};
    private static final int[] SILVER = {0xF5FFFFFF, 0xEBF4F4F8, 0xEBE4E4EA, 0xF2F8F8FB};
    private static final float[] DEPTH = {0f, 0.14f, 0.86f, 1f};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint film = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF line = new RectF();
    private final Matrix matrix = new Matrix();
    private final Shader filmShader = new RadialGradient(0, 0, 1, new int[] {0x0AFFF0EA, 0x0CFFF0EA, 0x1EFFEAE2}, new float[] {0f, 0.78f, 1f}, Shader.TileMode.CLAMP);
    private final Shader edgeShader = new LinearGradient(0, 0, 0, 1, new int[] {0x6BFFF1EC, 0x1AFFF1EC, 0x0DFFF1EC, 0x42FFF1EC}, new float[] {0f, 0.34f, 0.68f, 1f}, Shader.TileMode.CLAMP);
    private @Nullable int[] solidColors;
    private @Nullable Shader solidShader;

    public CallGlass() {
        film.setShader(filmShader);
        edge.setStyle(Paint.Style.STROKE);
        edge.setShader(edgeShader);
    }

    public void frosted(Canvas canvas, @Nullable CallBackdropView backdrop, View host, float cx, float cy, float r) {
        final Shader tint = backdrop == null ? null : backdrop.tintFor(host);
        fill.setShader(tint);
        fill.setColor(tint != null ? 0xE0FFFFFF : 0x59101014);
        canvas.drawCircle(cx, cy, r, fill);
        matrix.setScale(r, r);
        matrix.postTranslate(cx, cy);
        filmShader.setLocalMatrix(matrix);
        canvas.drawCircle(cx, cy, r, film);
        line.set(cx - r, cy - r, cx + r, cy + r);
        sheen(canvas, line, r, 1f);
    }

    public void silver(Canvas canvas, RectF shape, float corner, float alpha) {
        solid(canvas, shape, corner, SILVER, alpha);
    }

    public void solid(Canvas canvas, RectF shape, float corner, int[] colors, float alpha) {
        if (solidColors != colors) {
            solidColors = colors;
            solidShader = new LinearGradient(0, 0, 0, 1, colors, DEPTH, Shader.TileMode.CLAMP);
            solid.setShader(solidShader);
        }
        matrix.setScale(1f, shape.height());
        matrix.postTranslate(0, shape.top);
        solidShader.setLocalMatrix(matrix);
        solid.setAlpha(Math.round(255 * alpha));
        canvas.drawRoundRect(shape, corner, corner, solid);
        sheen(canvas, shape, corner, alpha);
    }

    public void tinted(Canvas canvas, RectF shape, float corner, int color) {
        fill.setShader(null);
        fill.setColor(color);
        canvas.drawRoundRect(shape, corner, corner, fill);
    }

    public void sheen(Canvas canvas, RectF shape, float corner, float strength) {
        final float width = dpf2(0.75f), inset = width / 2f;
        matrix.setScale(1f, Math.max(1f, shape.height()));
        matrix.postTranslate(0, shape.top);
        edgeShader.setLocalMatrix(matrix);
        edge.setStrokeWidth(width);
        edge.setAlpha(Math.round(255 * strength));
        canvas.drawRoundRect(shape.left + inset, shape.top + inset, shape.right - inset, shape.bottom - inset, corner - inset, corner - inset, edge);
    }
}
