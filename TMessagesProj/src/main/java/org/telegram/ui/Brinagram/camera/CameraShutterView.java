package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Brinagram.motion.SpringSolver;

/** A solid core in a smoked ring: white for photos, red for video, and a red square while a video runs. */
@SuppressLint("ViewConstructor")
final class CameraShutterView extends View {

    interface Actions {
        void tap();
        /** @return whether the hold started something that ends when the finger leaves */
        boolean hold();
        void holdEnd();
        void slide(float up);
    }

    static final int SIZE_DP = 84;
    private static final int PRESS = 0, SQUARE = 1, RED = 2, COUNT = 3;

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), core = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] value = new float[COUNT], speed = new float[COUNT], target = new float[COUNT];
    private final Actions actions;
    private final Runnable hold = this::onHold;
    private boolean recording, held;
    private float downY;
    private long last;

    CameraShutterView(Context context, Actions actions) {
        super(context);
        this.actions = actions;
        ring.setColor(0x4D8E8E93);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(dpf2(1f));
        edge.setColor(0x40FFFFFF);
        glow.setShader(new RadialGradient(0, 0, dp(42), new int[] {0x1FFFFFFF, 0x12FFFFFF, 0x00FFFFFF}, new float[] {0f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        setFocusable(true);
        describe();
    }

    void setVideo(boolean video, boolean animated) {
        target[RED] = video ? 1f : 0f;
        if (!animated) {
            value[RED] = target[RED];
        }
        invalidate();
    }

    void setRecording(boolean recording) {
        this.recording = recording;
        target[SQUARE] = recording ? 1f : 0f;
        describe();
        invalidate();
    }

    private void describe() {
        setContentDescription(LocaleController.getString(recording ? R.string.BrinaCameraStop : R.string.AccDescrShutter));
    }

    private void onHold() {
        if (actions.hold()) {
            held = true;
            target[PRESS] = 0f;
            invalidate();
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = event.getY();
                held = false;
                target[PRESS] = 1f;
                postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (held) {
                    actions.slide(downY - event.getY());
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                target[PRESS] = 0f;
                invalidate();
                if (held) {
                    held = false;
                    actions.holdEnd();
                } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    performClick();
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        actions.tap();
        return true;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final long now = System.nanoTime();
        final float dt = last == 0 ? 0f : Math.min(0.034f, (now - last) / 1e9f);
        last = now;
        boolean moving = false;
        for (int i = 0; i < COUNT; i++) {
            final MotionTokens spring = i == PRESS ? MotionTokens.PRESS : MotionTokens.MORPH;
            final float off = value[i] - target[i], v = speed[i], k = spring.stiffness();
            value[i] = target[i] + SpringSolver.distance(off, v, k, spring.ratio, dt);
            speed[i] = SpringSolver.velocity(off, v, k, spring.ratio, dt);
            if (Math.abs(value[i] - target[i]) < 0.002f && Math.abs(speed[i]) < 0.02f) {
                value[i] = target[i];
                speed[i] = 0f;
            } else {
                moving = true;
            }
        }
        final float cx = getWidth() / 2f, cy = getHeight() / 2f;
        final float red = Math.max(0f, Math.min(1f, value[RED])), square = value[SQUARE];
        canvas.save();
        canvas.translate(cx, cy);
        if (red < 1f) {
            glow.setAlpha(Math.round(255 * (1f - red)));
            canvas.drawCircle(0, 0, dp(42), glow);
        }
        canvas.drawCircle(0, 0, dp(33), ring);
        canvas.drawCircle(0, 0, dp(33) - edge.getStrokeWidth() / 2f, edge);
        final float half = dpf2(27.5f + (13.5f - 27.5f) * square) * (1f - 0.09f * value[PRESS]);
        final float corner = half + (dpf2(6.5f) - half) * Math.max(0f, Math.min(1f, square));
        core.setColor(ColorUtils.blendARGB(CameraStyle.STRONG, CameraStyle.RECORD, red));
        canvas.drawRoundRect(-half, -half, half, half, corner, corner, core);
        canvas.restore();
        if (moving) {
            invalidate();
        } else {
            last = 0;
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
    }
}
