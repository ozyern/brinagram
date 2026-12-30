package org.telegram.ui.Components.glass;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;

public final class TouchGlow {

    private static final float PRESSED_SCALE = 0.965f;
    private static final float GLOW_RADIUS_DP = 110f;

    private final View view;
    private final boolean scales;
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG), film = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadialGradient light;
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final SpringAnimation spring;
    private float press, x, y;

    public TouchGlow(View view, int color) {
        this(view, color, true);
    }

    public TouchGlow(View view, int color, boolean scales) {
        this.scales = scales;
        this.view = view;
        final int rgb = color & 0xFFFFFF;
        light = new RadialGradient(0, 0, AndroidUtilities.dp(GLOW_RADIUS_DP),
            new int[] {0xFF000000 | rgb, 0x66000000 | rgb, rgb}, new float[] {0f, 0.35f, 1f}, Shader.TileMode.CLAMP);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(AndroidUtilities.dpf2(1.5f));
        rim.setShader(light);
        film.setShader(light);
        spring = new SpringAnimation(this, new FloatPropertyCompat<TouchGlow>("press") {
            @Override
            public float getValue(TouchGlow t) {
                return t.press * 100f;
            }

            @Override
            public void setValue(TouchGlow t, float value) {
                t.setPress(value / 100f);
            }
        });
        spring.setSpring(new SpringForce());
    }

    private void setPress(float value) {
        press = value;
        if (scales) {
            final float scale = 1f - (1f - PRESSED_SCALE) * value;
            view.setScaleX(scale);
            view.setScaleY(scale);
        }
        view.invalidate();
    }

    public void onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!view.isEnabled()) {
                    return;
                }
                x = event.getX();
                y = event.getY();
                spring.getSpring().setStiffness(900f).setDampingRatio(1f);
                spring.animateToFinalPosition(100f);
                break;
            case MotionEvent.ACTION_MOVE:
                x = event.getX();
                y = event.getY();
                if (press > 0f) {
                    view.invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                spring.getSpring().setStiffness(420f).setDampingRatio(0.55f);
                spring.animateToFinalPosition(0f);
                break;
        }
    }

    public void draw(Canvas canvas, float radius) {
        final float shown = Math.max(0f, Math.min(1f, press));
        if (shown <= 0.01f || !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)) {
            return;
        }
        matrix.setTranslate(x, y);
        light.setLocalMatrix(matrix);
        film.setAlpha((int) (46 * shown));
        rect.set(0, 0, view.getWidth(), view.getHeight());
        canvas.drawRoundRect(rect, radius, radius, film);
        final float inset = rim.getStrokeWidth() / 2f;
        rim.setAlpha((int) (255 * shown));
        rect.inset(inset, inset);
        canvas.drawRoundRect(rect, radius - inset, radius - inset, rim);
    }

    public void release() {
        spring.cancel();
        setPress(0f);
    }
}
