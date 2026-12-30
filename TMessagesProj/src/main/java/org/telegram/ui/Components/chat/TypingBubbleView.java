package org.telegram.ui.Components.chat;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.SharedConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.CubicBezierInterpolator;

/** Three pulsing dots in an incoming bubble, placed where the next message will appear. */
public class TypingBubbleView extends View implements ViewTreeObserver.OnPreDrawListener {

    private static final int DOTS = 3;
    private static final float CYCLE_MS = 1200f;

    private final RecyclerView listView;
    private final Theme.ResourcesProvider resourcesProvider;
    private final Runnable onSpaceChanged;
    private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ImageReceiver avatar = new ImageReceiver(this);
    private final AvatarDrawable avatarDrawable = new AvatarDrawable();
    private boolean hasAvatar;
    private boolean shown;
    private float progress;
    private @Nullable ValueAnimator animator;

    public TypingBubbleView(Context context, RecyclerView listView, Theme.ResourcesProvider resourcesProvider, Runnable onSpaceChanged) {
        super(context);
        this.listView = listView;
        this.resourcesProvider = resourcesProvider;
        this.onSpaceChanged = onSpaceChanged;
        avatar.setRoundRadius(dp(18));
        setVisibility(GONE);
    }

    public void show(boolean show, @Nullable TLRPC.User user) {
        if (show) {
            hasAvatar = user != null;
            if (hasAvatar) {
                avatarDrawable.setInfo(user);
                avatar.setForUserOrChat(user, avatarDrawable);
            }
            invalidate();
        }
        if (shown == show) {
            return;
        }
        shown = show;
        if (animator != null) {
            animator.cancel();
        }
        if (show) {
            setVisibility(VISIBLE);
        }
        animator = ValueAnimator.ofFloat(progress, show ? 1f : 0f);
        animator.setDuration(!SharedConfig.animationsEnabled() ? 0 : show ? 320 : 180);
        animator.setInterpolator(show ? CubicBezierInterpolator.EASE_OUT_QUINT : CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            onSpaceChanged.run();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animator == animation && !shown) {
                    setVisibility(GONE);
                }
            }
        });
        animator.start();
    }

    public float getSpace() {
        return dp(46) * progress;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(dp(132), dp(48));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        avatar.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        avatar.onDetachedFromWindow();
        getViewTreeObserver().removeOnPreDrawListener(this);
        if (animator != null) {
            animator.end();
        }
    }

    @Override
    public boolean onPreDraw() {
        if (getVisibility() != VISIBLE) {
            return true;
        }
        final RecyclerView.Adapter<?> adapter = listView.getAdapter();
        final boolean empty = adapter == null || adapter.getItemCount() == 0;
        float bottom = empty ? listView.getHeight() - listView.getPaddingBottom() : listView.getHeight() + getHeight();
        for (int i = 0; i < listView.getChildCount(); i++) {
            final View child = listView.getChildAt(i);
            if (listView.getChildAdapterPosition(child) == 0) {
                bottom = child.getBottom();
                break;
            }
        }
        setTranslationX(listView.getPaddingLeft());
        setTranslationY(listView.getY() + bottom - getTop());
        return true;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (progress <= 0f) {
            return;
        }
        final float left = dp(hasAvatar ? 56 : 16), top = dp(3), width = dp(64), height = dp(38);
        final float bottom = top + height;
        if (hasAvatar) {
            avatar.setImageCoords(dp(8), bottom - dp(36), dp(36), dp(36));
            avatar.setAlpha(progress);
            avatar.draw(canvas);
        }

        final float time = getDrawingTime() % (long) CYCLE_MS / CYCLE_MS;
        final boolean animated = SharedConfig.animationsEnabled();
        final float breath = animated ? 1f + 0.015f * (float) Math.sin(time * 2 * Math.PI) : 1f;
        final float scale = (0.5f + 0.5f * progress) * breath;
        canvas.save();
        canvas.scale(scale, scale, left, bottom);

        bubblePaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_chat_inBubble, resourcesProvider), progress));
        bubblePaint.setShadowLayer(dpf2(1.6f), 0, dpf2(0.6f), Theme.multAlpha(0x38000000, progress));
        canvas.drawCircle(left - dp(3), bottom + dpf2(1.5f), dpf2(2.8f), bubblePaint);
        canvas.drawCircle(left + dp(6), bottom - dp(5), dpf2(6), bubblePaint);
        canvas.drawRoundRect(left, top, left + width, bottom, height / 2f, height / 2f, bubblePaint);

        final int color = Theme.getColor(Theme.key_chat_inTimeText, resourcesProvider) | 0xFF000000;
        for (int i = 0; i < DOTS; i++) {
            final float wave = animated ? 0.5f + 0.5f * (float) Math.sin((time - i * 0.18f) * 2 * Math.PI) : 0.5f;
            dotPaint.setColor(Theme.multAlpha(color, (0.35f + 0.55f * wave) * progress));
            canvas.drawCircle(left + width / 2f + (i - 1) * dp(13), top + height / 2f, dpf2(3.8f + 0.5f * wave), dotPaint);
        }
        canvas.restore();
        if (animated) {
            postInvalidateOnAnimation();
        }
    }
}
