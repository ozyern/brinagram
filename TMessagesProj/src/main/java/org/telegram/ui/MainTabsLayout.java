package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedLinearLayout;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.glass.GlassConfig;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Components.glass.LiquidGlassStyle;

import java.util.ArrayList;

import me.vkryl.android.animator.ListAnimator;

/**
 * The dock: Exhale's folding bar (GPL-3.0, FoldingTabBar and FoldingTabGroup) on Views.
 *
 * <p>Equal tabs in a 68dp capsule of glass, with a plain tinted slot under the selected one. Held, or
 * on its way to another tab, the slot lifts off as a drop of clear glass, larger than the bar, that
 * refracts the page and shows the tabs under it magnified and in the accent. A page opens as the drop
 * lands on its tab. Scrolling a page down folds the bar into a 48dp circle holding the selected tab.
 */
@SuppressLint("ViewConstructor")
public class MainTabsLayout extends AnimatedLinearLayout {

    public interface Tab {
        float measureTextWidth();
        default float measureTextWidth(float textSizeDp) { return measureTextWidth(); }
        default void setTextSizeDp(float textSizeDp) {}
    }

    private static final int INSET_DP = 4;
    private static final int FOLDED_HEIGHT_DP = 48;

    private static final float SETTLE_STIFFNESS = 420f, SETTLE_DAMPING = 0.86f;
    private static final float FOLLOW_STIFFNESS = 1100f;
    private static final float PRESS_STIFFNESS = 800f;
    private static final float SHAPE_STIFFNESS = 420f;
    /** How near its tab, in tabs, the drop counts as landed. */
    private static final float LANDED_WITHIN = 0.05f;
    private static final float LENS_WIDTH = 1.45f, LENS_HEIGHT = 1.27f, LENS_MAGNIFY = 1.18f;
    private static final float LENS_EDGE_DP = 16f, LENS_BEND_DP = 18f, GLYPH_BEND_DP = 5f;
    private static final float LENS_RIM_ALPHA = 0.7f;
    private static final float TUG_DP = 4f;

    private static final long COLLAPSE_MS = 560, EXPAND_MS = 470;
    private static final float FOLD_AFTER_DP = 40f, UNFOLD_AFTER_DP = 64f;
    private static final float GLYPH_FOLD_SCALE = 0.6f;

    private final Theme.ResourcesProvider resourcesProvider;
    private int maxWidthPx;

