package org.telegram.ui.setup;

import android.view.View;

import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

public final class PageSlide {

    private static final float SHIFT = 0.32f;

    private final SpringAnimation spring;
    private @Nullable View out, in;
    private @Nullable Runnable onEnd;
    private float progress = 1f;
    private int direction = 1;

    public PageSlide() {
        spring = new SpringAnimation(this, new FloatPropertyCompat<PageSlide>("progress") {
            @Override
            public float getValue(PageSlide s) {
                return s.progress * 1000f;
            }

            @Override
            public void setValue(PageSlide s, float value) {
                s.progress = value / 1000f;
                s.apply();
            }
        });
        spring.setSpring(new SpringForce(1000f).setStiffness(300f).setDampingRatio(1f));
        spring.setMinimumVisibleChange(1f);
        spring.addEndListener((animation, canceled, value, velocity) -> {
            if (!canceled) {
                finish();
            }
        });
    }

    public void start(View from, View to, boolean back, Runnable onEnd) {
        final boolean reversed = in == from && out == to;
        final float at = progress;
        final Runnable previous = this.onEnd;
        this.onEnd = null;
        if (previous != null) {
            spring.cancel();
            settle();
            if (!reversed) {
                previous.run();
            }
        }
        out = from;
        in = to;
        direction = back ? -1 : 1;
        this.onEnd = onEnd;
        progress = previous != null && reversed ? 1f - at : 0f;
        apply();
        spring.setStartValue(progress * 1000f);
        spring.animateToFinalPosition(1000f);
    }

    public void finish() {
        spring.cancel();
        final Runnable end = onEnd;
        onEnd = null;
        settle();
        out = in = null;
        progress = 1f;
        if (end != null) {
            end.run();
        }
    }

    private void settle() {
        for (View view : new View[] {out, in}) {
            if (view != null) {
                view.setTranslationX(0f);
                view.setAlpha(1f);
            }
        }
    }

    private void apply() {
        if (in == null || out == null) {
            return;
        }
        final float width = in.getResources().getDisplayMetrics().widthPixels;
        in.setTranslationX(direction * SHIFT * width * (1f - progress));
        in.setAlpha(Math.max(0f, Math.min(1f, 1f - 1.7f * (1f - progress))));
        out.setTranslationX(-direction * SHIFT * width * progress);
        out.setAlpha(Math.max(0f, Math.min(1f, 1f - 1.7f * progress)));
    }
}
