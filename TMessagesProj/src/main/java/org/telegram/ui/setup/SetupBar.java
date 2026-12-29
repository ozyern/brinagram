package org.telegram.ui.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

@SuppressLint("ViewConstructor")
public final class SetupBar extends FrameLayout {

    public final SetupButton back, next;
    private final Share backShare, nextShare;

    public SetupBar(@NonNull Context context, @NonNull Runnable onBack, @NonNull Runnable onNext) {
        super(context);
        setClipChildren(false);
        back = new SetupButton(context, false, false);
        back.setLabel(LocaleController.getString(R.string.BrinaSetupBack), false);
        back.setOnClickListener(v -> onBack.run());
        next = new SetupButton(context, true, false);
        next.setLabel(LocaleController.getString(R.string.Continue), false);
        next.setOnClickListener(v -> onNext.run());
        addView(back);
        addView(next);
        backShare = new Share();
        nextShare = new Share();
    }

    public void show(boolean showBack, boolean showNext, boolean animated) {
        back.setClickable(showBack);
        next.setClickable(showNext);
        backShare.set(showBack, animated);
        nextShare.set(showNext, animated);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), AndroidUtilities.dp(SetupStyle.BUTTON_HEIGHT));
        arrange();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        arrange();
    }

    private void arrange() {
        final int w = getMeasuredWidth(), h = getMeasuredHeight();
        if (w == 0 || backShare == null || nextShare == null) {
            return;
        }
        final float b = clamp(backShare.value), n = clamp(nextShare.value), sum = Math.max(0.001f, b + n);
        final float gap = AndroidUtilities.dp(SetupStyle.BAR_GAP) * Math.min(b, n);
        final int split = Math.round((w - gap) * b / sum);
        final boolean rtl = LocaleController.isRTL;
        put(back, rtl ? w - split : 0, split, h, b);
        put(next, rtl ? 0 : split + Math.round(gap), w - split - Math.round(gap), h, n);
    }

    private static void put(View view, int x, int width, int height, float shown) {
        view.setVisibility(shown > 0.01f && width > 0 ? VISIBLE : INVISIBLE);
        view.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        view.layout(x, 0, x + Math.max(0, width), height);
        view.setAlpha(Math.min(1f, shown * 1.4f));
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private final class Share {
        private float value;
        private final SpringAnimation spring = new SpringAnimation(this, new FloatPropertyCompat<Share>("share") {
            @Override
            public float getValue(Share s) {
                return s.value * 1000f;
            }

            @Override
            public void setValue(Share s, float v) {
                s.value = v / 1000f;
                arrange();
            }
        });

        Share() {
            spring.setSpring(new SpringForce().setStiffness(420f).setDampingRatio(0.9f));
        }

        void set(boolean shown, boolean animated) {
            if (animated && getWidth() > 0) {
                spring.animateToFinalPosition(shown ? 1000f : 0f);
            } else {
                spring.cancel();
                value = shown ? 1f : 0f;
                arrange();
            }
        }
    }
}