    public MainTabsLayout(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);
        rimPaint.setStyle(Paint.Style.STROKE);
        for (SpringAnimation spring : new SpringAnimation[]{valueSpring, pressSpring, scaleXSpring, scaleYSpring}) {
            spring.setMinimumVisibleChange(0.001f);
        }
    }

    public void setMaxWidth(int maxWidthPx) {
        if (this.maxWidthPx != maxWidthPx) {
            this.maxWidthPx = maxWidthPx;
            requestLayout();
        }
    }

    // ---- glass ----

    private @Nullable BlurredBackgroundDrawable glass;
    private int glassPadding;

    /** The bar's surface. The dock places it itself, since it shrinks as the bar folds. */
    public void setGlass(@NonNull BlurredBackgroundDrawable glass) {
        this.glass = glass;
        glassPadding = dp(DialogsActivity.MAIN_TABS_MARGIN - 0.334f);
        glass.setPadding(glassPadding);
        glass.setCallback(this);
        invalidate();
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return who == glass || super.verifyDrawable(who);
    }

    // ---- layout ----

    private final ArrayList<GlassTabView> shown = new ArrayList<>();

    private void collectShown() {
        shown.clear();
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child instanceof GlassTabView && isViewVisible(child)) {
                shown.add((GlassTabView) child);
            }
        }
    }

    @Override
    public void addView(View child) {
        super.addView(child);
        if (child instanceof GlassTabView) {
            ((GlassTabView) child).setLiquidDock(true);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        final int height = MeasureSpec.getSize(heightMeasureSpec);
        if (maxWidthPx > 0 && width > maxWidthPx) {
            width = maxWidthPx;
        }
        collectShown();
        final int paddings = getPaddingLeft() + getPaddingRight();
        final int count = Math.max(1, shown.size());
        final int tab = Math.max(0, (width - paddings) / count);
        final int tabHeight = Math.max(0, height - getPaddingTop() - getPaddingBottom());
        setMeasuredDimension(tab * count + paddings, height);
        for (int a = 0, N = getChildCount(); a < N; a++) {
            getChildAt(a).measure(
                MeasureSpec.makeMeasureSpec(tab, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(tabHeight, MeasureSpec.EXACTLY));
        }
        calculateTotalSizesAfterMeasure();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        collectShown();
        checkVisualWidth();
    }

    @Override
    protected void onItemsChanged() {
        super.onItemsChanged();
        checkVisualWidth();
        invalidate();
    }

    private void checkVisualWidth() {
        for (int a = 0, N = getEntriesCount(); a < N; a++) {
            final ListAnimator.Entry<Holder> entry = getEntry(a);
            ((GlassTabView) entry.item.view).setVisualWidth(entry.getRectF().width());
        }
    }

    @Override
    protected void setChildVisibilityFactor(View view, float factor) {
        final float s = lerp(0.7f, 1f, factor);
        view.setAlpha(factor);
        view.setScaleX(s);
        view.setScaleY(s);
    }

    private float tabWidth() {
        return (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) Math.max(1, shown.size());
    }

    private float slotCenter() {
        return getPaddingLeft() + (value + 0.5f) * tabWidth();
    }

    private int lastIndex() {
        return Math.max(0, shown.size() - 1);
    }

    private int selectedIndex() {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).isTabSelected()) {
                return i;
            }
        }
        return -1;
    }

    // ---- the slot ----

    /** Where the slot is, in tabs. NaN until a tab was selected. */
    private float value = Float.NaN;
    private float target;
    private float press;
    private float scaleX = 1f, scaleY = 1f;
    /** Speed of the slot in bar lengths per second, on a spring of its own. */
    private float velocity, velocityRate;
    private float lastValue = Float.NaN;
    private long lastFrameNanos;
    private float tugRaw;

    private interface Getter { float get(MainTabsLayout o); }
    private interface Setter { void set(MainTabsLayout o, float v); }

    private static FloatPropertyCompat<MainTabsLayout> property(String name, Getter get, Setter set) {
        return new FloatPropertyCompat<MainTabsLayout>(name) {
            @Override
            public float getValue(MainTabsLayout object) {
                return get.get(object);
            }

            @Override
            public void setValue(MainTabsLayout object, float value) {
                set.set(object, value);
                object.invalidate();
            }
        };
    }

    private final SpringAnimation valueSpring = new SpringAnimation(this, property("slot", o -> o.value, (o, v) -> o.value = v))
        .setSpring(new SpringForce().setStiffness(SETTLE_STIFFNESS).setDampingRatio(SETTLE_DAMPING));
    private final SpringAnimation pressSpring = new SpringAnimation(this, property("press", o -> o.press, (o, v) -> o.press = v))
        .setSpring(new SpringForce().setStiffness(PRESS_STIFFNESS).setDampingRatio(1f));
    private final SpringAnimation scaleXSpring = new SpringAnimation(this, property("lensWidth", o -> o.scaleX, (o, v) -> o.scaleX = v))
        .setSpring(new SpringForce(1f).setStiffness(SHAPE_STIFFNESS).setDampingRatio(0.6f));
    private final SpringAnimation scaleYSpring = new SpringAnimation(this, property("lensHeight", o -> o.scaleY, (o, v) -> o.scaleY = v))
        .setSpring(new SpringForce(1f).setStiffness(SHAPE_STIFFNESS).setDampingRatio(0.7f));
    private final SpringAnimation tugSpring = new SpringAnimation(this, property("tug", o -> o.tugRaw, (o, v) -> o.tugRaw = v))
        .setSpring(new SpringForce(0f).setStiffness(90f).setDampingRatio(0.8f));

    private void swell() {
        pressSpring.animateToFinalPosition(1f);
        scaleXSpring.animateToFinalPosition(LENS_WIDTH);
        scaleYSpring.animateToFinalPosition(LENS_HEIGHT);
    }

    private void drain() {
        pressSpring.animateToFinalPosition(0f);
        scaleXSpring.animateToFinalPosition(1f);
        scaleYSpring.animateToFinalPosition(1f);
    }

    private void moveTo(float to, boolean following) {
        target = to;
        valueSpring.getSpring()
            .setStiffness(following ? FOLLOW_STIFFNESS : SETTLE_STIFFNESS)
            .setDampingRatio(following ? 1f : SETTLE_DAMPING);
        valueSpring.animateToFinalPosition(to);
    }

    private void snapTo(float to) {
        valueSpring.cancel();
        value = target = to;
        invalidate();
    }

    private int glideId;

    /** Sends the slot to a tab; {@code open} is clicked as it lands. */
    private void glide(int index, boolean pressed, @Nullable GlassTabView open) {
        final int id = ++glideId;
        final long start = SystemClock.uptimeMillis();
        if (pressed) {
            swell();
        }
        moveTo(index, false);
        postOnAnimation(new Runnable() {
            private boolean drained = !pressed;
            private boolean opened = open == null;

            @Override
            public void run() {
                if (id != glideId) {
                    return;
                }
                final long waited = SystemClock.uptimeMillis() - start;
                final float left = Math.abs(value - index);
                if (!drained && (left < lastIndex() * 0.025f || waited > 400)) {
                    drained = true;
                    drain();
                }
                if (!opened && (left < LANDED_WITHIN || waited > 400)) {
                    open.performClick();
                    // the pager ignores clicks while it is still on its way to another page
                    opened = open.isTabSelected();
                    if (!opened && waited > 1000) {
                        opened = true;
                        final int selected = selectedIndex();
                        if (selected >= 0 && id == glideId) {
                            glide(selected, false, null);
                        }
                    }
                }
                if (id == glideId && !(drained && opened)) {
                    postOnAnimation(this);
                }
            }
        });
    }

    public void setTabSelected(View tab, boolean animated) {
        final int before = selectedIndex();
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child instanceof GlassTabView) {
                ((GlassTabView) child).setSelected(child == tab, animated);
            }
        }
        collectShown();
        final int index = tab instanceof GlassTabView ? shown.indexOf(tab) : -1;
        if (index < 0) {
            return;
        }
        if (before >= 0 && before != index) {
            setFolded(false);
        }
        if (Float.isNaN(value) || !animated || getWidth() == 0) {
            glideId++;
            drain();
            snapTo(index);
        } else if (!touching && !swiping && Math.abs(target - index) > 0.01f) {
            // changed from outside the bar, e.g. by the back button
            glide(index, Math.abs(value - index) > 0.5f, null);
        }
        invalidate();
    }

    /** A page swipe is under way: the slot rides it, held, between {@code from} and {@code to}. */
    private boolean swiping, swipeSwelled;

    public void setGestureCapsule(@Nullable View from, @Nullable View to, float fraction, boolean active) {
        if (!active) {
            if (swiping) {
                swiping = false;
                if (swipeSwelled && !touching) {
                    drain();
                }
                swipeSwelled = false;
                final int selected = selectedIndex();
                if (selected >= 0 && !touching) {
                    glide(selected, false, null);
                }
            }
            return;
        }
        final int a = from instanceof GlassTabView ? shown.indexOf(from) : -1;
        if (touching || a < 0) {
            return;
        }
        final int b = to instanceof GlassTabView ? shown.indexOf(to) : -1;
        if (!swiping) {
            swiping = true;
            glideId++;
            setFolded(false);
        }
        if (!swipeSwelled && fraction > 0.001f && fraction < 0.999f) {
            swipeSwelled = true;
            swell();
        }
        snapTo(b < 0 ? a : lerp((float) a, (float) b, fraction));
    }

    // ---- touch: the gesture belongs to the whole bar ----

    private boolean touching;
    private boolean onSlot, onCircle, longPressed;
    private int downIndex, tickedIndex;
    private float downX, lastTouchX;
    private final int slop = dp(12);

    private final Runnable longPress = () -> {
        if (!touching || onCircle || downIndex >= shown.size()) {
            return;
        }
        final GlassTabView tab = shown.get(downIndex);
        if (tab.isLongClickable() && tab.performLongClick()) {
            longPressed = true;
            touching = false;
            if (onSlot) {
                drain();
            }
        }
    };

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return true;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // MainTabsActivity keeps the dock "disabled" at all times; what matters is whether it is shown
        if (getVisibility() != View.VISIBLE || getAlpha() < 0.5f || shown.isEmpty() || Float.isNaN(value)) {
            return false;
        }
        final float x = e.getX(), tabWidth = tabWidth();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                longPressed = false;
                onSlot = false;
                onCircle = folded;
                if (folded) {
                    final float m = dp(DialogsActivity.MAIN_TABS_MARGIN);
                    if (x > m * 2f + dp(FOLDED_HEIGHT_DP) || e.getY() < getHeight() - m * 2f - dp(FOLDED_HEIGHT_DP)) {
                        return false; // the page shows beside the circle
                    }
                    touching = true;
                    return true;
                }
                touching = true;
                downX = lastTouchX = x;
                downIndex = Math.max(0, Math.min(lastIndex(), (int) ((x - getPaddingLeft()) / tabWidth)));
                onSlot = Math.abs(x - slotCenter()) <= tabWidth / 2f;
                getParent().requestDisallowInterceptTouchEvent(true);
                if (onSlot) {
                    glideId++;
                    tugSpring.cancel();
                    tugRaw = 0f;
                    tickedIndex = Math.round(value);
                    moveTo(value, true);
                    swell();
                }
                AndroidUtilities.runOnUIThread(longPress, ViewConfiguration.getLongPressTimeout());
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!touching) {
                    return longPressed;
                }
                if (onCircle) {
                    return true;
                }
                if (Math.abs(x - downX) > slop) {
                    AndroidUtilities.cancelRunOnUIThread(longPress);
                }
                if (onSlot) {
                    final float dx = x - lastTouchX;
                    lastTouchX = x;
                    final float next = Math.max(0f, Math.min(lastIndex(), target + dx / tabWidth));
                    moveTo(next, true);
                    if (Math.round(next) != tickedIndex) {
                        tickedIndex = Math.round(next);
                        tick();
                    }
                    tugRaw += dx;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                AndroidUtilities.cancelRunOnUIThread(longPress);
                final boolean cancelled = e.getActionMasked() == MotionEvent.ACTION_CANCEL;
                if (!touching) {
                    if (longPressed && onSlot) {
                        tugSpring.animateToFinalPosition(0f);
                        glide(Math.max(0, selectedIndex()), false, null);
                    }
                    longPressed = false;
                    return true;
                }
                touching = false;
                if (onCircle) {
                    if (!cancelled) {
                        setFolded(false);
                    }
                    return true;
                }
                final int selected = selectedIndex();
                if (onSlot) {
                    drain();
                    tugSpring.animateToFinalPosition(0f);
                    final int landed = cancelled ? Math.max(0, selected) : Math.max(0, Math.min(lastIndex(), Math.round(target)));
                    // released on its own tab it still clicks: the page scrolls to the top
                    if (landed == selected) {
                        glide(landed, false, null);
                        if (!cancelled) {
                            shown.get(landed).performClick();
                        }
                    } else {
                        glide(landed, false, shown.get(landed));
                    }
                } else if (!cancelled && (int) ((x - getPaddingLeft()) / tabWidth) == downIndex) {
                    final GlassTabView tab = shown.get(downIndex);
                    tab.bounce();
                    if (downIndex == selected) {
                        tab.performClick();
                    } else {
                        glide(downIndex, true, tab);
                    }
                }
                return true;
            }
        }
        return touching;
    }

    private void tick() {
        try {
            performHapticFeedback(Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
        } catch (Exception ignore) {}
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        AndroidUtilities.cancelRunOnUIThread(longPress);
        touching = false;
    }

    // ---- folding ----

    private boolean folded;
    private float fold;
    private float scrolled;
    private @Nullable ValueAnimator foldAnimator;
    private @Nullable Runnable onFoldChanged;

    public void setOnFoldChanged(@Nullable Runnable onFoldChanged) {
        this.onFoldChanged = onFoldChanged;
    }

    public boolean isFolded() {
        return folded;
    }

    /** A page behind the dock was scrolled; positive is towards its end. */
    public void onPageScroll(int consumed, int unconsumed) {
        if (folded && unconsumed < -1) {
            setFolded(false); // pulled past the top
            return;
        }
        if (consumed == 0) {
            return;
        }
        if (Math.signum(scrolled) != Math.signum(consumed)) {
            scrolled = 0;
        }
        scrolled += consumed;
        if (!folded && scrolled >= dpf2(FOLD_AFTER_DP)) {
            setFolded(true);
        } else if (folded && scrolled <= -dpf2(UNFOLD_AFTER_DP)) {
            setFolded(false);
        }
    }

    public void setFolded(boolean folded) {
        scrolled = 0;
        if (this.folded == folded) {
            return;
        }
        // folded, only the selected tab is within reach
        if (folded && (touching || swiping || getVisibility() != VISIBLE || AndroidUtilities.isAccessibilityTouchExplorationEnabled())) {
            return;
        }
        this.folded = folded;
        if (foldAnimator != null) {
            foldAnimator.cancel();
        }
        foldAnimator = ValueAnimator.ofFloat(fold, folded ? 1f : 0f);
        foldAnimator.addUpdateListener(a -> {
            fold = (float) a.getAnimatedValue();
            invalidate();
        });
        foldAnimator.setInterpolator(folded ? CRITICAL : SPRING);
        foldAnimator.setDuration(folded ? COLLAPSE_MS : EXPAND_MS);
        foldAnimator.start();
        final int selected = selectedIndex();
        if (selected >= 0) {
            shown.get(selected).bounceIcon();
        }
        if (onFoldChanged != null) {
            onFoldChanged.run();
        }
    }

    private static final float OMEGA = 7.8f;

    /** A critically damped spring over a fixed time: lands without passing the end. */
    private static final TimeInterpolator CRITICAL = t -> t >= 1f ? 1f : critical(t) + (1f - critical(1f)) * t;
    /** An underdamped one (0.74): passes it by about 3%. */
    private static final TimeInterpolator SPRING = t -> t >= 1f ? 1f : spring(t) + (1f - spring(1f)) * t;

    private static float critical(float t) {
        return 1f - (1f + OMEGA * t) * (float) Math.exp(-OMEGA * t);
    }

    private static float spring(float t) {
        final double zeta = 0.74, root = Math.sqrt(1 - zeta * zeta), w = OMEGA * root * t;
        return (float) (1 - Math.exp(-zeta * OMEGA * t) * (Math.cos(w) + zeta / root * Math.sin(w)));
    }

    // ---- drawing ----

    private final RectF lens = new RectF();
    private final Path lensPath = new Path();
    private final Path foldPath = new Path();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint = new Paint();
    private int accentColor;
    private int glassVersion = GlassConfig.version;

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        final int selected = selectedIndex();
        if (Float.isNaN(value) && selected >= 0) {
            value = target = selected;
        }
        if (glassVersion != GlassConfig.version) {
            glassVersion = GlassConfig.version;
            for (GlassTabView tab : shown) {
                tab.updateColorsLottie();
            }
        }
        if (Float.isNaN(value)) {
            super.dispatchDraw(canvas);
            return;
        }
        trackVelocity();

        final float held = clamp(press, 0f, 1f);
        for (int i = 0; i < shown.size(); i++) {
            shown.get(i).setEmphasis(1f - held);
        }

        final float m = dp(DialogsActivity.MAIN_TABS_MARGIN);
        final float barWidth = getWidth() - m * 2f, barHeight = getHeight() - m * 2f, bottom = getHeight() - m;
        final float p = clamp(fold, 0f, 1f);
        final float rowHeight = lerp(barHeight, (float) dp(FOLDED_HEIGHT_DP), fold);
        final float surfaceWidth = Math.min(barWidth, lerp(barWidth, rowHeight, fold));
        final float top = bottom - rowHeight, cy = bottom - rowHeight / 2f;

        if (glass != null) {
            glass.setBounds(Math.round(m) - glassPadding, Math.round(top) - glassPadding,
                Math.round(m + surfaceWidth) + glassPadding, Math.round(bottom) + glassPadding);
            if (glassRadius != rowHeight / 2f) {
                glassRadius = rowHeight / 2f;
                glass.setRadius(glassRadius);
            }
            glass.draw(canvas);
        }

        final float groupAlpha = clamp(1f - p * 3f, 0f, 1f);
        if (p == 0f && groupAlpha == 1f) {
            drawGroup(canvas);
        } else if (groupAlpha > 0f) {
            foldPath.rewind();
            foldPath.addRoundRect(m, top, m + surfaceWidth, bottom, rowHeight / 2f, rowHeight / 2f, Path.Direction.CW);
            final int save = canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * groupAlpha));
            canvas.clipPath(foldPath);
            final float s = 1f - (1f - GLYPH_FOLD_SCALE) * Math.min(p * 3f, 1f);
            canvas.translate(0, cy - (m + barHeight / 2f));
            canvas.scale(s, s, m, m + barHeight / 2f);
            drawGroup(canvas);
            canvas.restoreToCount(save);
        }
        if (p > 0f && selected >= 0) {
            final float from = getPaddingLeft() + tabWidth() * (selected + 0.5f);
            final float cx = lerp(from, m + rowHeight / 2f, p);
            shown.get(selected).drawFolded(canvas, cx, cy, p, lerp(GLYPH_FOLD_SCALE, 1f, p));
        }

        if (touching && onSlot || held > 0.001f || velocity != 0f || velocityRate != 0f) {
            invalidate();
        }
    }

    private float glassRadius = -1f;

    /** The tabs with their slot, in the coordinates of the open bar. */
    private void drawGroup(Canvas canvas) {
        final float tug = tugOffset();
        final boolean dark = GlassTabView.isGlassDark(resourcesProvider);
        final float tabWidth = tabWidth();
        final float slotHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        final float cx = slotCenter(), cy = getPaddingTop() + slotHeight / 2f;
        final float held = clamp(press, 0f, 1f);

        canvas.save();
        canvas.translate(tug, 0);
        if (held <= 0.001f) {
            lens.set(cx - tabWidth / 2f, cy - slotHeight / 2f, cx + tabWidth / 2f, cy + slotHeight / 2f);
            fillPaint.setColor(GlassConfig.puckFill(dark));
            canvas.drawRoundRect(lens, slotHeight / 2f, slotHeight / 2f, fillPaint);
            super.dispatchDraw(canvas);
            canvas.restore();
            return;
        }

        // pulled along, the drop stretches and thins by about the same volume
        final float stretch = clamp(Math.abs(velocity / 10f) * 0.5f, 0f, 0.16f);
        final float w = tabWidth * scaleX * (1f + stretch), h = slotHeight * scaleY * (1f - stretch * 0.6f);
        final float r = Math.min(w, h) / 2f;
        lens.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        lensPath.rewind();
        lensPath.addRoundRect(lens, r, r, Path.Direction.CW);

        final int accent = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        if (accentColor != accent) {
            accentColor = accent;
            accentPaint.setColorFilter(new PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN));
        }

        final boolean refracts = GlassConfig.shaders() && glass != null && GlassConfig.dock()
            && GlassConfig.style == GlassConfig.STYLE_LIQUID && canvas.isHardwareAccelerated();
        if (refracts) {
            super.dispatchDraw(canvas);
        } else {
            // nothing hides the tabs under a drop that cannot show the page: they are left out
            canvas.save();
            LiquidGlassStyle.clipOut(canvas, lensPath);
            super.dispatchDraw(canvas);
            canvas.restore();
        }

        canvas.save();
        LiquidGlassStyle.clipOut(canvas, lensPath);
        shadowPaint.setColor(0xFF000000);
        shadowPaint.setShadowLayer(dp(24), 0, dp(4), Theme.multAlpha(0xFF000000, 0.06f * held));
        shadowPaint.setAlpha(Math.round(255 * 0.06f * held));
        canvas.drawRoundRect(lens, r, r, shadowPaint);
        canvas.restore();

        final float magnify = lerp(1f, LENS_MAGNIFY, held);
        if (refracts && Build.VERSION.SDK_INT >= 33) {
            drawLens(canvas, cx, cy, w, h, held, tug, magnify, dark);
        } else {
            canvas.save();
            canvas.clipPath(lensPath);
            drawFilms(canvas, held, dark);
            drawLitTabs(canvas, magnify);
            canvas.restore();
            rimPaint.setMaskFilter(null);
            rimPaint.setStrokeWidth(dpf2(0.75f));
            rimPaint.setColor(Theme.multAlpha(GlassConfig.rimColor(), 0.35f * held));
            canvas.drawRoundRect(lens, r, r, rimPaint);
        }

        // the edge's own shade
        canvas.save();
        canvas.clipPath(lensPath);
        rimPaint.setStrokeWidth(dp(8) * held);
        rimPaint.setColor(Theme.multAlpha(0xFF000000, 0.18f * held * 0.5f));
        rimPaint.setMaskFilter(new BlurMaskFilter(Math.max(0.5f, dp(8) * held), BlurMaskFilter.Blur.NORMAL));
        canvas.drawRoundRect(lens, r, r, rimPaint);
        rimPaint.setMaskFilter(null);
        canvas.restore();
        canvas.restore();
    }

    private void drawFilms(Canvas canvas, float held, boolean dark) {
        fillPaint.setColor(Theme.multAlpha(GlassConfig.puckFill(dark), 1f - held));
        canvas.drawRect(lens, fillPaint);
        fillPaint.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? 0.04f : 0.10f) * held));
        canvas.drawRect(lens, fillPaint);
    }

    /** The tabs once more, in the accent: what the drop shows. */
    private void drawLitTabs(Canvas canvas, float magnify) {
        for (int i = 0; i < shown.size(); i++) {
            final GlassTabView tab = shown.get(i);
            final float x = tab.getX(), y = tab.getY();
            if (x + tab.getWidth() * 1.3f < lens.left || x - tab.getWidth() * 0.3f > lens.right) {
                continue;
            }
            final float s = magnify * tab.getScaleX();
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(s, s, tab.getWidth() / 2f, tab.getHeight() / 2f);
            tab.drawLit(canvas, accentPaint);
            canvas.restore();
        }
    }

    private RenderNode lensNode, glyphNode;
    private LiquidGlassEffect lensEffect, glyphEffect;
    private LiquidGlassEffect.Optics lensOptics, glyphOptics;
    private RenderEffect lensBlur;
    private float lensBlurRadius = -1f;

    @RequiresApi(api = 33)
    private void drawLens(Canvas canvas, float cx, float cy, float w, float h, float held, float tug, float magnify, boolean dark) {
        if (lensNode == null) {
            lensNode = new RenderNode("dockLens");
            glyphNode = new RenderNode("dockGlyphs");
            lensEffect = new LiquidGlassEffect(lensNode);
            glyphEffect = new LiquidGlassEffect(glyphNode);
            lensOptics = new LiquidGlassEffect.Optics();
            glyphOptics = new LiquidGlassEffect.Optics();
        }
        // one size for the whole gesture, so a drag does not reallocate the buffers every frame
        final int nodeWidth = (int) Math.ceil(tabWidth() * LENS_WIDTH * 1.3f);
        final int nodeHeight = (int) Math.ceil((getHeight() - getPaddingTop() - getPaddingBottom()) * LENS_HEIGHT * 1.15f);
        final int left = (int) Math.floor(cx - nodeWidth / 2f), top = (int) Math.floor(cy - nodeHeight / 2f);

        lensNode.setPosition(0, 0, nodeWidth, nodeHeight);
        RecordingCanvas c = lensNode.beginRecording(nodeWidth, nodeHeight);
        // the page, and over it the bar as it stands; neither is tugged along with the tabs
        c.translate(-left - tug, -top);
        final float ox = glass.getSourceOffsetX(), oy = glass.getSourceOffsetY();
        c.save();
        c.translate(-ox, -oy);
        glass.getSource().draw(c, left + tug + ox, top + oy, left + tug + ox + nodeWidth, top + oy + nodeHeight);
        c.restore();
        glass.draw(c);
        lensNode.endRecording();

        final float depth = GlassConfig.lensHeightRatio(), pull = GlassConfig.lensAmountRatio();
        lensOptics.lensHeight = dpf2(LENS_EDGE_DP) * depth * held;
        lensOptics.lensAmount = dpf2(LENS_BEND_DP) * pull * held;
        lensOptics.dispersion = GlassConfig.chromaticAberration ? 0.8f : 0.25f;
        lensOptics.saturation = 1.5f;
        lensOptics.rim = Theme.multAlpha(GlassConfig.rimColor(), 0.5f * clamp(LENS_RIM_ALPHA * GlassConfig.rimRatio() * held, 0f, 1f));
        lensOptics.rimWidth = dpf2(0.75f);
        final float blur = Math.round(dpf2(8f) * (1f - held));
        if (blur != lensBlurRadius) {
            lensBlurRadius = blur;
            lensBlur = blur < 1f ? null : RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP);
        }
        final float r = Math.min(w, h) / 2f;
        lensEffect.update(cx - left, cy - top, w, h, r, r, r, r, lensOptics, lensBlur);

        glyphNode.setPosition(0, 0, nodeWidth, nodeHeight);
        c = glyphNode.beginRecording(nodeWidth, nodeHeight);
        c.translate(-left, -top);
        drawLitTabs(c, magnify);
        glyphNode.endRecording();
        // bent less than the glass around them: never enough to fold a label back on itself
        glyphOptics.lensHeight = lensOptics.lensHeight;
        glyphOptics.lensAmount = dpf2(GLYPH_BEND_DP) * pull * held;
        glyphEffect.update(cx - left, cy - top, w, h, r, r, r, r, glyphOptics, null);

        canvas.save();
        canvas.clipPath(lensPath);
        canvas.save();
        canvas.translate(left, top);
        canvas.drawRenderNode(lensNode);
        canvas.restore();
        drawFilms(canvas, held, dark);
        canvas.translate(left, top);
        canvas.drawRenderNode(glyphNode);
        canvas.restore();
    }

    /** A drag tugs the tabs a little way along. */
    private float tugOffset() {
        if (tugRaw == 0f || getWidth() == 0) {
            return 0f;
        }
        final float f = clamp(tugRaw / getWidth(), -1f, 1f);
        return dpf2(TUG_DP) * Math.signum(f) * CubicBezierInterpolator.EASE_OUT.getInterpolation(Math.abs(f));
    }

    private void trackVelocity() {
        final long now = System.nanoTime();
        if (!Float.isNaN(lastValue) && lastFrameNanos != 0) {
            final float dt = clamp((now - lastFrameNanos) / 1e9f, 1e-3f, 1f / 30f);
            final float raw = (value - lastValue) / dt / Math.max(1, lastIndex());
            velocityRate += ((raw - velocity) * 300f - velocityRate * 2f * 0.5f * (float) Math.sqrt(300f)) * dt;
            velocity += velocityRate * dt;
            if (raw == 0f && Math.abs(velocity) < 0.01f && Math.abs(velocityRate) < 0.1f) {
                velocity = velocityRate = 0f;
            }
        }
        lastValue = value;
        lastFrameNanos = now;
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
