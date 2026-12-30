package org.telegram.ui.Brinagram.calls;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import androidx.annotation.Nullable;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

/** The caller's photo as soft light behind the whole call, and the same light, thinner and brighter, for the glass on top of it. */
@SuppressLint("ViewConstructor")
public class CallBackdropView extends View {

    private static final long FADE_MS = 350;
    private static final int SMALL_WIDTH = 54, TINT_WIDTH = 9;

    private final ImageReceiver receiver = new ImageReceiver(this);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final RectF bounds = new RectF();
    private final Matrix tintMatrix = new Matrix();
    private final int[] own = new int[2], other = new int[2];
    private @Nullable Bitmap plain, photo, sample;
    private @Nullable Bitmap tint;
    private @Nullable BitmapShader tintShader;
    private @Nullable Runnable onTintChanged;
    private long photoSince;
    private boolean video;

    public CallBackdropView(Context context, int account, TLRPC.User user) {
        super(context);
        receiver.setCurrentAccount(account);
        receiver.setDelegate((imageReceiver, set, thumb, memCache) -> updatePhoto());
        receiver.setImage(ImageLocation.getForUserOrChat(account, user, ImageLocation.TYPE_BIG), "100_100",
            ImageLocation.getForUserOrChat(account, user, ImageLocation.TYPE_SMALL), "50_50", null, 0, null, user, 0);
    }

    public void setSample(@Nullable Bitmap sample) {
        this.sample = sample;
        updatePhoto();
    }

    public void setOnTintChanged(Runnable onTintChanged) {
        this.onTintChanged = onTintChanged;
    }

    public void setVideo(boolean video) {
        if (this.video != video) {
            this.video = video;
            if (onTintChanged != null) {
                onTintChanged.run();
            }
        }
    }

    public boolean isVideo() {
        return video;
    }

    /** The light behind {@code view}, in its own coordinates. Null while a video covers the backdrop. */
    @Nullable Shader tintFor(View view) {
        if (video || tintShader == null || tint == null) {
            return null;
        }
        getLocationInWindow(own);
        view.getLocationInWindow(other);
        tintMatrix.setScale(getWidth() / (float) tint.getWidth(), getHeight() / (float) tint.getHeight());
        tintMatrix.postTranslate(own[0] - other[0], own[1] - other[1]);
        tintShader.setLocalMatrix(tintMatrix);
        return tintShader;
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
            new int[] {0xD0000000, 0xA0000000, 0x80000000, 0x8C000000, 0xC0000000},
            new float[] {0f, 0.26f, 0.52f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        plain = null;
        updatePhoto();
    }

    private void updatePhoto() {
        if (getWidth() == 0 || getHeight() == 0) {
            return;
        }
        final Bitmap source = sample != null ? sample : receiver.getBitmap();
        if (source != null && !source.isRecycled()) {
            final Bitmap blurred = blur(source);
            if (blurred != null) {
                if (photo == null) {
                    photoSince = SystemClock.uptimeMillis();
                }
                photo = blurred;
            }
        } else if (plain == null) {
            plain = blur(null);
        }
        invalidate();
    }

    private @Nullable Bitmap blur(@Nullable Bitmap source) {
        try {
            final int w = SMALL_WIDTH, h = Math.max(1, Math.round((float) w * getHeight() / getWidth()));
            final Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(small);
            final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            if (source != null) {
                final Bitmap soft = source.getConfig() == Bitmap.Config.ARGB_8888 || source.getConfig() == Bitmap.Config.RGB_565
                    ? source : source.copy(Bitmap.Config.ARGB_8888, false);
                final ColorMatrix vivid = new ColorMatrix();
                vivid.setSaturation(1.3f);
                paint.setColorFilter(new ColorMatrixColorFilter(vivid));
                final float scale = Math.max(w / (float) soft.getWidth(), h / (float) soft.getHeight());
                final float dw = soft.getWidth() * scale, dh = soft.getHeight() * scale;
                bounds.set((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f);
                canvas.drawBitmap(soft, null, bounds, paint);
            } else {
                canvas.drawColor(0xFF16100E);
                paint.setShader(new RadialGradient(w * 0.62f, h * 0.44f, h * 0.5f, new int[] {0xFF6B4634, 0xFF35231C, 0x0016100E}, new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
            }
            makeTint(small);
            Utilities.stackBlurBitmap(small, 9);
            final Bitmap large = Bitmap.createScaledBitmap(small, w * 4, h * 4, true);
            Utilities.stackBlurBitmap(large, 16);
            return large;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private void makeTint(Bitmap small) {
        final int w = TINT_WIDTH, h = Math.max(1, Math.round((float) w * small.getHeight() / small.getWidth()));
        final Bitmap wide = Bitmap.createScaledBitmap(small, w, h, true);
        final Bitmap next = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        final Paint lift = new Paint(Paint.FILTER_BITMAP_FLAG);
        lift.setColorFilter(new ColorMatrixColorFilter(new float[] {
            0.46f, 0.05f, 0.03f, 0f, 38f,
            0.05f, 0.40f, 0.05f, 0f, 20f,
            0.03f, 0.05f, 0.40f, 0f, 19f,
            0f, 0f, 0f, 1f, 0f}));
        new Canvas(next).drawBitmap(wide, 0, 0, lift);
        Utilities.stackBlurBitmap(next, 2);
        tint = next;
        tintShader = new BitmapShader(next, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            tintShader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        }
        if (onTintChanged != null) {
            onTintChanged.run();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float in = photo == null ? 0f : Math.min(1f, (SystemClock.uptimeMillis() - photoSince) / (float) FADE_MS);
        if (in < 1f) {
            drawBitmap(canvas, plain, 1f);
        }
        drawBitmap(canvas, photo, in);
        canvas.drawRect(0, 0, getWidth(), getHeight(), shade);
        if (photo != null && in < 1f) {
            invalidate();
        }
    }

    private void drawBitmap(Canvas canvas, @Nullable Bitmap bitmap, float alpha) {
        if (bitmap != null && alpha > 0f) {
            bitmapPaint.setAlpha(Math.round(255 * alpha));
            bounds.set(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(bitmap, null, bounds, bitmapPaint);
        }
    }
}
