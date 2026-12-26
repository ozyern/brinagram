package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.ui.ActionBar.Theme;

/**
 * A round control made of glass: the back button (and other bar icons).
 *
 * <p>A 44dp disc of glass. Pressed, it swells by 4dp on a spring, leans a little after the finger and
 * stretches along the way it is dragged, glyph and all, and lights up. No ripple. The figures are
 * those of Exhale's glass buttons.
 */
public class LiquidGlassButtonView extends ImageView {

    private static final float PRESS_GROWTH_DP = 4f;
    private static final float FOLLOW = 0.05f;
    /** How much white the pane takes on while held. */
    private static final float PRESS_LIGHT = 0.14f;

    private final Theme.ResourcesProvider resourcesProvider;
    private final GlassCircleDrawable disc;
    private int diameter = dp(44);

    private float pressProgress;
    private float offsetX, offsetY;
    private float downX, downY;

    private final SpringAnimation pressSpring = new SpringAnimation(this, new FloatPropertyCompat<LiquidGlassButtonView>("press") {
        @Override
        public float getValue(LiquidGlassButtonView object) {
            return object.pressProgress;
        }

        @Override
        public void setValue(LiquidGlassButtonView object, float value) {
            object.pressProgress = value;
            object.invalidate();
        }
    }).setSpring(new SpringForce().setDampingRatio(0.5f).setStiffness(300f));

    public LiquidGlassButtonView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.disc = new GlassCircleDrawable(resourcesProvider);
        pressSpring.setMinimumVisibleChange(0.001f);
        setScaleType(ScaleType.CENTER);
    }

    /** The disc is dark glass behind a light glyph and light glass behind a dark one. */
    public void setGlyphColor(int color) {
        disc.setDarkGlass(androidx.core.graphics.ColorUtils.calculateLuminance(color | 0xFF000000) > 0.5f);
        invalidate();
    }

    private boolean discVisible = true;

    /** Hides the round pane when the button is part of a wider pill drawn by its parent. */
    public void setDiscVisible(boolean visible) {
        if (discVisible != visible) {
            discVisible = visible;
            invalidate();
        }
    }

    public void setDiameter(int px) {
        diameter = px;
        invalidate();
    }

    /** The glass draws its own press feedback; Telegram's ripple backgrounds are ignored. */
    @Override
    public void setBackground(Drawable background) {
        super.setBackground(null);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBackgroundDrawable(Drawable background) {
        super.setBackgroundDrawable(null);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                offsetX = offsetY = 0;
                if (isEnabled()) {
                    pressSpring.animateToFinalPosition(1f);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                offsetX = event.getX() - downX;
                offsetY = event.getY() - downY;
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pressSpring.animateToFinalPosition(0f);
                break;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float press = pressProgress;
        final float cx = getWidth() / 2f, cy = getHeight() / 2f;
        final float growth = dp(PRESS_GROWTH_DP) / (float) diameter;
        final float tx = (float) (diameter * Math.tanh(FOLLOW * offsetX / diameter)) * press;
        final float ty = (float) (diameter * Math.tanh(FOLLOW * offsetY / diameter)) * press;
        final double angle = Math.atan2(offsetY, offsetX);
        final float scale = lerp(1f, 1f + growth, press);
        final float scaleX = scale + growth * press * (float) Math.min(1.0, Math.abs(Math.cos(angle) * offsetX / diameter));
        final float scaleY = scale + growth * press * (float) Math.min(1.0, Math.abs(Math.sin(angle) * offsetY / diameter));

        canvas.save();
        canvas.translate(tx, ty);
        canvas.scale(scaleX, scaleY, cx, cy);
        final int r = diameter / 2;
        disc.setBounds((int) (cx - r), (int) (cy - r), (int) (cx + r), (int) (cy + r));
        disc.setPressLight(PRESS_LIGHT * Math.max(0f, press));
        disc.setAlpha(isEnabled() ? 255 : 102);
        if (discVisible) {
            disc.draw(canvas);
        }
        super.onDraw(canvas);
        canvas.restore();
    }
}
