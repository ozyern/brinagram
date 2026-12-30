package org.telegram.ui.Components.glass;

import org.telegram.ui.LauncherIconController;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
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

public final class BrinaSplash {

    /** Caps a frame step so that a startup hitch does not skip the animation. */
    private static final float MAX_STEP = 0.034f;
    private static final float LEAVE = 0.56f;
    private static final float STILL = 0.9f;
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
            final SplashView view = new SplashView(activity, content, LauncherIconController.current());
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
        private final LauncherIconController.LauncherIcon icon;
        private final int base;
        private final Runnable timeout = this::finish;
        private Object lens;
        private LogoDots logo;
        private boolean finished, skipped;
        private long last;
        private float t, shown, gone;

        SplashView(Activity activity, View content, LauncherIconController.LauncherIcon icon) {
            super(activity);
            this.content = content;
            this.icon = icon;
            base = LogoDots.baseOf(icon.seen());
            still = Settings.Global.getFloat(activity.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
            setContentScale(CONTENT_SCALE);
        }

        /** Prepared off the main thread; if it is not ready in time, the app is shown directly. */
        void prepare() {
            postDelayed(timeout, PREPARE_TIMEOUT_MS);
            new Thread(() -> {
                Object madeLens = null;
                LogoDots madeLogo = null;
                try {
                    final LogoDots dots = new LogoDots(getContext(), icon.seen());
                    if (GlassConfig.shaders()) {
                        madeLens = new LensFilmRenderer(dots);
                    } else {
                        dots.preparePlain();
                    }
                    madeLogo = dots;
                } catch (Throwable e) {
                    FileLog.e(e);
                }
                final Object readyLens = madeLens;
                final LogoDots readyLogo = madeLogo;
                AndroidUtilities.runOnUIThread(() -> start(readyLens, readyLogo));
                try {
                    LauncherIconController.matchSplash((Activity) getContext(), icon);
                } catch (Throwable e) {
                    FileLog.e(e);
                }
            }, "brina-splash").start();
        }

        private void start(Object lens, LogoDots logo) {
            if (finished) {
                return;
            }
            removeCallbacks(timeout);
            if (logo == null) {
                finish();
                return;
            }
            this.lens = lens;
            this.logo = logo;
            if (still) {
                t = LensFilm.SETTLED;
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
                t += step * LensFilm.SPEED;
            }
            if (skipped || (still ? shown >= STILL : t >= LensFilm.EXIT_AT)) {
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
            canvas.drawColor(base);
            if (logo != null) {
                logo.drawPlain(canvas, getWidth(), getHeight(), Math.min(t, LensFilm.DURATION));
            }
        }
    }
}
