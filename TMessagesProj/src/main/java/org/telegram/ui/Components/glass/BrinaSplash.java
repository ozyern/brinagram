package org.telegram.ui.Components.glass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Build;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;

/**
 * BrinaGram's opening film, over the already laid out app: {@link DotFilm} with the app's own mark, on velvet.
 * Ported from Exhale's DotBootSplash (GPL-3.0). The dots close up while the app dissolves in under them, settling
 * from 104%. A tap skips ahead to that. With the system's animations off the finished picture is shown for a
 * moment instead. The system splash and the launch window are plain black, which the film starts from.
 */
public final class BrinaSplash {

    /** The most the film moves on in one frame: a hitch while the app starts underneath skips nothing. */
    private static final float MAX_STEP = 0.034f;
    /** How long the dots take to close up while the app dissolves in, in seconds. */
    private static final float LEAVE = 0.48f;
    /** How long the finished picture is up with animations off. */
    private static final float STILL = 0.9f;
    private static final long PREPARE_TIMEOUT_MS = 1500;
    private static final float CONTENT_SCALE = 1.04f;

    private BrinaSplash() {}

    public static void install(@NonNull Activity activity, @NonNull ViewGroup content) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // The system splash is only black: hand over to our own at once.
                activity.getSplashScreen().setOnExitAnimationListener(splashView -> splashView.remove());
            }
            // on the decor view, so it stays above everything the activity adds later
            final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            if (BrinaSetupAnimation.shouldPlay(activity)) {
                BrinaSetupAnimation.play(decor);
                return;
            }
            final SplashView view = new SplashView(activity, content);
            decor.addView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            view.prepare();
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    @SuppressLint("ViewConstructor")
    private static final class SplashView extends View implements Choreographer.FrameCallback {

        private final View content;
        private final boolean still;
        private final PathInterpolator leave = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint velvet = new Paint(Paint.DITHER_FLAG);
        private final Runnable timeout = this::finish;
        private DotFilm film;
        private boolean finished, skipped;
        private long last;
        private float t, shown, gone;

        SplashView(Context context, View content) {
            super(context);
            this.content = content;
            still = Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
            setContentScale(CONTENT_SCALE);
        }

        /** Off the main thread; a device that can't have it ready in time goes straight to the app. */
        void prepare() {
            postDelayed(timeout, PREPARE_TIMEOUT_MS);
            new Thread(() -> {
                DotFilm made = null;
                try {
                    final BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inScaled = false;
                    final Bitmap picture = BitmapFactory.decodeResource(getResources(), R.drawable.brina_medallion, options);
                    final int[] pixels = new int[picture.getWidth() * picture.getHeight()];
                    picture.getPixels(pixels, 0, picture.getWidth(), 0, 0, picture.getWidth(), picture.getHeight());
                    made = new DotFilm(pixels, picture.getWidth());
                    picture.recycle();
                } catch (Throwable e) {
                    FileLog.e(e);
                }
                final DotFilm ready = made;
                AndroidUtilities.runOnUIThread(() -> start(ready));
            }, "brina-splash").start();
        }

        private void start(DotFilm film) {
            if (finished) {
                return;
            }
            removeCallbacks(timeout);
            if (film == null) {
                finish();
                return;
            }
            this.film = film;
            if (still) {
                t = DotFilm.SETTLED;
            }
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override
        public void doFrame(long now) {
            if (finished) {
                return;
            }
            final float step = last == 0 ? 0f : Math.min((now - last) / 1e9f, MAX_STEP);
            last = now;
            shown += step;
            if (!still) {
                t += step;
            }
            if (skipped || shown >= (still ? STILL : DotFilm.SETTLED)) {
                gone = Math.min(1f, gone + step / LEAVE);
                final float out = leave.getInterpolation(gone);
                setAlpha(1f - out);
                setContentScale(CONTENT_SCALE + (1f - CONTENT_SCALE) * out);
            }
            if (gone >= 1f) {
                finish();
                return;
            }
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void finish() {
            if (finished) {
                return;
            }
            finished = true;
            removeCallbacks(timeout);
            Choreographer.getInstance().removeFrameCallback(this);
            setContentScale(1f);
            setVisibility(GONE);
            // not in the middle of a traversal
            AndroidUtilities.runOnUIThread(() -> {
                if (getParent() instanceof ViewGroup) {
                    ((ViewGroup) getParent()).removeView(this);
                }
            });
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            finish();
        }

        private void setContentScale(float scale) {
            content.setScaleX(scale);
            content.setScaleY(scale);
        }

        /** Alpha goes to each thing drawn, not to a copy of the whole screen per frame. */
        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                skipped = true;
            }
            return true;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            if (w <= 0 || h <= 0) {
                return;
            }
            // crimson lit a little from behind the mark, falling away to the corners
            final int steps = 16;
            final int[] colors = new int[steps + 1];
            final float[] stops = new float[steps + 1];
            for (int i = 0; i <= steps; i++) {
                final float d = i / (float) steps;
                stops[i] = d;
                colors[i] = 0xFF000000 | (d < 0.55f
                    ? DotGrid.between(DotFilm.GLOW, DotFilm.GROUND, DotFilm.smooth(0f, 0.55f, d))
                    : DotGrid.between(DotFilm.GROUND, DotFilm.EDGE, DotFilm.smooth(0.55f, 1f, d)));
            }
            velvet.setShader(new RadialGradient(w / 2f, h / 2f, (float) Math.hypot(w, h) / 2f, colors, stops, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            canvas.drawColor(0xFF000000);
            if (film == null) {
                return;
            }
            final float w = getWidth(), h = getHeight();
            final float lit = DotFilm.smooth(0f, 0.45f, t);
            if (lit > 0f) {
                velvet.setAlpha((int) (255 * lit));
                canvas.drawRect(0, 0, w, h, velvet);
            }
            film.fit(w, h);
            for (int i = 0, n = film.count(); i < n; i++) {
                if (film.work(i, t, gone)) {
                    paint.setColor(film.atColor);
                    canvas.drawCircle(w / 2f + film.atX, h / 2f + film.atY, film.atRadius, paint);
                }
            }
        }
    }
}
