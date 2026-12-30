package org.telegram.ui.Brinagram.camera;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;

import androidx.exifinterface.media.ExifInterface;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;

/** Saves what the sensor gave as it is, and only recompresses when the picture has to be cut, flipped or marked. */
final class CameraPhotoWriter {

    private static final String[] KEPT = {
        ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE
    };

    private CameraPhotoWriter() {}

    /** @param aspect long side over short side, or 0 to keep the frame */
    static void write(byte[] jpeg, File file, float aspect, boolean mirror, boolean mark) throws Exception {
        final BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
        final int longest = Math.max(bounds.outWidth, bounds.outHeight), shortest = Math.min(bounds.outWidth, bounds.outHeight);
        final boolean cut = aspect > 0 && Math.abs(longest / (float) shortest - aspect) > 0.03f;
        if (!cut && !mirror && !mark) {
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(jpeg);
            }
            return;
        }
        final ExifInterface from = new ExifInterface(new ByteArrayInputStream(jpeg));
        final Matrix matrix = new Matrix();
        matrix.postRotate(from.getRotationDegrees());
        if (mirror) {
            matrix.postScale(-1f, 1f);
        }
        int w = bounds.outWidth, h = bounds.outHeight;
        if (cut) {
            final int keepLong = Math.min(longest, Math.round(shortest * aspect)), keepShort = Math.min(shortest, Math.round(longest / aspect));
            w = bounds.outWidth >= bounds.outHeight ? keepLong : keepShort;
            h = bounds.outWidth >= bounds.outHeight ? keepShort : keepLong;
        }
        final Bitmap whole = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        Bitmap result = Bitmap.createBitmap(whole, (whole.getWidth() - w) / 2, (whole.getHeight() - h) / 2, w, h, matrix, true);
        if (result != whole) {
            whole.recycle();
        }
        if (mark) {
            if (!result.isMutable()) {
                final Bitmap copy = result.copy(Bitmap.Config.ARGB_8888, true);
                result.recycle();
                result = copy;
            }
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            final float size = Math.min(result.getWidth(), result.getHeight()) * 0.03f;
            paint.setTypeface(AndroidUtilities.semibold());
            paint.setTextSize(size);
            paint.setColor(0xE6FFFFFF);
            paint.setShadowLayer(size * 0.2f, 0, size * 0.04f, 0x66000000);
            new Canvas(result).drawText(LocaleController.getString(R.string.BrinaCameraMark), size * 1.4f, result.getHeight() - size * 1.5f, paint);
        }
        try (FileOutputStream out = new FileOutputStream(file)) {
            result.compress(Bitmap.CompressFormat.JPEG, 95, out);
        }
        result.recycle();
        final ExifInterface to = new ExifInterface(file.getAbsolutePath());
        for (String tag : KEPT) {
            final String value = from.getAttribute(tag);
            if (value != null) {
                to.setAttribute(tag, value);
            }
        }
        to.saveAttributes();
    }
}
