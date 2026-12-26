package org.telegram.ui.Components.voip;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.AvatarDrawable;

/** The call's background: the other person's photo, blurred past recognition and darkened towards the top. */
public class CallPhotoView extends View {

    private static final long FADE_MS = 350;

    private final ImageReceiver receiver = new ImageReceiver(this);
    private final AvatarDrawable avatar = new AvatarDrawable();
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final RectF bounds = new RectF();
    private Bitmap plain, photo;
    private long photoSince;

    public CallPhotoView(Context context, int account, TLRPC.User user) {
        super(context);
        avatar.setInfo(user);
        receiver.setCurrentAccount(account);
        receiver.setDelegate((imageReceiver, set, thumb, memCache) -> updatePhoto());
        receiver.setImage(ImageLocation.getForUserOrChat(account, user, ImageLocation.TYPE_BIG), "100_100",
            ImageLocation.getForUserOrChat(account, user, ImageLocation.TYPE_SMALL), "50_50", null, 0, null, user, 0);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        receiver.onAttachedToWindow();
        updatePhoto();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        receiver.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        shade.setShader(new LinearGradient(0, 0, 0, h,
            new int[] {0xF2000000, 0xC7000000, 0x73000000, 0x8C000000, 0xC7000000},
            new float[] {0f, 0.22f, 0.55f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        plain = null;
        updatePhoto();
    }

    private void updatePhoto() {
        if (getWidth() == 0 || getHeight() == 0) {
            return;
        }
        final Bitmap source = receiver.getBitmap();
        final Bitmap blurred = source == null || source.isRecycled() ? null : blur(source);
        if (blurred != null) {
            if (photo == null) {
                photoSince = System.currentTimeMillis();
            }
            photo = blurred;
        }
        invalidate();
    }

    /** Blurred small, enlarged and blurred again: soft at any screen size, on every Android version. */
    private Bitmap blur(Bitmap source) {
        try {
            final int w = 54, h = Math.max(1, Math.round(54f * getHeight() / getWidth()));
            final Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(small);
            final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            if (source != null) {
                final Bitmap soft = source.getConfig() == Bitmap.Config.ARGB_8888 || source.getConfig() == Bitmap.Config.RGB_565
                    ? source : source.copy(Bitmap.Config.ARGB_8888, false);
                final ColorMatrix vivid = new ColorMatrix();
                vivid.setSaturation(1.35f);
                paint.setColorFilter(new ColorMatrixColorFilter(vivid));
                final float scale = Math.max(w / (float) soft.getWidth(), h / (float) soft.getHeight());
                final float dw = soft.getWidth() * scale, dh = soft.getHeight() * scale;
                bounds.set((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f);
                canvas.drawBitmap(soft, null, bounds, paint);
            } else {
                // no photo: the colors of the initials
                paint.setShader(new LinearGradient(0, 0, w, h, avatar.getColor(), avatar.getColor2(), Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
            }
            Utilities.stackBlurBitmap(small, 7);
            final Bitmap large = Bitmap.createScaledBitmap(small, w * 4, h * 4, true);
            Utilities.stackBlurBitmap(large, 12);
            return large;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float in = photo == null ? 0f : Math.min(1f, (System.currentTimeMillis() - photoSince) / (float) FADE_MS);
        if (in < 1f) {
            if (plain == null) {
                plain = blur(null);
            }
            drawBitmap(canvas, plain, 1f);
        }
        drawBitmap(canvas, photo, in);
        canvas.drawRect(0, 0, getWidth(), getHeight(), shade);
        if (photo != null && in < 1f) {
            invalidate();
        }
    }

    private void drawBitmap(Canvas canvas, Bitmap bitmap, float alpha) {
        if (bitmap != null && alpha > 0f) {
            bitmapPaint.setAlpha(Math.round(255 * alpha));
            bounds.set(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(bitmap, null, bounds, bitmapPaint);
        }
    }
}
