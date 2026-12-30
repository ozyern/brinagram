package org.telegram.ui.Brinagram.motion;

/** Exact solution of a damped spring, so the result does not depend on the frame rate. */
public final class SpringSolver {

    private SpringSolver() {}

    private static final double ALMOST_CRITICAL = 0.9995;

    /** Distance from the target after {@code t} seconds, starting at {@code x0} with velocity {@code v0}. */
    public static float distance(float x0, float v0, float stiffness, float ratio, float t) {
        final double w = Math.sqrt(stiffness);
        if (ratio >= ALMOST_CRITICAL) {
            return (float) ((x0 + (v0 + w * x0) * t) * Math.exp(-w * t));
        }
        final double decay = ratio * w, wd = w * Math.sqrt(1 - ratio * ratio);
        return (float) (Math.exp(-decay * t) * (x0 * Math.cos(wd * t) + (v0 + decay * x0) / wd * Math.sin(wd * t)));
    }

    public static float velocity(float x0, float v0, float stiffness, float ratio, float t) {
        final double w = Math.sqrt(stiffness);
        if (ratio >= ALMOST_CRITICAL) {
            final double b = v0 + w * x0;
            return (float) ((b - w * (x0 + b * t)) * Math.exp(-w * t));
        }
        final double decay = ratio * w, wd = w * Math.sqrt(1 - ratio * ratio);
        final double b = (v0 + decay * x0) / wd, sin = Math.sin(wd * t), cos = Math.cos(wd * t);
        return (float) (Math.exp(-decay * t) * ((b * wd - decay * x0) * cos - (x0 * wd + decay * b) * sin));
    }

    /** Seconds until the spring stays within {@code tolerance} of its target. */
    public static float settleTime(float x0, float v0, float stiffness, float ratio, float tolerance) {
        final double w = Math.sqrt(stiffness), slowest = Math.min(ratio, 1f) * w;
        final double reach = Math.abs(x0) + Math.abs(v0) / w;
        if (reach <= tolerance) {
            return 0f;
        }
        double t = Math.log(reach / tolerance) / slowest;
        if (ratio >= ALMOST_CRITICAL) {
            for (int i = 0; i < 4; i++) {
                t = Math.log((Math.abs(x0) + Math.abs(v0 + w * x0) * t) / tolerance) / w;
            }
        }
        return (float) Math.max(t, 0);
    }
}
