package org.telegram.ui.Components.glass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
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

public final class BrinaSplash {

    /** Caps a frame step so that a startup hitch does not skip the animation. */
    private static final float MAX_STEP = 0.034f;
    private static final float LEAVE = 0.56f;
    private static final float STILL = 0.9f;
    private static final float PLAIN_RISE = 0.9f, PLAIN_EXIT = 1.5f;
    private static final float PLAIN_MARK_DP = 120f;
    private static final long PREPARE_TIMEOUT_MS = 1500;
    private static final float CONTENT_SCALE = 1.04f;

    private static boolean covering;
    private static boolean lightBarWanted;

    public static boolean lightStatusBar(boolean wanted) {
        lightBarWanted = wanted;
        return wanted && !covering;
    }

    private BrinaSplash() {}

    public static void install(@NonNull Activity activity, @NonNull ViewGroup content) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                activity.getSplashScreen().setOnExitAnimationListener(splashView -> splashView.remove());
            }
            // On the decor view, to stay above views the activity adds later.
            final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            if (BrinaSetupAnimation.shouldPlay(activity)) {
                BrinaSetupAnimation.play(decor);
                return;
            }
            covering = true;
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
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF markRect = new RectF();
        private final Runnable timeout = this::finish;
        private Object lens;
        private Bitmap mark;
        private boolean finished, skipped;
        private long last;
        private float t, shown, gone;

        SplashView(Context context, View content) {
            super(context);
            this.content = content;
            still = Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
            setContentScale(CONTENT_SCALE);
        }

        /** Prepared off the main thread; if it is not ready in time, the app is shown directly. */
        void prepare() {
            postDelayed(timeout, PREPARE_TIMEOUT_MS);
            final int width = AndroidUtilities.displaySize.x, height = AndroidUtilities.displaySize.y;
            new Thread(() -> {
                Object madeLens = null;
                Bitmap madeMark = null;
                try {
                    final boolean shaders = GlassConfig.shaders();
                    final int size = shaders ? LensFilmRenderer.MARK_SIZE : AndroidUtilities.dp(PLAIN_MARK_DP);
                    final Bitmap picture = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    final Drawable drawable = getContext().getDrawable(R.drawable.brina_mark_mono);
                    drawable.setBounds(0, 0, size, size);
                    drawable.draw(new Canvas(picture));
                    if (shaders) {
                        madeLens = new LensFilmRenderer(picture, width, height);
                    }
                    madeMark = picture;
                } catch (Throwable e) {
                    FileLog.e(e);
                }
                final Object readyLens = madeLens;
                final Bitmap readyMark = madeMark;
                AndroidUtilities.runOnUIThread(() -> start(readyLens, readyMark));
            }, "brina-splash").start();
        }

        private void start(Object lens, Bitmap mark) {
            if (finished) {
                return;
            }
            removeCallbacks(timeout);
            if (mark == null) {
                finish();
                return;
            }
            this.lens = lens;
            this.mark = mark;
            if (still) {
                t = lens != null ? LensFilm.SETTLED : PLAIN_RISE;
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
                t += lens != null ? step * LensFilm.SPEED : step;
            }
            if (skipped || (still ? shown >= STILL : t >= (lens != null ? LensFilm.EXIT_AT : PLAIN_EXIT))) {
                gone = Math.min(1f, gone + step / LEAVE);
                if (gone > 0.35f) {
                    uncover();
                }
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

        private void uncover() {
            if (covering) {
                covering = false;
                if (lightBarWanted && getContext() instanceof Activity) {
                    AndroidUtilities.setLightStatusBar((Activity) getContext(), true);
                }
            }
        }

        private void finish() {
            if (finished) {
                return;
            }
            finished = true;
            uncover();
            removeCallbacks(timeout);
            Choreographer.getInstance().removeFrameCallback(this);
            setContentScale(1f);
            setVisibility(GONE);
            // Not during a traversal.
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

        /** Alpha is applied per draw call to avoid a full-screen layer. */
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
        protected void onDraw(@NonNull Canvas canvas) {
            if (lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ((LensFilmRenderer) lens).draw(canvas, getWidth(), getHeight(), Math.min(t, LensFilm.DURATION));
                return;
            }
            canvas.drawColor(0xFF000000);
            if (mark != null) {
                final float half = mark.getWidth() / 2f;
                markRect.set(getWidth() / 2f - half, getHeight() / 2f - half, getWidth() / 2f + half, getHeight() / 2f + half);
                paint.setAlpha((int) (255 * Math.min(1f, t / PLAIN_RISE)));
                canvas.drawBitmap(mark, null, markRect, paint);
            }
        }
    }
}
