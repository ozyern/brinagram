package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.graphics.Paint;
import android.view.ViewParent;
import android.view.ViewGroup;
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

import org.telegram.messenger.HapticTier;
import org.telegram.messenger.HapticEngine;
import org.telegram.ui.ActionBar.Theme;

public class GlassButtonView extends ImageView {

    private static final float PRESS_GROWTH_DP = 4f;
    private static final float FOLLOW = 0.35f, REACH_DP = 14f, STRETCH = 0.10f;
    private static final float PRESS_LIGHT = 0.14f;

    private final Theme.ResourcesProvider resourcesProvider;
    private final GlassCircleDrawable disc;
    private int diameter = dp(44);

    private float pressProgress;
    private float offsetX, offsetY;
    private float downX, downY;

    private final SpringAnimation pressSpring = new SpringAnimation(this, new FloatPropertyCompat<GlassButtonView>("press") {
        @Override
        public float getValue(GlassButtonView object) {
            return object.pressProgress;
        }

        @Override
        public void setValue(GlassButtonView object, float value) {
            object.pressProgress = value;
            object.invalidate();
        }
    }).setSpring(new SpringForce().setDampingRatio(0.62f).setStiffness(420f));

    public GlassButtonView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.disc = new GlassCircleDrawable(resourcesProvider).setRaised(true);
        pressSpring.setMinimumVisibleChange(0.001f);
        pressSpring.addEndListener((animation, canceled, value, velocity) -> {
            if (value == 0f) {
                setLoose(false);
            }
        });
        setScaleType(ScaleType.CENTER);
    }

    public void setGlyphColor(int color) {
        disc.setDarkGlass(androidx.core.graphics.ColorUtils.calculateLuminance(color | 0xFF000000) > 0.5f);
        invalidate();
    }

    private boolean discVisible = true;

    public void setDiscVisible(boolean visible) {
        if (discVisible != visible) {
            discVisible = visible;
            invalidate();
        }
    }

    /** Bar buttons are given ripple backgrounds; the glass draws its own press state. */
    @Override
    public void setBackground(Drawable background) {
        super.setBackground(null);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBackgroundDrawable(Drawable background) {
        super.setBackgroundDrawable(null);
    }

    private int restingLayer = -1;

    @Override
    public void setLayerType(int layerType, Paint paint) {
        if (restingLayer >= 0) {
            restingLayer = layerType;
        } else {
            super.setLayerType(layerType, paint);
        }
    }

    private final ViewGroup[] loosened = new ViewGroup[2];

    /** While it is pulled the disc leaves its own box and the bar, so neither those nor a layer of its own size may cut it. */
    private void setLoose(boolean loose) {
        if (loose && restingLayer < 0) {
            restingLayer = getLayerType();
            super.setLayerType(LAYER_TYPE_NONE, null);
        } else if (!loose && restingLayer >= 0) {
            super.setLayerType(restingLayer, null);
            restingLayer = -1;
        }
        if (!loose) {
            for (int i = 0; i < loosened.length; i++) {
                if (loosened[i] != null) {
                    loosened[i].setClipChildren(true);
                    loosened[i] = null;
                }
            }
            return;
        }
        ViewParent parent = getParent();
        for (int i = 0; i < loosened.length && parent instanceof ViewGroup; i++) {
            final ViewGroup group = (ViewGroup) parent;
            if (group.getClipChildren()) {
                group.setClipChildren(false);
                loosened[i] = group;
            }
            parent = group.getParent();
        }
    }

    public boolean isPulled() {
        return pressProgress != 0f;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        pressSpring.cancel();
        pressProgress = 0f;
        setLoose(false);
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
                    setLoose(true);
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
        final float distance = (float) Math.hypot(offsetX, offsetY);
        final float reach = dpf2(REACH_DP);
        final float pulled = (float) Math.tanh(FOLLOW * distance / reach) * press;
        final float along = distance > 0f ? reach * pulled / distance : 0f;
        final float scale = lerp(1f, 1f + growth, press);
        final float stretch = 1f + STRETCH * Math.max(0f, pulled);
        final float degrees = (float) Math.toDegrees(Math.atan2(offsetY, offsetX));

        canvas.save();
        canvas.translate(offsetX * along, offsetY * along);
        canvas.rotate(degrees, cx, cy);
        canvas.scale(scale * stretch, scale / stretch, cx, cy);
        canvas.rotate(-degrees, cx, cy);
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

    @Override
    public boolean performClick() {
        HapticEngine.play(HapticTier.SOFT_TAP);
        return super.performClick();
    }
}
