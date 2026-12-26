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

/**
 * A small pill of real glass over something its host can draw again: the thumb of a switch or slider,
 * the selection of a tab strip. What lies under it goes through the same lens as the dock's drop, and
 * follows the same settings.
 */
public final class GlassDrop {

    private RenderNode node;
    private LiquidGlassEffect effect;
    private LiquidGlassEffect.Optics optics;

    private final Path path = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim rim = new GlassRim();

    /** Whether this canvas can bend what it shows. */
    public static boolean refracts(Canvas canvas) {
        return GlassConfig.shaders() && GlassConfig.enabled() && GlassConfig.barsEnabled
            && GlassConfig.style == GlassConfig.STYLE_LIQUID && canvas.isHardwareAccelerated();
    }

    /**
     * A control's thumb: {@code solid} at rest, clearing into glass as {@code amount} goes to 1.
     *
     * @param backdrop draws what lies under the thumb, in the canvas's coordinates
     */
    public void drawThumb(Canvas canvas, RectF rect, int solid, float amount, boolean dark, Runnable backdrop) {
        final float r = Math.min(rect.width(), rect.height()) / 2f;
        path.rewind();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        final float opacity = (solid >>> 24) / 255f;

        canvas.save();
        LiquidGlassStyle.clipOut(canvas, path);
        shadow.setColor(Theme.multAlpha(0x0D000000, opacity));
        shadow.setShadowLayer(dpf2(4), 0, dpf2(1.5f), Theme.multAlpha(0x33000000, opacity));
        canvas.drawRoundRect(rect, r, r, shadow);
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

    /** Draws {@code backdrop} bent through the pill, or returns false where there is no lens. */
    public boolean drawLens(Canvas canvas, RectF rect, float amount, float alpha, float edge, float bend, int film, Runnable backdrop) {
        if (Build.VERSION.SDK_INT < 33 || !refracts(canvas) || rect.isEmpty()) {
            return false;
        }
        drawLensImpl(canvas, rect, amount, alpha, edge, bend, film, backdrop);
        return true;
    }

    @RequiresApi(api = 33)
    private void drawLensImpl(Canvas canvas, RectF rect, float amount, float alpha, float edge, float bend, int film, Runnable backdrop) {
        if (node == null) {
            node = new RenderNode("glassDrop");
            effect = new LiquidGlassEffect(node);
            optics = new LiquidGlassEffect.Optics();
        }
        // in steps, so a stretching drop does not get new buffers on every frame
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
        optics.rim = Theme.multAlpha(GlassConfig.rimColor(), 0.5f * Math.min(1f, GlassConfig.rimRatio()) * amount);
        optics.rimWidth = dpf2(0.75f);
        effect.update(rect.centerX() - left, rect.centerY() - top, rect.width(), rect.height(), half, half, half, half, optics, null);

        path.rewind();
        path.addRoundRect(rect, half, half, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(path);
        canvas.translate(left, top);
        canvas.drawRenderNode(node);
        canvas.restore();
    }

    private Canvas recording;

    /** Inside a backdrop: the canvas to draw it on. */
    public Canvas canvas() {
        return recording;
    }
}
