package org.telegram.ui.Components.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import org.telegram.messenger.AndroidUtilities;

/**
 * The Fruitcake ground: crimson velvet lit from above, with knitted snowflakes set out on it in ivory and blush
 * dots. Ported from Exhale's FruitcakeBackdrop (GPL-3.0); here it is painted once per screen size and lies still.
 */
public final class FruitcakeGround {

    private FruitcakeGround() {}

    /** The chat background, for the screen held upright. */
    public static Bitmap screen() {
        final int a = AndroidUtilities.displaySize.x, b = AndroidUtilities.displaySize.y + AndroidUtilities.statusBarHeight;
        return paint(Math.max(1, Math.min(a, b)), Math.max(1, Math.max(a, b)), AndroidUtilities.density);
    }

    /** A picture for the theme list: the corner of the page around its largest flake. */
    public static Bitmap preview(int width, int height) {
        final Bitmap picture = Bitmap.createBitmap(Math.max(1, width), Math.max(1, height), Bitmap.Config.ARGB_8888);
        draw(new Canvas(picture), picture.getWidth(), picture.getHeight(), AndroidUtilities.density);
        return picture;
    }

    private static Bitmap paint(int width, int height, float density) {
        final Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        draw(new Canvas(picture), width, height, density);
        return picture;
    }

    private static void draw(Canvas canvas, float w, float h, float density) {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0f, h * 0.45f, 0f, h, new int[] {0xFF21050C, 0xFF1C040A, 0xFF160408}, null, Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        paint.setShader(new RadialGradient(w * 0.56f, -h * 0.04f, Math.max(w, h) * 0.74f,
            new int[] {0xFF460C18, 0xFF3C0A15, 0xFF2E0811, 0x6E2E0811, 0x002E0811},
            new float[] {0f, 0.22f, 0.41f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        paint.setShader(null);
        final DotGrid grid = DotGrid.page(w, h, density);
        for (int row = 0; row < grid.rows; row++) {
            for (int column = 0; column < grid.columns; column++) {
                final int color = grid.cells[row * grid.columns + column];
                if (color != 0) {
                    paint.setColor(color);
                    canvas.drawCircle(grid.centreX(column), grid.centreY(row), grid.radius, paint);
                }
            }
        }
    }
}
