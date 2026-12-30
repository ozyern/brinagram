package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import androidx.core.graphics.ColorUtils;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.SparseArray;

import org.telegram.ui.ActionBar.Theme;

/** Depth and edge light for the small capsules that float in a chat: dates, notices and side buttons. UI thread only. */
public final class ServiceCapsule {

    private static final int PEARL = 0xFFF3F5F8, SMOKE = 0xFF232529;
    private static final int PEARL_INK = 0xFF2A2E35, SMOKE_INK = 0xFFEDEEF1;
    private static final int MAX_CACHED_HEIGHTS = 12;

    private static final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final SparseArray<Shader> pearlLight = new SparseArray<>(), smokeLight = new SparseArray<>();
    private static final RectF tmp = new RectF();

    static {
        edge.setStyle(Paint.Style.STROKE);
        light.setStyle(Paint.Style.STROKE);
    }

    private ServiceCapsule() {}

    public static int fill(boolean dark) {
        return dark ? SMOKE : PEARL;
    }

    public static int ink(boolean dark) {
        return dark ? SMOKE_INK : PEARL_INK;
    }

    /** Opacity of the black veil that keeps white text at a 4.5:1 contrast over a blurred wallpaper of this luminance. */
    public static int veilAlpha(float luminance) {
        final float allowed = 0.183f;
        return luminance <= allowed ? 0 : Math.round(255f * (1f - (float) Math.pow(allowed / luminance, 1 / 2.2f)));
    }

    public static void drawShadow(Canvas canvas, RectF rect, float radius, boolean dark, float alpha) {
        SoftShadow.draw(canvas, rect, radius, dpf2(4), 0, dpf2(1), Theme.multAlpha(dark ? 0x59000000 : 0x26283246, alpha));
        body.setColor(Theme.multAlpha(fill(dark), alpha));
        canvas.drawRoundRect(rect, radius, radius, body);
    }

    public static void drawRim(Canvas canvas, RectF rect, float radius, boolean dark, float alpha) {
        final float width = dpf2(0.66f);
        edge.setStrokeWidth(width);
        edge.setColor(Theme.multAlpha(dark ? 0x66000000 : 0x1A3C485C, alpha));
        canvas.drawRoundRect(rect, radius, radius, edge);

        canvas.save();
        canvas.translate(0, rect.top);
        tmp.set(rect.left + width, width, rect.right - width, rect.height() - width);
        prepareLight(Math.round(rect.height()), dark, alpha, width);
        canvas.drawRoundRect(tmp, radius - width, radius - width, light);
        canvas.restore();
    }

    public static void drawRim(Canvas canvas, Path path, float top, float bottom, boolean dark, float alpha) {
        final float width = dpf2(0.66f);
        edge.setStrokeWidth(width);
        edge.setColor(Theme.multAlpha(dark ? 0x66000000 : 0x1A3C485C, alpha));
        canvas.drawPath(path, edge);
        light.setShader(null);
        light.setStrokeWidth(width * 2f);
        light.setColor(Theme.multAlpha(dark ? 0x1FFFFFFF : 0x99FFFFFF, alpha));
        canvas.save();
        canvas.clipPath(path);
        canvas.drawPath(path, light);
        canvas.restore();
    }

    public static int reactionFill(boolean dark, boolean chosen, int accent) {
        return chosen ? ColorUtils.setAlphaComponent(accent, dark ? 0x57 : 0x2B) : dark ? 0x1FFFFFFF : 0x0F1E2A3C;
    }

    public static int reactionInk(boolean dark, boolean chosen, int accent) {
        return chosen ? ColorUtils.blendARGB(accent | 0xFF000000, dark ? 0xFFFFFFFF : 0xFF000000, dark ? 0.6f : 0.4f) : dark ? 0xFFE9EBEF : 0xFF3B424C;
    }

    /** The rim of a reaction, with a glowing outline once the user has chosen it. */
    public static void drawReactionRim(Canvas canvas, RectF rect, float radius, boolean dark, boolean chosen, int accent, float alpha) {
        drawRim(canvas, rect, radius, dark, dark ? alpha * 0.7f : alpha);
        if (chosen) {
            edge.setStrokeWidth(dpf2(1f));
            edge.setColor(Theme.multAlpha(ColorUtils.setAlphaComponent(accent, dark ? 0xB3 : 0x8C), alpha));
            canvas.drawRoundRect(rect, radius, radius, edge);
        }
    }

    private static void prepareLight(int height, boolean dark, float alpha, float width) {
        final SparseArray<Shader> cache = dark ? smokeLight : pearlLight;
        Shader shader = cache.get(height);
        if (shader == null) {
            if (cache.size() >= MAX_CACHED_HEIGHTS) {
                cache.clear();
            }
            final int top = dark ? 0x47FFFFFF : 0xFFFFFFFF, middle = dark ? 0x0FFFFFFF : 0x40FFFFFF, bottom = dark ? 0x1FFFFFFF : 0xB3FFFFFF;
            shader = new LinearGradient(0, 0, 0, height, new int[] {top, middle, bottom}, null, Shader.TileMode.CLAMP);
            cache.put(height, shader);
        }
        light.setColor(0xFF000000);
        light.setShader(shader);
        light.setAlpha(Math.round(255 * alpha));
        light.setStrokeWidth(width);
    }
}
