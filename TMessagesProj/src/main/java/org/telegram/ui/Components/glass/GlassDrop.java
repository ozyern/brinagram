package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.os.Build;

import androidx.annotation.RequiresApi;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;

public final class GlassDrop {

    private RenderNode node;
    private LiquidGlassEffect effect;
    private LiquidGlassEffect.Optics optics;

    private final Path path = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim rim = new GlassRim();

    public static boolean refracts(Canvas canvas) {
        return GlassConfig.shaders() && GlassConfig.enabled() && GlassConfig.barsEnabled
            && GlassConfig.style == GlassConfig.STYLE_LIQUID && canvas.isHardwareAccelerated();
    }

    public void drawThumb(Canvas canvas, RectF rect, int solid, float amount, boolean dark, Runnable backdrop) {
        final float r = Math.min(rect.width(), rect.height()) / 2f;
        path.rewind();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        final float opacity = (solid >>> 24) / 255f;

        canvas.save();
        GlassMetrics.clipOut(canvas, path);
        SoftShadow.draw(canvas, rect, r, dpf2(4), 0, dpf2(1.5f), Theme.multAlpha(0x33000000, opacity));
        canvas.restore();

        if (amount > 0.001f) {
            final int film = Theme.multAlpha(0xFFFFFFFF, (dark ? 0.06f : 0.12f) * amount);
            if (!drawLens(canvas, rect, amount, opacity, dpf2(10), dpf2(14), film, backdrop)) {
                fill.setColor(film);
                canvas.drawRoundRect(rect, r, r, fill);
            }
            rim.draw(canvas, rect, Theme.multAlpha(GlassConfig.rimColor(), 0.7f * amount * opacity), dpf2(1));
        }
        if (amount < 0.999f) {
            fill.setColor(Theme.multAlpha(solid, 1f - amount));
            canvas.drawRoundRect(rect, r, r, fill);
        }
    }

    public boolean drawLens(Canvas canvas, RectF rect, float amount, float alpha, float edge, float bend, int film, Runnable backdrop) {
        return drawLens(canvas, rect, Math.min(rect.width(), rect.height()) / 2f, amount, alpha, edge, bend, film, 0.5f, backdrop);
    }

    public boolean drawLens(Canvas canvas, RectF rect, float corner, float amount, float alpha, float edge, float bend, int film, float rimStrength, Runnable backdrop) {
        if (Build.VERSION.SDK_INT < 33 || !refracts(canvas) || rect.isEmpty()) {
            return false;
        }
        drawLensImpl(canvas, rect, corner, amount, alpha, edge, bend, film, rimStrength, backdrop);
        return true;
    }

    @RequiresApi(api = 33)
    private void drawLensImpl(Canvas canvas, RectF rect, float corner, float amount, float alpha, float edge, float bend, int film, float rimStrength, Runnable backdrop) {
        if (node == null) {
            node = new RenderNode("glassDrop");
            effect = new LiquidGlassEffect(node);
            optics = new LiquidGlassEffect.Optics();
        }
        // Rounded up in steps so that a stretching drop does not reallocate its buffers every frame.
        final int step = dp(16);
        final int width = ((int) Math.ceil(rect.width()) / step + 2) * step;
        final int height = ((int) Math.ceil(rect.height()) / step + 2) * step;
        final int left = (int) Math.floor(rect.centerX() - width / 2f), top = (int) Math.floor(rect.centerY() - height / 2f);

        node.setPosition(0, 0, width, height);
        final RecordingCanvas c = node.beginRecording(width, height);
        c.translate(-left, -top);
        recording = c;
        try {
            backdrop.run();
        } finally {
            recording = null;
            node.endRecording();
        }
        node.setAlpha(alpha);

        final float half = Math.min(rect.width(), rect.height()) / 2f;
        optics.lensHeight = Math.min(edge * GlassConfig.lensHeightRatio(), half * 0.85f) * amount;
        optics.lensAmount = bend * GlassConfig.lensAmountRatio() * amount;
        optics.dispersion = GlassConfig.chromaticAberration ? 0.8f : 0.25f;
        optics.film = film;
        optics.rim = Theme.multAlpha(GlassConfig.rimColor(), rimStrength * Math.min(1f, GlassConfig.rimRatio()) * amount);
        optics.rimWidth = dpf2(0.75f);
        effect.update(rect.centerX() - left, rect.centerY() - top, rect.width(), rect.height(), corner, corner, corner, corner, optics, null);

        path.rewind();
        path.addRoundRect(rect, corner, corner, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(path);
        canvas.translate(left, top);
        canvas.drawRenderNode(node);
        canvas.restore();
    }

    private Canvas recording;

    public Canvas canvas() {
        return recording;
    }
}
