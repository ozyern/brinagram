package org.telegram.ui.Components.glass;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.LauncherIconController;

/** A logo as a field of dots. Draws them without a lens on phones that have no runtime shaders. */
final class LogoDots {

    static final int SIZE = 256;
    /** The dots along two units of the floor, and how much of the floor the whole picture takes. */
    static final float CELL = 2f / 116f, SPAN = 0.355f * 3f;
    static final float PICTURE = 1536f;
    static final int BASE = 0xFF1C1310, BASE_POWDER = 0xFF76B5F3, ACCENT = 0xFFD2243F;

    private static final float PLAIN_SPAN = 1.5f, PLAIN_WIDTH_DP = 216f;
    private static final int PLAIN_DOTS = 41;

    final LogoMotion.Shape shape;
    final LogoMotion motion = new LogoMotion();
    final int ink, base, faint;
    final float faintStrength;
    final Bitmap mark = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] pixels;

    LogoDots(@NonNull Context context, @NonNull LauncherIconController.LauncherIcon icon) {
        shape = icon.shape;
        ink = icon.ink;
        base = baseOf(icon);
        faint = icon.powder ? 0xFFFFFFFF : ink;
        faintStrength = icon.powder ? 0.38f : 0.16f;
        final Canvas canvas = new Canvas(mark);
        stamp(context, canvas, shape.mark, ink);
        if (shape.accent != 0) {
            stamp(context, canvas, shape.accent, ACCENT);
        }
    }

    static int baseOf(LauncherIconController.LauncherIcon icon) {
        return icon.powder ? BASE_POWDER : BASE;
    }

    private static void stamp(Context context, Canvas canvas, int res, int color) {
        final Drawable drawable = context.getDrawable(res).mutate();
        drawable.setTint(color);
        drawable.setBounds(0, 0, SIZE, SIZE);
        drawable.draw(canvas);
    }

    /** Reads the picture back, which the shader does not need. */
    void preparePlain() {
        pixels = new int[SIZE * SIZE];
        mark.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
    }

    void drawPlain(Canvas canvas, float width, float height, float t) {
        motion.at(shape, t);
        final float side = AndroidUtilities.dpf2(PLAIN_WIDTH_DP), cell = side / PLAIN_DOTS;
        final float fade = LogoMotion.smooth(0f, 0.2f, t);
        final float scale = SPAN / PLAIN_SPAN;
        for (int row = 0; row < PLAIN_DOTS; row++) {
            final float y = (row + 0.5f) / PLAIN_DOTS * 2f - 1f;
            for (int col = 0; col < PLAIN_DOTS; col++) {
                final float x = (col + 0.5f) / PLAIN_DOTS * 2f - 1f;
                if (x * x * x * x + y * y * y * y > 1f) {
                    continue;
                }
                final float u = 0.5f + (x / 2f - motion.moveX / scale / PLAIN_SPAN) / motion.zoom / PLAIN_SPAN;
                final float v = 0.5f + (y / 2f + motion.moveY / scale / PLAIN_SPAN) / motion.zoom / PLAIN_SPAN;
                final int color = colorAt(u, v);
                final float amount = (color >>> 24) / 255f * unrolled(u, v);
                final float k = LogoMotion.smooth(0.12f, 0.8f, amount);
                final float radius = (0.13f + 0.33f * k) * cell;
                paint.setColor(k > 0.5f ? color | 0xFF000000 : faint);
                paint.setAlpha((int) (255 * fade * (faintStrength + (1f - faintStrength) * k)));
                canvas.drawCircle(width / 2f + x * side / 2f, height / 2f + y * side / 2f, radius, paint);
            }
        }
    }

    private int colorAt(float u, float v) {
        final int px = Math.max(0, Math.min(SIZE - 1, (int) (u * SIZE))), py = Math.max(0, Math.min(SIZE - 1, (int) (v * SIZE)));
        final int color = pixels[py * SIZE + px];
        if (motion.lid > 0f && (shut(u, v, 730f, 1005f) || shut(u, v, 1068f, 810f))) {
            return ink;
        }
        return color;
    }

    private boolean shut(float u, float v, float eyeX, float eyeY) {
        final float dx = u * PICTURE - eyeX, dy = v * PICTURE - eyeY;
        return dx * dx + dy * dy < 105f * 105f && dy < -95f + 190f * motion.lid;
    }

    private float unrolled(float u, float v) {
        if (motion.wipe >= LogoMotion.UNROLLED) {
            return 1f;
        }
        float turn = (float) ((Math.atan2(v * PICTURE - 830f, u * PICTURE - 880f) - 1.9478) / (2 * Math.PI));
        turn -= (float) Math.floor(turn);
        return 1f - LogoMotion.smooth(motion.wipe - 0.12f, motion.wipe, turn);
    }
}
