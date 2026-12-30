package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.motion.MotionTokens;

/** The smoked-glass list that grows out of the More button. A finger can press, slide over the rows and let go on one. */
@SuppressLint("ViewConstructor")
public class CallMorePopoverView extends FrameLayout {

    private static final int WIDTH_DP = 200, ROW_DP = 42, PAD_DP = 9, RADIUS_DP = 24, GAP_DP = 9, SIDE_DP = 16;
    private static final int SMOKE = 0xC716161A, SMOKE_OVER_VIDEO = 0xEB16161A;

    public interface Listener {
        void onOpenChanged(boolean open);
    }

    private final CallBackdropView backdrop;
    private final Listener listener;
    private final CallGlass glass = new CallGlass();
    private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF source = new RectF(), panel = new RectF(), shape = new RectF(), row = new RectF();
    private final int[] own = new int[2], other = new int[2];
    private float progress;
    private boolean open, dragged, pressedOutside;
    private @Nullable ValueAnimator animator;
    private @Nullable View anchor;
    private @Nullable Row hovered;

    private static final class Row extends TextView {
        private final Drawable icon;
        private final @Nullable Drawable check;
        private final Runnable action;
        private final boolean checked;

        Row(Context context, int iconRes, String text, @Nullable Boolean checked, Runnable action) {
            super(context);
            this.action = action;
            this.checked = checked != null && checked;
            icon = white(context, iconRes);
            check = this.checked ? white(context, R.drawable.msg_text_check) : null;
            setText(text);
            setTextColor(0xF2FFFFFF);
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            setTypeface(AndroidUtilities.semibold());
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            setPadding(dp(52), 0, dp(check != null ? 40 : 14), 0);
            setFocusable(true);
            setClickable(true);
            if (checked != null) {
                setAccessibilityDelegate(new AccessibilityDelegate() {
                    @Override
                    public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfo info) {
                        super.onInitializeAccessibilityNodeInfo(host, info);
                        info.setCheckable(true);
                        info.setChecked(Row.this.checked);
                    }
                });
            }
        }

        private static Drawable white(Context context, int res) {
            final Drawable drawable = context.getResources().getDrawable(res).mutate();
            drawable.setColorFilter(new PorterDuffColorFilter(0xF2FFFFFF, PorterDuff.Mode.SRC_IN));
            return drawable;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            draw(canvas, icon, dp(30), dp(11));
            if (check != null) {
                draw(canvas, check, getWidth() - dp(24), dp(10));
            }
        }

