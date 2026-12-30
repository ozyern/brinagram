package org.telegram.ui.Brinagram.motion;

import org.telegram.messenger.R;

public enum MotionSpeedPreset {

    SNAPPY(1.3f, R.string.BrinaMotionSnappy),
    BALANCED(1f, R.string.BrinaMotionBalanced),
    FLUID(0.78f, R.string.BrinaMotionFluid);

    public final float speed;
    public final int title;

    MotionSpeedPreset(float speed, int title) {
        this.speed = speed;
        this.title = title;
    }

    public static MotionSpeedPreset of(int index) {
        final MotionSpeedPreset[] all = values();
        return index >= 0 && index < all.length ? all[index] : BALANCED;
    }
}
