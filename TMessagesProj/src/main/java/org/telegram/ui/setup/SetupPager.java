package org.telegram.ui.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.SharedConfig;

@SuppressLint("ViewConstructor")
public final class SetupPager extends FrameLayout {

    public interface Listener {
        void onMoved(float position);
    }

    private static final float SHIFT = 0.32f;
    private static final float UNIT = 1000f;

    private final SpringAnimation spring;
    private final Listener listener;
    private float position;
    private int target;

    public SetupPager(@NonNull Context context, @NonNull Listener listener) {
        super(context);
        this.listener = listener;
        setClipChildren(false);
        spring = new SpringAnimation(this, new FloatPropertyCompat<SetupPager>("position") {
            @Override
            public float getValue(SetupPager pager) {
                return pager.position * UNIT;
            }

            @Override
            public void setValue(SetupPager pager, float value) {
                pager.move(value / UNIT);
            }
        });
        spring.setSpring(new SpringForce().setStiffness(260f).setDampingRatio(0.92f));
        spring.setMinimumVisibleChange(1f);
    }

    public boolean isMoving() {
        return spring.isRunning();
    }

    public void open(int page, boolean animated) {
        target = page;
        if (animated && SharedConfig.animationsEnabled() && getWidth() > 0) {
            spring.animateToFinalPosition(page * UNIT);
        } else {
            spring.cancel();
            move(page);
        }
    }

    @Override
    public void onViewAdded(View child) {
        super.onViewAdded(child);
        place(indexOfChild(child));
    }

    private void move(float value) {
        position = value;
        for (int i = 0; i < getChildCount(); i++) {
            place(i);
        }
        listener.onMoved(value);
    }

    private void place(int index) {
        final View page = getChildAt(index);
        final float away = index - position, distance = Math.abs(away);
        if (distance >= 1f) {
            page.setVisibility(INVISIBLE);
            return;
        }
        page.setVisibility(VISIBLE);
        page.setTranslationX(away * SHIFT * getWidth() * (LocaleController.isRTL ? -1 : 1));
        page.setAlpha(Math.max(0f, 1f - distance * 1.7f));
        final float scale = 1f - 0.04f * distance;
        page.setScaleX(scale);
        page.setScaleY(scale);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        for (int i = 0; i < getChildCount(); i++) {
            place(i);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return Math.abs(position - target) > 0.5f;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        spring.cancel();
    }
}
