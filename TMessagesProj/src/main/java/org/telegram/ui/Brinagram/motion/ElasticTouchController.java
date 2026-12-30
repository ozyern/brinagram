package org.telegram.ui.Brinagram.motion;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

/** Makes a button give under the finger: it sinks, leans to the touch and stretches along a drag without gaining area. */
public final class ElasticTouchController implements View.OnTouchListener, Choreographer.FrameCallback {

    private static final float SINK = 0.05f, TILT_DEGREES = 5f, STRETCH = 0.09f;
    private static final int SINKING = 0, TILT_X = 1, TILT_Y = 2, PULL_X = 3, PULL_Y = 4, COUNT = 5;

    private final View view;
    private final float[] position = new float[COUNT], velocity = new float[COUNT], target = new float[COUNT];
    private long lastNanos;
    private boolean running;
    private float downX, downY;

    private ElasticTouchController(View view) {
        this.view = view;
    }

    @SuppressLint("ClickableViewAccessibility")
    public static void attach(View view) {
        view.setStateListAnimator(null);
        view.setOnTouchListener(new ElasticTouchController(view));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                target[SINKING] = 1f;
                follow(event);
                break;
            case MotionEvent.ACTION_MOVE:
                follow(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                java.util.Arrays.fill(target, 0f);
                start();
                break;
        }
        return false;
    }

    private void follow(MotionEvent event) {
        final float halfWidth = Math.max(1f, view.getWidth() / 2f), halfHeight = Math.max(1f, view.getHeight() / 2f);
        target[TILT_X] = limit(-(event.getY() - halfHeight) / halfHeight);
        target[TILT_Y] = limit((event.getX() - halfWidth) / halfWidth);
        target[PULL_X] = limit((event.getX() - downX) / dpf2(90));
        target[PULL_Y] = limit((event.getY() - downY) / dpf2(90));
        start();
    }

    private static float limit(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }

    private void start() {
        if (MotionTokens.reduced()) {
            return;
        }
        if (!running) {
            running = true;
            lastNanos = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    public void doFrame(long frameNanos) {
        final float dt = lastNanos == 0 ? 0.008f : Math.min(0.034f, (frameNanos - lastNanos) / 1_000_000_000f);
        lastNanos = frameNanos;
        boolean moving = false;
        for (int i = 0; i < COUNT; i++) {
            final MotionTokens spring = target[SINKING] > 0f ? MotionTokens.PRESS : MotionTokens.SQUISH;
            final float distance = position[i] - target[i], speed = velocity[i], k = spring.stiffness();
            position[i] = target[i] + SpringSolver.distance(distance, speed, k, spring.ratio, dt);
            velocity[i] = SpringSolver.velocity(distance, speed, k, spring.ratio, dt);
            if (Math.abs(position[i] - target[i]) > 0.002f || Math.abs(velocity[i]) > 0.02f) {
                moving = true;
            } else {
                position[i] = target[i];
                velocity[i] = 0f;
            }
        }
        final float along = STRETCH * (Math.abs(position[PULL_X]) - Math.abs(position[PULL_Y]));
        final float scale = 1f - SINK * position[SINKING];
        view.setScaleX(scale * (1f + along));
        view.setScaleY(scale / (1f + along));
        view.setRotationX(TILT_DEGREES * position[TILT_X] * position[SINKING]);
        view.setRotationY(TILT_DEGREES * position[TILT_Y] * position[SINKING]);
        running = moving && view.isAttachedToWindow();
        if (running) {
            Choreographer.getInstance().postFrameCallback(this);
        }
    }
}
