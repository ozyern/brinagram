/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import android.view.HapticFeedbackConstants;
import org.telegram.ui.Components.glass.LiquidGlassStyle;
import org.telegram.ui.Components.glass.GlassMenuDrawable;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.utils.ViewOutlineProviderImpl;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.PopupSwipeBackLayout;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class ActionBarPopupWindow extends PopupWindow {

    private static Method layoutInScreenMethod;
    private static final Field superListenerField;
    private static DecelerateInterpolator decelerateInterpolator = new DecelerateInterpolator();
    private AnimatorSet windowAnimatorSet;
    private boolean animationEnabled = true;
    private int dismissAnimationDuration = 150;
    private boolean isClosingAnimated;
    private int currentAccount = UserConfig.selectedAccount;
    private boolean pauseNotifications;
    private long outEmptyTime = -1;
    private boolean scaleOut;

    static {
        Field f = null;
        try {
            f = PopupWindow.class.getDeclaredField("mOnScrollChangedListener");
            f.setAccessible(true);
        } catch (NoSuchFieldException e) {
            /* ignored */
        }
        superListenerField = f;
    }

    private static final ViewTreeObserver.OnScrollChangedListener NOP = () -> {
        /* do nothing */
    };

    private ViewTreeObserver.OnScrollChangedListener mSuperScrollListener;
    private ViewTreeObserver mViewTreeObserver;
    private AnimationNotificationsLocker notificationsLocker = new AnimationNotificationsLocker();

    public void setScaleOut(boolean b) {
        scaleOut = b;
    }

    public interface OnDispatchKeyEventListener {
        void onDispatchKeyEvent(KeyEvent keyEvent);
    }

    public static class ActionBarPopupWindowLayout extends FrameLayout {
        public final static int FLAG_USE_SWIPEBACK = 1;
        public final static int FLAG_SHOWN_FROM_BOTTOM = 2;
        public final static int FLAG_DONT_USE_SCROLLVIEW = 4;
        public boolean updateAnimation;
        public boolean clipChildren;
        public boolean swipeBackGravityRight;
        public boolean swipeBackGravityBottom;

        private OnDispatchKeyEventListener mOnDispatchKeyEventListener;
        private float backScaleX = 1;
        private float backScaleY = 1;
        private boolean startAnimationPending = false;
        private int backAlpha = 255;
        private int lastStartedChild = 0;
        public boolean shownFromBottom;
        private boolean animationEnabled = true;
        private ArrayList<AnimatorSet> itemAnimators;
        private HashMap<View, Integer> positions = new HashMap<>();
        private int gapStartY = -1000000;
        private int gapEndY = -1000000;
        private final Rect bgPaddings = new Rect();
        private onSizeChangedListener onSizeChangedListener;
        private float reactionsEnterProgress = 1f;

        private PopupSwipeBackLayout swipeBackLayout;
        @Nullable
        private ScrollView scrollView;
        protected LinearLayout linearLayout;

        private int backgroundColor = Color.WHITE;
        protected Drawable backgroundDrawable;

        private boolean fitItems;
        private final Theme.ResourcesProvider resourcesProvider;
        private View topView;
        protected ActionBarPopupWindow window;

        public int subtractBackgroundHeight;
        Rect rect;

        public Rect getPadding() {
            return bgPaddings;
        }

        public ActionBarPopupWindowLayout(Context context) {
            this(context, null);
        }

        public ActionBarPopupWindowLayout(Context context, Theme.ResourcesProvider resourcesProvider) {
            this(context, R.drawable.popup_fixed_alert2, resourcesProvider);
        }

        public ActionBarPopupWindowLayout(Context context, int resId, Theme.ResourcesProvider resourcesProvider) {
            this(context, resId, resourcesProvider, 0);
        }

        public ActionBarPopupWindowLayout(Context context, int resId, Theme.ResourcesProvider resourcesProvider, int flags) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            if (resId != 0) {
                backgroundDrawable = getResources().getDrawable(resId).mutate();
                if (resId == R.drawable.popup_fixed_alert2 || resId == R.drawable.popup_fixed_alert4) {
                    final GlassMenuDrawable menu = new GlassMenuDrawable(backgroundDrawable);
                    menu.setGlassHost(this, false);
                    backgroundDrawable = menu;
                }
                setPadding(dp(8), dp(8), dp(8), dp(8));
            }
            if (backgroundDrawable != null) {
                backgroundDrawable.getPadding(bgPaddings);
                setBackgroundColor(getThemedColor(Theme.key_actionBarDefaultSubmenuBackground));
                if (backgroundDrawable instanceof GlassMenuDrawable) {
                    // setBackgroundColor skips a color equal to its white default, as on light themes
                    ((GlassMenuDrawable) backgroundDrawable).setBaseColor(getThemedColor(Theme.key_actionBarDefaultSubmenuBackground));
                }
            }


            setWillNotDraw(false);

            if ((flags & FLAG_SHOWN_FROM_BOTTOM) > 0) {
                shownFromBottom = true;
            }

            if ((flags & FLAG_USE_SWIPEBACK) > 0) {
                swipeBackLayout = new PopupSwipeBackLayout(context, resourcesProvider);
                addView(swipeBackLayout, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            }

            if ((flags & FLAG_DONT_USE_SCROLLVIEW) == 0) {
                try {
                    scrollView = new ScrollView(context);
                    scrollView.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
                        @Override
                        public void onScrollChanged() {
                            invalidate();
                        }
                    });
                    scrollView.setVerticalScrollBarEnabled(false);
                    if (swipeBackLayout != null) {
                        swipeBackLayout.addView(scrollView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, shownFromBottom ? Gravity.BOTTOM : Gravity.TOP));
                    } else {
                        addView(scrollView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
                    }
                } catch (Throwable e) {
                    FileLog.e(e);
                }
            }

            linearLayout = new LinearLayout(context) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    if (fitItems) {
                        int maxWidth = 0;
                        int fixWidth = 0;
                        gapStartY = -1000000;
                        gapEndY = -1000000;
                        ArrayList<View> viewsToFix = null;
                        for (int a = 0, N = getChildCount(); a < N; a++) {
                            View view = getChildAt(a);
                            if (view.getVisibility() == GONE) {
                                continue;
                            }
                            Object tag = view.getTag(R.id.width_tag);
                            Object tag2 = view.getTag(R.id.object_tag);
                            Object fitToWidth = view.getTag(R.id.fit_width_tag);
                            if (tag != null) {
                                view.getLayoutParams().width = LayoutHelper.WRAP_CONTENT;
                            }
                            measureChildWithMargins(view, widthMeasureSpec, 0, heightMeasureSpec, 0);
                            if (fitToWidth != null) {

                            } else if (!(tag instanceof Integer) && tag2 == null) {
                                maxWidth = Math.max(maxWidth, view.getMeasuredWidth());
                                continue;
                            } else if (tag instanceof Integer) {
                                fixWidth = Math.max((Integer) tag, view.getMeasuredWidth());
                                gapStartY = view.getMeasuredHeight();
                                gapEndY = gapStartY + dp(6);
                            }
                            if (viewsToFix == null) {
                                viewsToFix = new ArrayList<>();
                            }
                            viewsToFix.add(view);
                        }
                        if (viewsToFix != null) {
                            for (int a = 0, N = viewsToFix.size(); a < N; a++) {
                                viewsToFix.get(a).getLayoutParams().width = Math.max(maxWidth, fixWidth);
                            }
                        }
                    }
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }

                @Override
                protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
                    if (child instanceof GapView && backgroundDrawable != null && !isGlass()) {
                        return false;
                    }
                    return super.drawChild(canvas, child, drawingTime);
                }
            };
            linearLayout.setOrientation(LinearLayout.VERTICAL);
            if (isGlass()) {
                linearLayout.setPadding(0, dp(12), 0, dp(12));
            }
            if (scrollView != null) {
                scrollView.addView(linearLayout, new ScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else if (swipeBackLayout != null) {
                swipeBackLayout.addView(linearLayout, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, shownFromBottom ? Gravity.BOTTOM : Gravity.TOP));
            } else {
                addView(linearLayout, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            }
        }

        /** A menu of liquid glass: it opens out of a droplet, and its rows come in with it. */
        public boolean isGlass() {
            // a menu in two parts draws its background twice, which one droplet cannot be
            return backgroundDrawable instanceof GlassMenuDrawable && ((GlassMenuDrawable) backgroundDrawable).isGlass() && gapStartY == -1000000;
        }

        private void drawGlassContent(Canvas canvas) {
            final GlassMenuDrawable menu = (GlassMenuDrawable) backgroundDrawable;
            final float shown = menu.contentAlpha();
            if (shown <= 0f) {
                return;
            }
            final RectF now = menu.currentPanel(), full = menu.fullPanel();
            final int save = shown < 1f ? canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (255 * shown)) : canvas.save();
            if (path == null) {
                path = new Path();
            } else {
                path.rewind();
            }
            path.addRoundRect(now, menu.currentCorner(), menu.currentCorner(), Path.Direction.CW);
            canvas.clipPath(path);
            if (full.width() > 0 && full.height() > 0) {
                final float scale = Math.min(now.width() / full.width(), now.height() / full.height());
                canvas.translate(now.centerX(), now.centerY());
                canvas.scale(scale, scale);
                canvas.translate(-full.centerX(), -full.centerY());
            }
            drawRowPill(canvas);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }

        @Nullable
        public PopupSwipeBackLayout getSwipeBack() {
            return swipeBackLayout;
        }

        public int addViewToSwipeBack(View v) {
            swipeBackLayout.addView(v, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, shownFromBottom ? Gravity.BOTTOM : Gravity.TOP));
            return swipeBackLayout.getChildCount() - 1;
        }

        public void setFitItems(boolean value) {
            fitItems = value;
        }

        public void setShownFromBottom(boolean value) {
            shownFromBottom = value;
        }

        public void setDispatchKeyEventListener(OnDispatchKeyEventListener listener) {
            mOnDispatchKeyEventListener = listener;
        }

        public int getBackgroundColor() {
            return backgroundColor;
        }

        public void setBackgroundColor(int color) {
            if (backgroundColor != color && backgroundDrawable != null) {
                backgroundDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor = color, PorterDuff.Mode.MULTIPLY));
                if (backgroundDrawable instanceof GlassMenuDrawable) {
                    ((GlassMenuDrawable) backgroundDrawable).setBaseColor(color);
                }
            }
        }

        // ---- pressed row: one pill that travels between rows and follows the finger ----

        private org.telegram.ui.Components.glass.LiquidLens rowPill;
        private final Rect rowRect = new Rect();
        private View touchRow;
        private View downRow;
        private View pillRow;
        private boolean slidingOverRows;
        private boolean fingerDown;
        private float fingerX, fingerY;
        private float downTouchX, downTouchY;
        private float leanX, leanY;

        private org.telegram.ui.Components.glass.LiquidLens rowPill() {
            if (rowPill == null) {
                // a solid pill, quick between rows: it neither clears nor stretches like the tab lenses
                rowPill = new org.telegram.ui.Components.glass.LiquidLens(this)
                    .setSwell(0.01f, 0.04f)
                    .setStretch(0f)
                    .setClearing(0f)
                    .setStiffness(900f)
                    .setTugDp(0f);
                rowPill.setVisible(false, false);
            }
            return rowPill;
        }

        /** The row's rect in this layout's coordinates, or false if it is not inside this layout. */
        private boolean getRowRect(View row, Rect out) {
            float x = 0, y = 0;
            View view = row;
            while (view != this) {
                x += view.getLeft() + view.getTranslationX();
                y += view.getTop() + view.getTranslationY();
                final android.view.ViewParent parent = view.getParent();
                if (!(parent instanceof View)) {
                    return false;
                }
                view = (View) parent;
                if (view != this) {
                    x -= view.getScrollX();
                    y -= view.getScrollY();
                }
            }
            out.set((int) x, (int) y, (int) x + row.getWidth(), (int) y + row.getHeight());
            return true;
        }

        private View findRowAt(float x, float y) {
            for (int a = 0, N = linearLayout.getChildCount(); a < N; a++) {
                final View child = linearLayout.getChildAt(a);
                if (child instanceof ActionBarMenuSubItem && child.getVisibility() == VISIBLE && child.isEnabled()
                        && getRowRect(child, rowRect) && rowRect.contains((int) x, (int) y)) {
                    return child;
                }
            }
            return null;
        }

        private boolean canSlideOverRows() {
            return swipeBackLayout == null && (scrollView == null || linearLayout.getMeasuredHeight() <= scrollView.getMeasuredHeight());
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            fingerX = ev.getX();
            fingerY = ev.getY();
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    fingerDown = true;
                    slidingOverRows = false;
                    downTouchX = fingerX;
                    downTouchY = fingerY;
                    downRow = touchRow = findRowAt(fingerX, fingerY);
                    invalidate();
                    break;
                case MotionEvent.ACTION_MOVE: {
                    final View row = findRowAt(fingerX, fingerY);
                    final int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                    if (!slidingOverRows && canSlideOverRows() && row != downRow
                            && Math.hypot(fingerX - downTouchX, fingerY - downTouchY) > slop) {
                        slidingOverRows = true;
                        final MotionEvent cancel = MotionEvent.obtain(ev);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                    }
                    if (row != touchRow) {
                        touchRow = row;
                        if (slidingOverRows && row != null) {
                            try {
                                performHapticFeedback(android.view.HapticFeedbackConstants.TEXT_HANDLE_MOVE);
                            } catch (Exception ignored) {
                            }
                        }
                    }
                    invalidate();
                    if (slidingOverRows) {
                        return true;
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    final boolean wasSliding = slidingOverRows;
                    final View row = touchRow;
                    fingerDown = false;
                    slidingOverRows = false;
                    touchRow = downRow = null;
                    invalidate();
                    if (wasSliding) {
                        if (ev.getActionMasked() == MotionEvent.ACTION_UP && row != null) {
                            row.performClick();
                        }
                        return true;
                    }
                    break;
                }
            }
            return super.dispatchTouchEvent(ev);
        }

        /** Updates the pill and the panel's lean towards the finger; call before drawing content. */
        private void updatePressFeedback() {
            View row = fingerDown ? touchRow : null;
            if (!fingerDown) {
                // a row can also be highlighted by the long-press drag on the menu's button
                for (int a = 0, N = linearLayout.getChildCount(); a < N; a++) {
                    final View child = linearLayout.getChildAt(a);
                    if (child instanceof ActionBarMenuSubItem && child.isSelected() && child.getVisibility() == VISIBLE) {
                        row = child;
                        break;
                    }
                }
            }
            if (row != null || rowPill != null) {
                final org.telegram.ui.Components.glass.LiquidLens pill = rowPill();
                if (row != pillRow) {
                    pill.setVisible(row != null, true);
                    pillRow = row;
                }
                pill.setPressed(row != null);
                if (row != null && getRowRect(row, rowRect)) {
                    pill.setTarget(rowRect.left + dp(2), rowRect.top + dp(1), rowRect.right - dp(2), rowRect.bottom - dp(1), false);
                }
                pill.step();
            }

            float targetLeanX = 0f, targetLeanY = 0f;
            if (fingerDown && getWidth() > 0 && getHeight() > 0) {
                targetLeanX = Math.max(-1f, Math.min(1f, (fingerX - getWidth() / 2f) / (getWidth() / 2f))) * dp(2);
                targetLeanY = Math.max(-1f, Math.min(1f, (fingerY - getHeight() / 2f) / (getHeight() / 2f))) * dp(3);
            }
            leanX += (targetLeanX - leanX) * 0.25f;
            leanY += (targetLeanY - leanY) * 0.25f;
            if (Math.abs(targetLeanX - leanX) > 0.2f || Math.abs(targetLeanY - leanY) > 0.2f) {
                invalidate();
            } else {
                leanX = targetLeanX;
                leanY = targetLeanY;
            }
        }

        private void drawRowPill(Canvas canvas) {
            if (rowPill == null || !rowPill.isVisible()) {
                return;
            }
            final boolean dark = androidx.core.graphics.ColorUtils.calculateLuminance(backgroundColor | 0xFF000000) < 0.5f;
            rowPill.drawBody(canvas, isGlass() ? (dark ? 0x1FFFFFFF : 0x1F000000) : dark ? 0x40FFFFFF : 0x14000000, dark);
        }

        @Keep
        public void setBackAlpha(int value) {
            if (backAlpha != value) {
                invalidate();
            }
            backAlpha = value;
        }

        @Keep
        public int getBackAlpha() {
            return backAlpha;
        }

        @Keep
        public void setBackScaleX(float value) {
            if (backScaleX != value) {
                backScaleX = value;
                invalidate();
                if (onSizeChangedListener != null) {
                    onSizeChangedListener.onSizeChanged();
                }
            }
        }

        @Keep
        public void setBackScaleY(float value) {
            if (backScaleY != value) {
                backScaleY = value;
                if (animationEnabled && updateAnimation) {
                    int height = getMeasuredHeight() - dp(16);
                    if (shownFromBottom) {
                        for (int a = lastStartedChild; a >= 0; a--) {
                            View child = getItemAt(a);
                            if (child == null || child.getVisibility() != VISIBLE || child instanceof GapView) {
                                continue;
                            }
                            Integer position = positions.get(child);
                            if (position != null && height - (position * dp(48) + dp(32)) > value * height) {
                                break;
                            }
                            lastStartedChild = a - 1;
                            startChildAnimation(child);
                        }
                    } else {
                        int count = getItemsCount();
                        int h = 0;
                        for (int a = 0; a < count; a++) {
                            View child = getItemAt(a);
                            if (child.getVisibility() != VISIBLE) {
                                continue;
                            }
                            h += child.getMeasuredHeight();
                            if (a < lastStartedChild) {
                                continue;
                            }
                            Integer position = positions.get(child);
                            if (position != null && h - dp(24) > value * height) {
                                break;
                            }
                            lastStartedChild = a + 1;
                            startChildAnimation(child);
                        }
                    }
                }
                invalidate();
                if (onSizeChangedListener != null) {
                    onSizeChangedListener.onSizeChanged();
                }
            }
        }

        @Override
        public void setBackground(Drawable background) {
            if (backgroundDrawable instanceof GlassMenuDrawable
                    && background instanceof org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable) {
                return;
            }
            super.setBackground(background);
        }

        @Override
        public void setBackgroundDrawable(Drawable drawable) {
            backgroundColor = Color.WHITE;
            backgroundDrawable = drawable;
            if (backgroundDrawable != null) {
                backgroundDrawable.getPadding(bgPaddings);
            }
        }

        private void startChildAnimation(View child) {
            if (animationEnabled) {
                AnimatorSet animatorSet = new AnimatorSet();
                animatorSet.playTogether(
                        ObjectAnimator.ofFloat(child, View.ALPHA, 0f, child.isEnabled() ? 1f : 0.5f),
                        ObjectAnimator.ofFloat(child, View.TRANSLATION_Y, dp(shownFromBottom ? 6 : -6), 0));
                animatorSet.setDuration(180);
                animatorSet.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        itemAnimators.remove(animatorSet);

                        if (child instanceof ActionBarMenuSubItem) {
                            ((ActionBarMenuSubItem) child).onItemShown();
                        }
                    }
                });
                animatorSet.setInterpolator(decelerateInterpolator);
                animatorSet.start();
                if (itemAnimators == null) {
                    itemAnimators = new ArrayList<>();
                }
                itemAnimators.add(animatorSet);
            }
        }

        public void setAnimationEnabled(boolean value) {
            animationEnabled = value;
        }

        @Override
        public void addView(View child) {
            linearLayout.addView(child);
        }

        public void addView(View child, LinearLayout.LayoutParams layoutParams) {
            linearLayout.addView(child, layoutParams);
        }

        public int getViewsCount() {
            return linearLayout.getChildCount();
        }

        public int precalculateHeight() {
            int MOST_SPEC = View.MeasureSpec.makeMeasureSpec(dp(1000), View.MeasureSpec.AT_MOST);
            linearLayout.measure(MOST_SPEC, MOST_SPEC);
            return linearLayout.getMeasuredHeight();
        }

        public void removeInnerViews() {
            linearLayout.removeAllViews();
        }

        public float getBackScaleX() {
            return backScaleX;
        }

        public float getBackScaleY() {
            return backScaleY;
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (mOnDispatchKeyEventListener != null) {
                mOnDispatchKeyEventListener.onDispatchKeyEvent(event);
            }
            return super.dispatchKeyEvent(event);
        }

        Path path;

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (swipeBackGravityRight) {
                setTranslationX(getMeasuredWidth() * (1f - backScaleX));
                if (topView != null) {
                    topView.setTranslationX(getMeasuredWidth() * (1f - backScaleX));
                    topView.setAlpha(1f - swipeBackLayout.transitionProgress);
                    float h = topView.getMeasuredHeight() - dp(16);
                    float yOffset = -h * swipeBackLayout.transitionProgress;
                    topView.setTranslationY(yOffset);
                    setTranslationY(yOffset);
                }
            }
            if (swipeBackGravityBottom) {
                setTranslationY(getMeasuredHeight() * (1f - backScaleY));
            }
            updatePressFeedback();
            final int leanSave = canvas.save();
            canvas.translate(leanX, leanY);
            if (backgroundDrawable != null) {
                int start = gapStartY - (scrollView == null ? 0 : scrollView.getScrollY());
                int end = gapEndY - (scrollView == null ? 0 : scrollView.getScrollY());
                boolean hasGap = false;
                for (int i = 0; i < linearLayout.getChildCount(); i++) {
                    if (linearLayout.getChildAt(i) instanceof GapView && linearLayout.getChildAt(i).getVisibility() == View.VISIBLE) {
                        hasGap = true;
                        break;
                    }
                }
                for (int a = 0; a < 2; a++) {
                    if (a == 1 && start < -dp(16)) {
                        break;
                    }
                    int saveCount = canvas.getSaveCount();
                    boolean applyAlpha = true;
                    if (hasGap && backAlpha != 255) {
                        canvas.saveLayerAlpha(0, bgPaddings.top, getMeasuredWidth(), getMeasuredHeight(), backAlpha, Canvas.ALL_SAVE_FLAG);
                        applyAlpha = false;
                    }  else if (gapStartY != -1000000) {
                        canvas.save();
                        canvas.clipRect(0, bgPaddings.top, getMeasuredWidth(), getMeasuredHeight());
                    }
                    backgroundDrawable.setAlpha(applyAlpha ? backAlpha : 255);
                    if (shownFromBottom) {
                        final int height = getMeasuredHeight();
                        AndroidUtilities.rectTmp2.set(0, (int) (height * (1.0f - backScaleY)), (int) (getMeasuredWidth() * backScaleX), height);
                    } else {
                        if (start > -dp(16)) {
                            int h = (int) (getMeasuredHeight() * backScaleY);
                            if (a == 0) {
                                if (swipeBackLayout != null && swipeBackLayout.stickToRight) {
                                    AndroidUtilities.rectTmp2.set(getMeasuredWidth() - (int) (getMeasuredWidth() * backScaleX), (scrollView == null ? 0 : -scrollView.getScrollY()) + (gapStartY != -1000000 ? dp(1) : 0), getMeasuredWidth(), (gapStartY != -1000000 ? Math.min(h, start + dp(16)) : h) - subtractBackgroundHeight);
                                } else {
                                    AndroidUtilities.rectTmp2.set(0, (scrollView == null ? 0 : -scrollView.getScrollY()) + (gapStartY != -1000000 ? dp(1) : 0), (int) (getMeasuredWidth() * backScaleX), (gapStartY != -1000000 ? Math.min(h, start + dp(16)) : h) - subtractBackgroundHeight);
                                }
                            } else {
                                if (h < end) {
                                    if (gapStartY != -1000000) {
                                        canvas.restore();
                                    }
                                    continue;
                                }
                                if (swipeBackLayout != null && swipeBackLayout.stickToRight) {
                                    AndroidUtilities.rectTmp2.set(getMeasuredWidth() - (int) (getMeasuredWidth() * backScaleX), end, getMeasuredWidth(), h - subtractBackgroundHeight);
                                } else {
                                    AndroidUtilities.rectTmp2.set(0, end, (int) (getMeasuredWidth() * backScaleX), h - subtractBackgroundHeight);
                                }
                            }
                        } else {
                            if (swipeBackLayout != null && swipeBackLayout.stickToRight) {
                                AndroidUtilities.rectTmp2.set(getMeasuredWidth() - (int) (getMeasuredWidth() * backScaleX), (gapStartY < 0 ? 0 : -dp(16)), getMeasuredWidth(), (int) (getMeasuredHeight() * backScaleY) - subtractBackgroundHeight);
                            } else {
                                AndroidUtilities.rectTmp2.set(0, (gapStartY < 0 ? 0 : -dp(16)), (int) (getMeasuredWidth() * backScaleX), (int) (getMeasuredHeight() * backScaleY) - subtractBackgroundHeight);
                            }
                        }
                    }
                    if (reactionsEnterProgress != 1f) {
                        if (rect == null) {
                            rect = new Rect();
                        }
                        rect.set(AndroidUtilities.rectTmp2.right, AndroidUtilities.rectTmp2.top, AndroidUtilities.rectTmp2.right, AndroidUtilities.rectTmp2.top);
                        AndroidUtilities.lerp(rect, AndroidUtilities.rectTmp2, reactionsEnterProgress, AndroidUtilities.rectTmp2);
                    }
                    backgroundDrawable.setBounds(AndroidUtilities.rectTmp2);
                    backgroundDrawable.draw(canvas);
                    if (clipChildren) {
                        AndroidUtilities.rectTmp2.left += bgPaddings.left;
                        AndroidUtilities.rectTmp2.top += bgPaddings.top;
                        AndroidUtilities.rectTmp2.right -= bgPaddings.right;
                        AndroidUtilities.rectTmp2.bottom -= bgPaddings.bottom;
                        canvas.clipRect(AndroidUtilities.rectTmp2);
                    }
                    if (hasGap && !isGlass()) {
                        canvas.save();
                        AndroidUtilities.rectTmp.set(backgroundDrawable.getBounds());
                        AndroidUtilities.rectTmp.inset(dp(8), dp(8));
                        if (path == null) {
                            path = new Path();
                        } else {
                            path.rewind();
                        }
                        path.addRoundRect(AndroidUtilities.rectTmp, dp(LiquidGlassStyle.MENU_RADIUS_DP), dp(LiquidGlassStyle.MENU_RADIUS_DP), Path.Direction.CW);
                        canvas.clipPath(path);
                        for (int i = 0; i < linearLayout.getChildCount(); i++) {
                            if (linearLayout.getChildAt(i) instanceof GapView && linearLayout.getChildAt(i).getVisibility() == View.VISIBLE) {
                                canvas.save();
                                float x = 0, y = 0;
                                GapView child = (GapView) linearLayout.getChildAt(i);
                                View view = child;
                                while (view != this) {
                                    x += view.getX();
                                    y += view.getY();
                                    view = (View) view.getParent();
                                    if (view == null) {
                                        break;
                                    }
                                }
                                canvas.translate(x, y * (scrollView == null ? 1f : scrollView.getScaleY()) - (scrollView == null ? 0 : scrollView.getScrollY()));
                                child.draw(canvas);
                                canvas.restore();
                            }
                        }
                        canvas.restore();
                    }
                    canvas.restoreToCount(saveCount);
                }
            }
            if (reactionsEnterProgress != 1f) {
                canvas.saveLayerAlpha((float) AndroidUtilities.rectTmp2.left, (float) AndroidUtilities.rectTmp2.top, AndroidUtilities.rectTmp2.right, AndroidUtilities.rectTmp2.bottom, (int) (255 * reactionsEnterProgress), Canvas.ALL_SAVE_FLAG);
                float scale = 0.5f + reactionsEnterProgress * 0.5f;
                canvas.scale(scale, scale, AndroidUtilities.rectTmp2.right, AndroidUtilities.rectTmp2.top);
                drawRowPill(canvas);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else if (isGlass()) {
                drawGlassContent(canvas);
            } else {
                drawRowPill(canvas);
                super.dispatchDraw(canvas);
            }
            canvas.restoreToCount(leanSave);
        }

        public Drawable getBackgroundDrawable() {
            return backgroundDrawable;
        }

        public int getItemsCount() {
            return linearLayout.getChildCount();
        }

        public View getItemAt(int index) {
            return linearLayout.getChildAt(index);
        }

        public void scrollToTop() {
            if (scrollView != null) {
                scrollView.scrollTo(0, 0);
            }
        }

        public void setupRadialSelectors(int color) {
            int count = linearLayout.getChildCount();
            for (int a = 0; a < count; a++) {
                View child = linearLayout.getChildAt(a);
                child.setBackground(Theme.createRadSelectorDrawable(color, a == 0 ? 6 : 0, a == count - 1 ? 6 : 0));
            }
        }

        public void updateRadialSelectors() {
            int count = linearLayout.getChildCount();
            View firstVisible = null;
            View lastVisible = null;
            for (int a = 0; a < count; a++) {
                View child = linearLayout.getChildAt(a);
                if (child.getVisibility() != View.VISIBLE) {
                    continue;
                }
                if (firstVisible == null) {
                    firstVisible = child;
                }
                lastVisible = child;
            }

            boolean prevGap = false;
            for (int a = 0; a < count; a++) {
                View child = linearLayout.getChildAt(a);
                if (child.getVisibility() != View.VISIBLE) {
                    continue;
                }
                Object tag = child.getTag(R.id.object_tag);
                if (child instanceof ActionBarMenuSubItem) {
                    ((ActionBarMenuSubItem) child).updateSelectorBackground(child == firstVisible || prevGap, child == lastVisible);
                }
                if (tag != null) {
                    prevGap = true;
                } else {
                    prevGap = false;
                }
            }
        }

        protected int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }

        public void setOnSizeChangedListener(ActionBarPopupWindow.onSizeChangedListener onSizeChangedListener) {
            this.onSizeChangedListener = onSizeChangedListener;
        }

        public int getVisibleHeight() {
            return (int) (getMeasuredHeight() * backScaleY);
        }

        public void setTopView(View topView) {
            this.topView = topView;
        }

        public void setSwipeBackForegroundColor(int color) {
            getSwipeBack().setForegroundColor(color);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            if (swipeBackLayout != null) {
                swipeBackLayout.invalidateTransforms(!startAnimationPending);
            }
        }

        public void setParentWindow(ActionBarPopupWindow popupWindow) {
            window = popupWindow;
        }

        public void setReactionsTransitionProgress(float transitionEnterProgress) {
            this.reactionsEnterProgress = transitionEnterProgress;
            invalidate();
        }
    }

    public ActionBarPopupWindow() {
        super();
        init();
    }

    public ActionBarPopupWindow(Context context) {
        super(context);
        init();
    }

    public ActionBarPopupWindow(int width, int height) {
        super(width, height);
        init();
    }

    public ActionBarPopupWindow(View contentView) {
        super(contentView);
        init();
    }

    public ActionBarPopupWindow(View contentView, int width, int height, boolean focusable) {
        super(contentView, width, height, focusable);
        init();
    }

    public ActionBarPopupWindow(View contentView, int width, int height) {
        super(contentView, width, height);
        init();
    }

    public void setAnimationEnabled(boolean value) {
        animationEnabled = value;
    }

    @SuppressWarnings("PrivateAPI")
    public void setLayoutInScreen(boolean value) {
        try {
            if (layoutInScreenMethod == null) {
                layoutInScreenMethod = PopupWindow.class.getDeclaredMethod("setLayoutInScreenEnabled", boolean.class);
                layoutInScreenMethod.setAccessible(true);
            }
            layoutInScreenMethod.invoke(this, true);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void init() {
        View contentView = getContentView();
        if (contentView instanceof ActionBarPopupWindowLayout && ((ActionBarPopupWindowLayout) contentView).getSwipeBack() != null) {
            setTouchInterceptor((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    Drawable backgroundDrawable = ((ActionBarPopupWindowLayout) contentView).getBackgroundDrawable();
                    AndroidUtilities.rectTmp.set(backgroundDrawable.getBounds());
                    AndroidUtilities.rectTmp.offset(contentView.getX(), contentView.getY());
                    if (!AndroidUtilities.rectTmp.contains(e.getX(), e.getY())) {
                        dismiss();
                        return true;
                    }
                }
                return false;
            });
        }
        if (superListenerField != null) {
            try {
                mSuperScrollListener = (ViewTreeObserver.OnScrollChangedListener) superListenerField.get(this);
                superListenerField.set(this, NOP);
            } catch (Exception e) {
                mSuperScrollListener = null;
            }
        }
    }

    public void setDismissAnimationDuration(int value) {
        dismissAnimationDuration = value;
    }

    private void unregisterListener() {
        if (mSuperScrollListener != null && mViewTreeObserver != null) {
            if (mViewTreeObserver.isAlive()) {
                mViewTreeObserver.removeOnScrollChangedListener(mSuperScrollListener);
            }
            mViewTreeObserver = null;
        }
    }

    private void registerListener(View anchor) {
        if (mSuperScrollListener != null) {
            ViewTreeObserver vto = (anchor.getWindowToken() != null) ? anchor.getViewTreeObserver() : null;
            if (vto != mViewTreeObserver) {
                if (mViewTreeObserver != null && mViewTreeObserver.isAlive()) {
                    mViewTreeObserver.removeOnScrollChangedListener(mSuperScrollListener);
                }
                if ((mViewTreeObserver = vto) != null) {
                    vto.addOnScrollChangedListener(mSuperScrollListener);
                }
            }
        }
    }

    public void dimBehind() {
        dimBehind(0.2f);
    }

    public void dimBehind(float amount) {
        View container = getContentView().getRootView();
        Context context = getContentView().getContext();
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) container.getLayoutParams();
        p.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        p.dimAmount = amount;
        wm.updateViewLayout(container, p);
    }

    public void setFocusableFlag(boolean enable) {
        View container = getContentView().getRootView();
        Context context = getContentView().getContext();
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) container.getLayoutParams();

        if (p != null) {
            if (enable) {
                p.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            } else {
                p.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            }
            wm.updateViewLayout(container, p);
        }
    }

    private void dismissDim() {
        View container = getContentView().getRootView();
        Context context = getContentView().getContext();
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);

        if (container.getLayoutParams() == null || !(container.getLayoutParams() instanceof WindowManager.LayoutParams)) {
            return;
        }
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) container.getLayoutParams();
        try {
            if ((p.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0) {
                p.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
                p.dimAmount = 0.0f;
                wm.updateViewLayout(container, p);
            }
        } catch (Exception e) {

        }
    }

    @Override
    public void showAsDropDown(View anchor, int xoff, int yoff) {
        try {
            final boolean glass = prepareGlass();
            super.showAsDropDown(anchor, xoff, yoff);
            registerListener(anchor);
            if (glass) {
                openGlass();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** The panel grows from a point near its anchor, a little inside the corner that faces it. */
    private static void updateMenuPivot(ActionBarPopupWindowLayout content) {
        final int width = content.getMeasuredWidth();
        final int height = content.getMeasuredHeight();
        final int[] location = new int[2];
        content.getLocationOnScreen(location);
        final boolean anchoredRight = location[0] + width / 2 >= AndroidUtilities.displaySize.x / 2;
        final float alongWidth = org.telegram.ui.Components.glass.BrinaMotion.PIVOT_ALONG_WIDTH;
        final float alongHeight = org.telegram.ui.Components.glass.BrinaMotion.PIVOT_ALONG_HEIGHT;
        content.setPivotX(width * (anchoredRight ? 1f - alongWidth : alongWidth));
        content.setPivotY(height * (content.shownFromBottom ? 1f - alongHeight : alongHeight));
    }

    /** The droplet of {@code content} and of every other glass menu beside it. */
    private static ArrayList<Animator> glassMorphs(ViewGroup parent, ActionBarPopupWindowLayout content, boolean open) {
        final ArrayList<Animator> morphs = new ArrayList<>();
        morphs.add(((GlassMenuDrawable) content.backgroundDrawable).morph(open));
        for (int i = 0; i < parent.getChildCount(); i++) {
            final View child = parent.getChildAt(i);
            if (child != content && child instanceof ActionBarPopupWindowLayout && ((ActionBarPopupWindowLayout) child).isGlass()) {
                morphs.add(((GlassMenuDrawable) ((ActionBarPopupWindowLayout) child).backgroundDrawable).morph(open));
            }
        }
        return morphs;
    }

    @Nullable
    private ActionBarPopupWindowLayout findMenu() {
        final View root = getContentView();
        if (root instanceof ActionBarPopupWindowLayout) {
            return (ActionBarPopupWindowLayout) root;
        }
        ActionBarPopupWindowLayout menu = null;
        if (root instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
                if (((ViewGroup) root).getChildAt(i) instanceof ActionBarPopupWindowLayout) {
                    menu = (ActionBarPopupWindowLayout) ((ViewGroup) root).getChildAt(i);
                }
            }
        }
        return menu;
    }

    /** Glass menus open out of their droplet whichever way they are shown, not with a window animation. */
    private boolean prepareGlass() {
        final ActionBarPopupWindowLayout menu = animationEnabled && !isShowing() ? findMenu() : null;
        if (menu == null || !menu.isGlass()) {
            return false;
        }
        setAnimationStyle(0);
        return true;
    }

    private void openGlass() {
        startAnimation();
        final View root = getContentView();
        if (root != null) {
            try {
                root.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            } catch (Exception ignore) {}
        }
    }

    private static AnimatorSet createMenuEnterAnimation(ActionBarPopupWindowLayout content) {
        content.startAnimationPending = true;
        content.updateAnimation = false;
        content.setTranslationY(0);
        updateMenuPivot(content);
        final int count = content.getItemsCount();
        content.positions.clear();
        for (int a = 0; a < count; a++) {
            final View child = content.getItemAt(a);
            if (child instanceof GapView) {
                continue;
            }
            child.setTranslationY(0);
            child.setAlpha(child.isEnabled() ? 1f : 0.5f);
        }
        if (content.getSwipeBack() != null) {
            content.getSwipeBack().invalidateTransforms();
        } else {
            content.setBackScaleY(1f);
        }
        content.setBackAlpha(255);

        final AnimatorSet set = new AnimatorSet();
        if (content.isGlass()) {
            content.setScaleX(1f);
            content.setScaleY(1f);
            content.setAlpha(1f);
            set.playTogether(glassMorphs(content.getParent() instanceof ViewGroup ? (ViewGroup) content.getParent() : content, content, true));
            return set;
        }
        final ValueAnimator grow = org.telegram.ui.Components.glass.BrinaMotion.popupEnter(content);
        // the layout may not have had its final position yet when the animation was set up
        grow.addUpdateListener(a -> updateMenuPivot(content));
        set.play(grow);
        return set;
    }

    public static AnimatorSet startAnimation(ActionBarPopupWindowLayout content) {
        final AnimatorSet windowAnimatorSet = createMenuEnterAnimation(content);
        windowAnimatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                content.startAnimationPending = false;
            }
        });
        windowAnimatorSet.start();
        return windowAnimatorSet;
    }

    public void startAnimation() {
        if (animationEnabled) {
            if (windowAnimatorSet != null) {
                return;
            }

            ViewGroup viewGroup = (ViewGroup) getContentView();
            ActionBarPopupWindowLayout content = null;
            if (viewGroup instanceof ActionBarPopupWindowLayout) {
                content = (ActionBarPopupWindowLayout) viewGroup;
            } else {
                for (int i = 0; i < viewGroup.getChildCount(); i++) {
                    if (viewGroup.getChildAt(i) instanceof ActionBarPopupWindowLayout) {
                        content = (ActionBarPopupWindowLayout) viewGroup.getChildAt(i);
                    }
                }
            }
            windowAnimatorSet = createMenuEnterAnimation(content);
            windowAnimatorSet.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    windowAnimatorSet = null;
                    ViewGroup viewGroup = (ViewGroup) getContentView();
                    ActionBarPopupWindowLayout content = null;
                    if (viewGroup instanceof ActionBarPopupWindowLayout) {
                        content = (ActionBarPopupWindowLayout) viewGroup;
                        content.startAnimationPending = false;
                    } else {
                        for (int i = 0; i < viewGroup.getChildCount(); i++) {
                            if (viewGroup.getChildAt(i) instanceof ActionBarPopupWindowLayout) {
                                content = (ActionBarPopupWindowLayout) viewGroup.getChildAt(i);
                                content.startAnimationPending = false;
                            }
                        }
                    }
                    int count = content.getItemsCount();
                    for (int a = 0; a < count; a++) {
                        View child = content.getItemAt(a);
                        if (child instanceof GapView) {
                            continue;
                        }
                        child.setAlpha(child.isEnabled() ? 1f : 0.5f);
                    }
                }
            });
            windowAnimatorSet.start();
        }
    }

    @Override
    public void update(View anchor, int xoff, int yoff, int width, int height) {
        super.update(anchor, xoff, yoff, width, height);
        registerListener(anchor);
    }

    @Override
    public void update(View anchor, int width, int height) {
        super.update(anchor, width, height);
        registerListener(anchor);
    }

    @Override
    public void showAtLocation(View parent, int gravity, int x, int y) {
        final boolean glass = prepareGlass();
        super.showAtLocation(parent, gravity, x, y);
        unregisterListener();
        if (glass) {
            openGlass();
        }
    }

    @Override
    public void dismiss() {
        dismiss(true);
    }

    public void setPauseNotifications(boolean value) {
        pauseNotifications = value;
    }

    public void dismiss(boolean animated) {
        setFocusable(false);
        dismissDim();
        if (windowAnimatorSet != null) {
            if (animated && isClosingAnimated) {
                return;
            }
            windowAnimatorSet.cancel();
            windowAnimatorSet = null;
        }
        isClosingAnimated = false;
        if (animationEnabled && animated) {
            isClosingAnimated = true;
            ViewGroup viewGroup = (ViewGroup) getContentView();
            ActionBarPopupWindowLayout content = viewGroup instanceof ActionBarPopupWindowLayout ? (ActionBarPopupWindowLayout) viewGroup : null;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                if (viewGroup.getChildAt(i) instanceof ActionBarPopupWindowLayout) {
                    content = (ActionBarPopupWindowLayout) viewGroup.getChildAt(i);
                }
            }
            if (content != null) {
                // shrink back towards the corner it grew from
                updateMenuPivot(content);
                viewGroup.setPivotX(viewGroup == content ? content.getPivotX() : content.getX() + content.getPivotX());
                viewGroup.setPivotY(viewGroup == content ? content.getPivotY() : content.getY() + content.getPivotY());
                if (content.itemAnimators != null && !content.itemAnimators.isEmpty()) {
                    for (int a = 0, N = content.itemAnimators.size(); a < N; a++) {
                        AnimatorSet animatorSet = content.itemAnimators.get(a);
                        animatorSet.removeAllListeners();
                        animatorSet.cancel();
                    }
                    content.itemAnimators.clear();
                }
            }
            windowAnimatorSet = new AnimatorSet();
            final HashMap<View, Float> faded = new HashMap<>();
            if (outEmptyTime > 0) {
                windowAnimatorSet.playTogether(ValueAnimator.ofFloat(0, 1f));
                windowAnimatorSet.setDuration(outEmptyTime);
            } else if (content != null && content.isGlass()) {
                final ArrayList<Animator> morphs = glassMorphs(viewGroup, content, false);
                if (viewGroup != content) {
                    // whatever stands beside the menu fades with it
                    for (int i = 0; i < viewGroup.getChildCount(); i++) {
                        final View child = viewGroup.getChildAt(i);
                        if (!(child instanceof ActionBarPopupWindowLayout) || !((ActionBarPopupWindowLayout) child).isGlass()) {
                            faded.put(child, child.getAlpha());
                            morphs.add(ObjectAnimator.ofFloat(child, View.ALPHA, child.getAlpha(), 0f).setDuration(150));
                        }
                    }
                }
                windowAnimatorSet.playTogether(morphs);
            } else {
                windowAnimatorSet.play(org.telegram.ui.Components.glass.BrinaMotion.popupExit(viewGroup, dismissAnimationDuration));
            }

            windowAnimatorSet.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    windowAnimatorSet = null;
                    isClosingAnimated = false;
                    setFocusable(false);
                    try {
                        ActionBarPopupWindow.super.dismiss();
                    } catch (Exception ignore) {

                    }
                    // some callers show the same window again
                    viewGroup.setScaleX(1f);
                    viewGroup.setScaleY(1f);
                    viewGroup.setAlpha(1f);
                    for (Map.Entry<View, Float> entry : faded.entrySet()) {
                        entry.getKey().setAlpha(entry.getValue());
                    }
                    for (int i = -1; i < viewGroup.getChildCount(); i++) {
                        final View child = i < 0 ? viewGroup : viewGroup.getChildAt(i);
                        if (child instanceof ActionBarPopupWindowLayout && ((ActionBarPopupWindowLayout) child).isGlass()) {
                            ((GlassMenuDrawable) ((ActionBarPopupWindowLayout) child).backgroundDrawable).reset();
                        }
                    }
                    unregisterListener();
                    if (pauseNotifications) {
                        notificationsLocker.unlock();
                    }
                }
            });
            if (pauseNotifications) {
                notificationsLocker.lock();
            }
            windowAnimatorSet.start();
        } else {
            try {
                super.dismiss();
            } catch (Exception ignore) {

            }
            unregisterListener();
        }
    }

    public void setEmptyOutAnimation(long time) {
        outEmptyTime = time;
    }

    public interface onSizeChangedListener {
        void onSizeChanged();
    }

    public static class GapView extends FrameLayout {

        Drawable shadowDrawable;

        public GapView(Context context, Theme.ResourcesProvider resourcesProvider) {
            this(context, resourcesProvider, Theme.key_actionBarDefaultSubmenuSeparator);
        }

        public GapView(Context context, int color, int shadowColor) {
            super(context);
            this.shadowDrawable = Theme.getThemedDrawable(getContext(), R.drawable.greydivider, shadowColor);
            setBackgroundColor(color);
        }

        public GapView(Context context, Theme.ResourcesProvider resourcesProvider, int colorKey) {
            this(context, Theme.getColor(colorKey, resourcesProvider), Theme.getColor(Theme.key_windowBackgroundGrayShadow, resourcesProvider));
        }

        public void setColor(int color) {
            setBackgroundColor(color);
        }

        // BrinaGram: sections are split by a faint hairline, not a thick grey bar
        private final android.graphics.Paint hairline = new android.graphics.Paint();

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(9), MeasureSpec.EXACTLY));
        }

        @Override
        public void draw(Canvas canvas) {
            final boolean dark = androidx.core.graphics.ColorUtils.calculateLuminance(Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground)) < 0.5f;
            hairline.setColor(dark ? 0x1FFFFFFF : 0x1F000000);
            final float y = getHeight() / 2f;
            canvas.drawRect(dp(18), y - AndroidUtilities.dpf2(0.33f), getWidth() - dp(18), y + AndroidUtilities.dpf2(0.33f), hairline);
        }
    }
}