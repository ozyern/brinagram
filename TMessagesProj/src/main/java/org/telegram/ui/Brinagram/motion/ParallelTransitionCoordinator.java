package org.telegram.ui.Brinagram.motion;

/** Runs one page transition from 0 to 1. A transition that is turned around keeps its place and its speed. */
public final class ParallelTransitionCoordinator {

    private static final float TOLERANCE = 0.0008f;
    private static final long LONGEST_FRAME = 34_000_000L;

    private float from, initialVelocity, elapsed, length, stiffness;
    private float nextFrom, nextVelocity;
    private long lastNanos;
    private float value, velocity;

    /** The transition that starts next continues from here instead of from its beginning. */
    public void handOver(float position, float speed) {
        nextFrom = position;
        nextVelocity = speed;
    }

    public void clearHandOver() {
        nextFrom = nextVelocity = 0f;
    }

    public void begin() {
        from = value = nextFrom;
        initialVelocity = velocity = nextVelocity;
        clearHandOver();
        elapsed = 0f;
        lastNanos = 0;
        stiffness = MotionTokens.NAVIGATION.stiffness();
        length = MotionTokens.reduced() ? 0f : SpringSolver.settleTime(from - 1f, initialVelocity, stiffness, 1f, TOLERANCE);
    }

    /** @return true while the transition still moves */
    public boolean advance(long frameNanos) {
        if (lastNanos != 0) {
            elapsed += Math.max(0, Math.min(LONGEST_FRAME, frameNanos - lastNanos)) / 1_000_000_000f;
        }
        lastNanos = frameNanos;
        if (elapsed >= length) {
            value = 1f;
            velocity = 0f;
            return false;
        }
        value = Math.max(0f, Math.min(1f, 1f + SpringSolver.distance(from - 1f, initialVelocity, stiffness, 1f, elapsed)));
        velocity = SpringSolver.velocity(from - 1f, initialVelocity, stiffness, 1f, elapsed);
        return true;
    }

    public float value() {
        return value;
    }

    public float velocity() {
        return velocity;
    }

    public float timeFraction() {
        return length <= 0f ? 1f : Math.min(1f, elapsed / length);
    }
}