        private void draw(Canvas canvas, Drawable drawable, int cx, int half) {
            final int cy = getHeight() / 2;
            drawable.setBounds(cx - half, cy - half, cx + half, cy + half);
            drawable.draw(canvas);
        }
    }

    public CallMorePopoverView(Context context, CallBackdropView backdrop, Listener listener) {
        super(context);
        this.backdrop = backdrop;
        this.listener = listener;
        setWillNotDraw(false);
        highlight.setColor(0x24FFFFFF);
        setVisibility(GONE);
    }

    public void clear() {
        removeAllViews();
        hovered = null;
    }

    public void add(int icon, String text, @Nullable Boolean checked, Runnable action) {
        final Row item = new Row(getContext(), icon, text, checked, action);
        item.setOnClickListener(v -> choose((Row) v));
        addView(item);
    }

    public boolean isOpen() {
        return open;
    }

    public void open(View anchor) {
        if (open || getChildCount() == 0) {
            return;
        }
        this.anchor = anchor;
        open = true;
        setVisibility(VISIBLE);
        requestLayout();
        animateTo(1f);
        listener.onOpenChanged(true);
    }

    public void close() {
        if (!open) {
            return;
        }
        open = dragged = false;
        hover(null, false);
        animateTo(0f);
        listener.onOpenChanged(false);
    }

    private void animateTo(float target) {
        if (animator != null) {
            animator.cancel();
        }
        if (MotionTokens.reduced()) {
            progress = target;
            setVisibility(target > 0f ? VISIBLE : GONE);
            invalidate();
            return;
        }
        final ValueAnimator next = animator = (target > 0f ? MotionTokens.MORPH : MotionTokens.EXIT).applyTo(ValueAnimator.ofFloat(progress, target));
        next.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            fadeRows();
            invalidate();
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animator == next && !open) {
                    setVisibility(GONE);
                }
            }
        });
        next.start();
    }

    private void fadeRows() {
        final float alpha = Math.max(0f, Math.min(1f, (progress - 0.4f) / 0.45f));
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setAlpha(alpha);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        int widest = dp(WIDTH_DP);
        for (int i = 0; i < getChildCount(); i++) {
            final Row item = (Row) getChildAt(i);
            widest = Math.max(widest, (int) Math.ceil(item.getPaint().measureText(item.getText().toString())) + item.getPaddingLeft() + item.getPaddingRight());
        }
        widest = Math.min(widest, width - 2 * dp(SIDE_DP));
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(widest, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(ROW_DP), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, MeasureSpec.getSize(heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (anchor == null || getChildCount() == 0) {
            return;
        }
        getLocationInWindow(own);
        anchor.getLocationInWindow(other);
        final float r = dp(CallControlButtonView.SIZE_DP) / 2f;
        final float cx = other[0] - own[0] + anchor.getWidth() * anchor.getScaleX() / 2f, cy = other[1] - own[1] + r;
        source.set(cx - r, cy - r, cx + r, cy + r);
        final int width = getChildAt(0).getMeasuredWidth(), height = getChildCount() * dp(ROW_DP) + 2 * dp(PAD_DP);
        panel.right = Math.min(getWidth() - dp(SIDE_DP), cx + r + dp(12));
        panel.left = panel.right - width;
        panel.bottom = source.top - dp(GAP_DP);
        panel.top = panel.bottom - height;
        int y = Math.round(panel.top) + dp(PAD_DP);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).layout(Math.round(panel.left), y, Math.round(panel.left) + width, y + dp(ROW_DP));
            y += dp(ROW_DP);
        }
        fadeRows();
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (progress <= 0f) {
            return;
        }
        shape.set(lerp(source.left, panel.left, progress), lerp(source.top, panel.top, progress), lerp(source.right, panel.right, progress), lerp(source.bottom, panel.bottom, progress));
        final float corner = Math.max(0f, Math.min(lerp(source.width() / 2f, dpf2(RADIUS_DP), Math.min(1f, progress)), Math.min(shape.width(), shape.height()) / 2f));
        final float presence = Math.min(1f, progress / 0.25f);
        final int smoke = backdrop.isVideo() ? SMOKE_OVER_VIDEO : SMOKE;
        glass.tinted(canvas, shape, corner, Math.round((smoke >>> 24) * presence) << 24 | smoke & 0xFFFFFF);
        glass.sheen(canvas, shape, corner, 0.62f * presence);
        if (hovered != null) {
            row.set(hovered.getLeft() + dp(6), hovered.getTop(), hovered.getRight() - dp(6), hovered.getBottom());
            canvas.drawRoundRect(row, dp(16), dp(16), highlight);
        }
        canvas.save();
        canvas.clipRect(shape);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private @Nullable Row rowAt(float x, float y) {
        if (x >= panel.left && x <= panel.right) {
            for (int i = 0; i < getChildCount(); i++) {
                final View child = getChildAt(i);
                if (y >= child.getTop() && y < child.getBottom()) {
                    return (Row) child;
                }
            }
        }
        return null;
    }

    private void hover(@Nullable Row next, boolean tick) {
        if (hovered != next) {
            hovered = next;
            if (tick && next != null) {
                HapticEngine.play(HapticTier.MICRO_TICK);
            }
            invalidate();
        }
    }

    private void choose(Row chosen) {
        if (open) {
            HapticEngine.play(HapticTier.SOFT_TAP);
            close();
            chosen.action.run();
        }
    }

    void beginDrag() {
        dragged = open;
    }

    boolean isDragged() {
        return dragged;
    }

    /** Follows a finger that is still held on the More button. Letting go outside the rows leaves the list open. */
    void drag(MotionEvent event) {
        getLocationOnScreen(own);
        final Row under = rowAt(event.getRawX() - own[0], event.getRawY() - own[1]);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                hover(under, true);
                break;
            case MotionEvent.ACTION_UP:
                dragged = false;
                if (under != null) {
                    choose(under);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                dragged = false;
                hover(null, false);
                break;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!open) {
            return false;
        }
        final Row under = rowAt(event.getX(), event.getY());
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedOutside = !panel.contains(event.getX(), event.getY());
                hover(under, false);
                break;
            case MotionEvent.ACTION_MOVE:
                hover(under, true);
                break;
            case MotionEvent.ACTION_UP:
                if (under != null) {
                    choose(under);
                } else if (pressedOutside) {
                    HapticEngine.play(HapticTier.SOFT_TAP);
                    close();
                } else {
                    hover(null, false);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                hover(null, false);
                break;
        }
        return true;
    }
}
