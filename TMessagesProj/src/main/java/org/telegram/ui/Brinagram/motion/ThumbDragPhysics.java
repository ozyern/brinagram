package org.telegram.ui.Brinagram.motion;

/** Where a selection thumb is, how far it is lifted off its track and how much its speed stretches it. */
public final class ThumbDragPhysics {

    private static final float FOLLOW_STIFFNESS = 1100f, SHAPE_STIFFNESS = 420f, SHAPE_RATIO = 0.8f;
    private static final float RISE_STIFFNESS = 900f, RISE_RATIO = 0.72f, FALL_STIFFNESS = 520f, FALL_RATIO = 0.86f;
    private static final float WIDTHS_PER_SECOND = 9f, LANDED = 0.06f;
    private static final float GIVE = 0.3f, REST = 0.4f, REST_SPEED = 6f, REST_SHAPE = 0.002f, REST_SHAPE_SPEED = 0.02f;

    private float x, vx, width, vw, lift, vLift, stretch, vStretch;
    private float targetX, targetWidth, min = Float.NEGATIVE_INFINITY, max = Float.POSITIVE_INFINITY, overhang = Float.POSITIVE_INFINITY;
    private boolean placed, held, following, resting = true;

    public boolean isPlaced() {
        return placed;
    }

    public boolean isResting() {
        return resting;
    }

    public boolean isHeld() {
        return held;
    }

    public float x() {
        return x;
    }

    public float width() {
        return width;
    }

    public float velocity() {
        return vx;
    }

    public float lift() {
        return Math.max(0f, Math.min(1f, lift));
    }

    /** Rises a little above one before it settles, which is what makes the thumb pop. */
    public float rawLift() {
        return Math.max(0f, lift);
    }

    public float stretch() {
        return Math.max(0f, Math.min(1f, stretch));
    }

    /** Centres of the first and last segment. Past them a held thumb only gives a little. */
    public void setRange(float min, float max) {
        this.min = min;
        this.max = max;
    }

    /** The furthest a held thumb may be pulled past the track. */
    public void setOverhang(float overhang) {
        this.overhang = overhang;
    }

    public void snap(float x, float width) {
        placed = true;
        this.x = targetX = x;
        this.width = targetWidth = width;
        vx = vw = 0f;
        following = false;
        if (!held) {
            lift = vLift = stretch = vStretch = 0f;
            resting = true;
        }
    }

    public void glide(float x, float width) {
        aim(x, width, false);
    }

    /** For a target that already moves smoothly, such as a page under a finger. */
    public void follow(float x, float width) {
        aim(x, width, true);
    }

    private void aim(float x, float width, boolean following) {
        if (!placed) {
            snap(x, width);
            return;
        }
        this.following = following;
        if (targetX != x || targetWidth != width) {
            targetX = x;
            targetWidth = width;
            resting = false;
        }
    }

    /** The track itself moved under the thumb. */
    public void shift(float dx) {
        x += dx;
        targetX += dx;
    }

    public void hold() {
        held = true;
        resting = false;
    }

    public void drag(float x, float width) {
        targetX = x < min ? min - give(min - x) : x > max ? max + give(x - max) : x;
        targetWidth = width;
        resting = false;
    }

    public void release() {
        held = false;
        resting = false;
    }

    private float give(float over) {
        final float limit = Math.min(overhang, GIVE * targetWidth);
        return limit <= 0f ? 0f : limit * over / (over + limit);
    }

    public void step(float dt, float speed) {
        if (resting || dt <= 0f) {
            return;
        }
        final float pace = speed * speed;
        final boolean tied = held || following;
        final float k = (tied ? FOLLOW_STIFFNESS : MotionTokens.MORPH.baseStiffness()) * pace, ratio = tied ? 1f : MotionTokens.MORPH.ratio;
        float from = x - targetX;
        x = targetX + SpringSolver.distance(from, vx, k, ratio, dt);
        vx = SpringSolver.velocity(from, vx, k, ratio, dt);
        from = width - targetWidth;
        width = targetWidth + SpringSolver.distance(from, vw, k, ratio, dt);
        vw = SpringSolver.velocity(from, vw, k, ratio, dt);

        final float raised = held || Math.abs(x - targetX) > LANDED * Math.max(1f, targetWidth) ? 1f : 0f;
        final float kLift = (raised > 0f ? RISE_STIFFNESS : FALL_STIFFNESS) * pace, liftRatio = raised > 0f ? RISE_RATIO : FALL_RATIO;
        from = lift - raised;
        lift = raised + SpringSolver.distance(from, vLift, kLift, liftRatio, dt);
        vLift = SpringSolver.velocity(from, vLift, kLift, liftRatio, dt);

        final float pull = Math.min(1f, Math.abs(vx) / (WIDTHS_PER_SECOND * Math.max(1f, targetWidth)));
        from = stretch - pull;
        stretch = pull + SpringSolver.distance(from, vStretch, SHAPE_STIFFNESS * pace, SHAPE_RATIO, dt);
        vStretch = SpringSolver.velocity(from, vStretch, SHAPE_STIFFNESS * pace, SHAPE_RATIO, dt);

        if (!held && Math.abs(x - targetX) < REST && Math.abs(vx) < REST_SPEED && Math.abs(width - targetWidth) < REST && Math.abs(vw) < REST_SPEED
            && Math.abs(lift) < REST_SHAPE && Math.abs(vLift) < REST_SHAPE_SPEED && Math.abs(stretch) < REST_SHAPE && Math.abs(vStretch) < REST_SHAPE_SPEED) {
            x = targetX;
            width = targetWidth;
            vx = vw = lift = vLift = stretch = vStretch = 0f;
            following = false;
            resting = true;
        }
    }
}
