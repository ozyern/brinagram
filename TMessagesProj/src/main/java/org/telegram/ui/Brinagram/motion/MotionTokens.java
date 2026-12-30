package org.telegram.ui.Brinagram.motion;

import android.animation.Animator;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.os.Build;
import android.view.animation.Interpolator;

import org.telegram.messenger.BrinaConfig;

/** The springs shared by the whole app. A higher ratio means less overshoot. */
public enum MotionTokens {

    NAVIGATION(340f, 1f),
    SHEET(320f, 0.94f),
    MORPH(420f, 0.84f),
    SQUISH(620f, 0.52f),
    PRESS(1600f, 1f),
    MICRO(560f, 1f),
    EXIT(900f, 1f),
    OVERSCROLL(240f, 1f);

    private static final float TOLERANCE = 0.002f;

    private final float stiffness;
    public final float ratio;
    private final float restTime;
    private final Interpolator interpolator;

    MotionTokens(float stiffness, float ratio) {
        this.stiffness = stiffness;
        this.ratio = ratio;
        restTime = SpringSolver.settleTime(1f, 0f, stiffness, ratio, TOLERANCE);
        interpolator = t -> t >= 1f ? 1f : t <= 0f ? 0f : 1f - SpringSolver.distance(1f, 0f, stiffness, ratio, t * restTime);
    }

    public static float speed() {
        return MotionSpeedPreset.of(BrinaConfig.motionSpeed).speed;
    }

    public static long scaled(long duration) {
        return Math.round(duration / speed());
    }

    public static boolean reduced() {
        return Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled();
    }

    float baseStiffness() {
        return stiffness;
    }

    public float stiffness() {
        final float speed = speed();
        return stiffness * speed * speed;
    }

    public long duration() {
        return scaled(Math.round(restTime * 1000f));
    }

    public Interpolator interpolator() {
        return interpolator;
    }

    public <T extends Animator> T applyTo(T animator) {
        animator.setInterpolator((TimeInterpolator) interpolator);
        animator.setDuration(duration());
        return animator;
    }

    /** An animator that continues from {@code from} with the finger's velocity, in units per second. */
    public ValueAnimator release(float from, float to, float velocity) {
        final float k = stiffness(), start = from - to;
        final float seconds = Math.min(1.2f, SpringSolver.settleTime(start, velocity, k, ratio, 0.5f));
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setInterpolator(null);
        animator.setEvaluator((fraction, a, b) -> fraction >= 1f ? to : to + SpringSolver.distance(start, velocity, k, ratio, fraction * seconds));
        animator.setDuration(Math.max(1, Math.round(seconds * 1000f)));
        return animator;
    }
}
