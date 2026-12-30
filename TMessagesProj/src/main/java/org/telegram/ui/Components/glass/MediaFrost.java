package org.telegram.ui.Components.glass;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import org.telegram.messenger.ImageReceiver;

import java.lang.ref.WeakReference;

/** Frosted capsule over a photo. The blur is a tiny copy of the photo stretched back, made once per photo. */
public final class MediaFrost {

    private static final int STEP = 48, TINY = 10;
    private static final int VEIL = 0x8C0E1014, LIFT = 0x14FFFFFF;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private WeakReference<Bitmap> source;
    private BitmapShader shader;
    private float sourceWidth, sourceHeight;

    public boolean draw(Canvas canvas, ImageReceiver image, RectF rect, float radius, float alpha) {
        final Bitmap bitmap = image.getAnimation() != null ? image.getThumbBitmap() : image.getBitmap();
        if (bitmap == null || bitmap.isRecycled() || bitmap.getConfig() != Bitmap.Config.ARGB_8888 && bitmap.getConfig() != Bitmap.Config.RGB_565 || image.getOrientation() != 0) {
            return false;
        }
        if (source == null || source.get() != bitmap) {
            source = new WeakReference<>(bitmap);
            final Bitmap small = Bitmap.createScaledBitmap(bitmap, STEP, STEP, true);
            shader = new BitmapShader(Bitmap.createScaledBitmap(small, TINY, TINY, true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            sourceWidth = bitmap.getWidth();
            sourceHeight = bitmap.getHeight();
        }
        final float scale = Math.max(image.getImageWidth() / sourceWidth, image.getImageHeight() / sourceHeight);
        final float width = sourceWidth * scale, height = sourceHeight * scale;
        matrix.setScale(width / TINY, height / TINY);
        matrix.postTranslate(image.getCenterX() - width / 2f, image.getCenterY() - height / 2f);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        paint.setAlpha(Math.round(255 * alpha));
        canvas.drawRoundRect(rect, radius, radius, paint);
        tint.setColor(VEIL);
        tint.setAlpha(Math.round((VEIL >>> 24) * alpha));
        canvas.drawRoundRect(rect, radius, radius, tint);
        tint.setColor(LIFT);
        tint.setAlpha(Math.round((LIFT >>> 24) * alpha));
        canvas.drawRoundRect(rect, radius, radius, tint);
        return true;
    }
}
