package org.telegram.ui.Brinagram.motion;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;

import androidx.annotation.Nullable;

/** Turns pages with a carried thumb, for pagers that know one "next page" and how far it has come in. */
public final class PagerScrub {

    public interface Pages {
        int getCurrent();

        void begin(int next, boolean forward);

        /** At one the next page becomes the current page. */
        void progress(int next, float progress);

        void cancel();
    }

    private static final float ALMOST = 0.999f;

    private final Pages pages;
    private int next = -1;
    private float progress;
    private @Nullable ValueAnimator settling;

    public PagerScrub(Pages pages) {
        this.pages = pages;
    }

    public boolean isActive() {
        return next >= 0;
    }

    public void scrub(float position) {
        stop();
        while (true) {
            final int current = pages.getCurrent();
            final float away = position - current;
            final int wanted = away == 0f ? -1 : current + (away > 0 ? 1 : -1);
            if (next >= 0 && next != wanted) {
                abandon();
            }
            if (wanted < 0) {
                return;
            }
            if (next < 0) {
                next = wanted;
                pages.begin(next, away > 0);
            }
            if (Math.abs(away) < ALMOST) {
                progress = Math.abs(away);
                pages.progress(next, progress);
                return;
            }
            complete();
            if (pages.getCurrent() == current) {
                return;
            }
        }
    }

    public void settle(int index) {
        stop();
        if (next < 0) {
            return;
        }
        final boolean forward = index == next;
        final ValueAnimator animator = settling = MotionTokens.NAVIGATION.applyTo(ValueAnimator.ofFloat(progress, forward ? 1f : 0f));
        animator.setDuration(Math.max(1, Math.round(animator.getDuration() * Math.sqrt(Math.abs((forward ? 1f : 0f) - progress)))));
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            if (next >= 0 && progress < ALMOST) {
                pages.progress(next, progress);
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (settling != animator) {
                    return;
                }
                settling = null;
                if (forward) {
                    complete();
                } else {
                    abandon();
                }
            }
        });
        animator.start();
    }

    private void complete() {
        final int done = next;
        next = -1;
        progress = 0f;
        pages.progress(done, 1f);
    }

    private void abandon() {
        pages.progress(next, 0f);
        next = -1;
        progress = 0f;
        pages.cancel();
    }

    private void stop() {
        if (settling != null) {
            final ValueAnimator running = settling;
            settling = null;
            running.cancel();
        }
    }
}
