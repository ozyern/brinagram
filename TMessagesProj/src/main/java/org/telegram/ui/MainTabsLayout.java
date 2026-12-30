package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import org.telegram.ui.Components.glass.GlassDrop;
import org.telegram.ui.Components.glass.RefractiveThumbRenderer;
import org.telegram.ui.Brinagram.motion.ThumbDragPhysics;
import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.Components.glass.ActiveTabFill;
import org.telegram.ui.Components.glass.GlassFrame;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.messenger.Utilities;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedLinearLayout;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.glass.GlassConfig;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Components.glass.GlassMetrics;

import java.util.ArrayList;

import me.vkryl.android.animator.ListAnimator;

@SuppressLint("ViewConstructor")
public class MainTabsLayout extends AnimatedLinearLayout {

    public interface Tab {
        float measureTextWidth();
        default float measureTextWidth(float textSizeDp) { return measureTextWidth(); }
        default void setTextSizeDp(float textSizeDp) {}
    }

    private static final int INSET_DP = 4;
    private static final int FOLDED_HEIGHT_DP = 48;

    private static final float SLOT = 100f, OVERHANG_DP = 7f;
    private static final float LANDED_WITHIN = 0.05f;
    private static final float LENS_ROOM = 1.7f, LENS_HEADROOM = 1.3f, LENS_MAGNIFY = 1.04f, LENS_ASPECT = 1.26f, LENS_OUTSIDE_DP = 5f;
    private static final float LENS_EDGE_DP = 9f, LENS_BEND_DP = 9f, GLYPH_BEND_DP = 1.5f;

    private static final long COLLAPSE_MS = 560, EXPAND_MS = 470;
    private static final float FOLD_AFTER_DP = 40f, UNFOLD_AFTER_DP = 64f;
    private static final float GLYPH_FOLD_SCALE = 0.6f;

    private final Theme.ResourcesProvider resourcesProvider;
    private int maxWidthPx;

    public MainTabsLayout(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);
    }

    public void setMaxWidth(int maxWidthPx) {
        if (this.maxWidthPx != maxWidthPx) {
            this.maxWidthPx = maxWidthPx;
            requestLayout();
        }
    }

    private @Nullable BlurredBackgroundDrawable glass;
    private int glassPadding;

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
        return getPaddingLeft() + (value() + 0.5f) * tabWidth();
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

    private final ThumbDragPhysics physics = new ThumbDragPhysics();
    private float target;
    private long lastFrameNanos;

    private float value() {
        return physics.x() / SLOT;
    }

    private void moveTo(float to) {
        target = to;
        if (physics.isHeld()) {
            physics.setRange(0, lastIndex() * SLOT);
            physics.setOverhang(dpf2(OVERHANG_DP) / Math.max(1f, tabWidth()) * SLOT);
            physics.drag(to * SLOT, SLOT);
        } else {
            physics.glide(to * SLOT, SLOT);
        }
        invalidate();
    }

    private void snapTo(float to) {
        target = to;
        physics.snap(to * SLOT, SLOT);
        invalidate();
    }

    private void letGo() {
        physics.release();
        invalidate();
    }

    private int glideId;

    private void glide(int index, @Nullable GlassTabView open) {
        final int id = ++glideId;
        final long start = SystemClock.uptimeMillis();
        moveTo(index);
        if (open == null) {
            return;
        }
        postOnAnimation(new Runnable() {
            @Override
            public void run() {
                if (id != glideId) {
                    return;
                }
                final long waited = SystemClock.uptimeMillis() - start;
                final float left = Math.abs(value() - index);
                boolean opened = false;
                if (left < LANDED_WITHIN || waited > 400) {
                    open.performClick();
                    // The pager ignores clicks while it is still settling.
                    opened = open.isTabSelected();
                    if (!opened && waited > 1000) {
                        opened = true;
                        final int selected = selectedIndex();
                        if (selected >= 0 && id == glideId) {
                            glide(selected, null);
                        }
                    }
                }
                if (id == glideId && !opened) {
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
        if (!physics.isPlaced() || !animated || getWidth() == 0 || MotionTokens.reduced()) {
            glideId++;
            snapTo(index);
        } else if (!touching && !swiping && Math.abs(target - index) > 0.01f) {
            glide(index, null);
        }
        invalidate();
    }

    private boolean swiping;

    public void setGestureCapsule(@Nullable View from, @Nullable View to, float fraction, boolean active) {
        if (!active) {
            if (swiping) {
                swiping = false;
                if (!touching) {
                    letGo();
                }
                final int selected = selectedIndex();
                if (selected >= 0 && !touching) {
                    glide(selected, null);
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
        if (fraction > 0.001f && fraction < 0.999f) {
            physics.hold();
        }
        moveTo(b < 0 ? a : lerp((float) a, (float) b, fraction));
    }

    private boolean touching;
    private @Nullable Utilities.CallbackReturn<GlassTabView, Boolean> onDoubleTap;
    private int lastTapIndex = -1;
    private long lastTapTime;

    public void setOnDoubleTap(Utilities.CallbackReturn<GlassTabView, Boolean> onDoubleTap) {
        this.onDoubleTap = onDoubleTap;
    }

    private boolean isSecondTap(int index, long time) {
        final boolean second = index == lastTapIndex && time - lastTapTime < ViewConfiguration.getDoubleTapTimeout();
        lastTapIndex = second ? -1 : index;
        lastTapTime = time;
        return second && onDoubleTap != null && onDoubleTap.run(shown.get(index));
    }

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
                letGo();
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
        // MainTabsActivity keeps the dock disabled at all times; only visibility matters.
        if (getVisibility() != View.VISIBLE || getAlpha() < 0.5f || shown.isEmpty() || !physics.isPlaced()) {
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
                        return false;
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
                    tickedIndex = Math.round(value());
                    physics.hold();
                    moveTo(value());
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
                if (!onSlot && Math.abs(x - downX) > slop) {
                    onSlot = true;
                    glideId++;
                    lastTouchX = x;
                    final float at = Math.max(0f, Math.min(lastIndex(), (x - getPaddingLeft()) / tabWidth - 0.5f));
                    tickedIndex = Math.round(at);
                    physics.hold();
                    moveTo(at);
                    tick();
                }
                if (onSlot) {
                    final float dx = x - lastTouchX;
                    lastTouchX = x;
                    moveTo(target + dx / tabWidth);
                    final int nearest = Math.max(0, Math.min(lastIndex(), Math.round(target)));
                    if (nearest != tickedIndex) {
                        tickedIndex = nearest;
                        tick();
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                AndroidUtilities.cancelRunOnUIThread(longPress);
                final boolean cancelled = e.getActionMasked() == MotionEvent.ACTION_CANCEL;
                if (!touching) {
                    if (longPressed && onSlot) {
                        glide(Math.max(0, selectedIndex()), null);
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
                    letGo();
                    final int landed = cancelled ? Math.max(0, selected) : Math.max(0, Math.min(lastIndex(), Math.round(target)));
                    if (landed == selected) {
                        glide(landed, null);
                        if (!cancelled && !isSecondTap(landed, e.getEventTime())) {
                            shown.get(landed).performClick();
                        }
                    } else {
                        glide(landed, shown.get(landed));
                    }
                } else if (!cancelled && (int) ((x - getPaddingLeft()) / tabWidth) == downIndex) {
                    final GlassTabView tab = shown.get(downIndex);
                    tab.bounce();
                    HapticEngine.play(HapticTier.SOFT_TAP);
                    if (isSecondTap(downIndex, e.getEventTime())) {
                        return true;
                    }
                    if (downIndex == selected) {
                        tab.performClick();
                    } else {
                        glide(downIndex, tab);
                    }
                }
                return true;
            }
        }
        return touching;
    }

    private void tick() {
        HapticEngine.play(HapticTier.MICRO_TICK);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        AndroidUtilities.cancelRunOnUIThread(longPress);
        touching = false;
        physics.release();
    }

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

    public void onPageScroll(int consumed, int unconsumed) {
        if (folded && unconsumed < -1) {
            setFolded(false);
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
        if (folded && !org.telegram.messenger.BrinaConfig.dockFolds) {
            return;
        }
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
        foldAnimator.setDuration(MotionTokens.scaled(folded ? COLLAPSE_MS : EXPAND_MS));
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

    private static final TimeInterpolator CRITICAL = t -> t >= 1f ? 1f : critical(t) + (1f - critical(1f)) * t;
    private static final TimeInterpolator SPRING = t -> t >= 1f ? 1f : spring(t) + (1f - spring(1f)) * t;

    private static float critical(float t) {
        return 1f - (1f + OMEGA * t) * (float) Math.exp(-OMEGA * t);
    }

    private static float spring(float t) {
        final double zeta = 0.74, root = Math.sqrt(1 - zeta * zeta), w = OMEGA * root * t;
        return (float) (1 - Math.exp(-zeta * OMEGA * t) * (Math.cos(w) + zeta / root * Math.sin(w)));
    }

    private final RectF lens = new RectF();
    private final Path lensPath = new Path();
    private final GlassFrame lensFrame = new GlassFrame();
    private final ActiveTabFill activeTabFill = new ActiveTabFill();
    private final Path foldPath = new Path();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RefractiveThumbRenderer thumb = new RefractiveThumbRenderer(this);
    private final Paint accentPaint = new Paint();
    private boolean accentDark;
    private int accentColor;
    private int glassVersion = GlassConfig.version;

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        final int selected = selectedIndex();
        if (!physics.isPlaced() && selected >= 0) {
            snapTo(selected);
        }
        if (glassVersion != GlassConfig.version) {
            glassVersion = GlassConfig.version;
            for (GlassTabView tab : shown) {
                tab.updateColorsLottie();
            }
        }
        if (!physics.isPlaced()) {
            super.dispatchDraw(canvas);
            return;
        }
        final long now = System.nanoTime();
        physics.step(clamp((now - lastFrameNanos) / 1e9f, 0f, 1f / 30f), MotionTokens.speed());
        lastFrameNanos = now;

        final float held = physics.lift();
        for (int i = 0; i < shown.size(); i++) {
            shown.get(i).setEmphasis(1f - held);
            shown.get(i).setBadgeAbove(held > 0.001f && fold <= 0f);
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

        if (!physics.isResting()) {
            invalidate();
        }
    }

    private float glassRadius = -1f;

    private void drawGroup(Canvas canvas) {
        final boolean dark = GlassTabView.isGlassDark(resourcesProvider);
        final float tabWidth = tabWidth();
        final float slotHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        final float cy = getPaddingTop() + slotHeight / 2f;
        float cx = slotCenter();
        final float held = physics.lift();

        if (held <= 0.001f) {
            lens.set(cx - tabWidth / 2f, cy - slotHeight / 2f, cx + tabWidth / 2f, cy + slotHeight / 2f);
            if (dark && !GlassConfig.highContrast) {
                canvas.drawRoundRect(lens, slotHeight / 2f, slotHeight / 2f, activeTabFill.paint(lens));
            } else {
                fillPaint.setColor(GlassConfig.lensFill(dark));
                canvas.drawRoundRect(lens, slotHeight / 2f, slotHeight / 2f, fillPaint);
                lensFrame.draw(canvas, lens, slotHeight / 2f, dark, 0.7f);
            }
            super.dispatchDraw(canvas);
            return;
        }

        final float h = RefractiveThumbRenderer.liftedHeight(slotHeight, physics.rawLift(), physics.stretch());
        final float w = Math.max(RefractiveThumbRenderer.liftedWidth(tabWidth, physics.rawLift(), physics.stretch()), lerp(tabWidth, h * LENS_ASPECT, held));
        final float edge = dp(DialogsActivity.MAIN_TABS_MARGIN) - dpf2(LENS_OUTSIDE_DP) + w / 2f;
        cx = clamp(cx, edge, getWidth() - edge);
        final float r = Math.min(w, h) / 2f;
        lens.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        lensPath.rewind();
        lensPath.addRoundRect(lens, r, r, Path.Direction.CW);

        final int accent = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        if (accentColor != accent || accentDark != dark) {
            accentColor = accent;
            accentDark = dark;
            accentPaint.setColorFilter(GlassTabView.litFilter(accent, dark));
        }

        final boolean refracts = GlassConfig.shaders() && glass != null && GlassConfig.dock()
            && GlassConfig.style == GlassConfig.STYLE_LIQUID && canvas.isHardwareAccelerated();
        if (refracts) {
            super.dispatchDraw(canvas);
        } else {
            canvas.save();
            GlassMetrics.clipOut(canvas, lensPath);
            super.dispatchDraw(canvas);
            canvas.restore();
        }

        final float magnify = lerp(1f, LENS_MAGNIFY, held);
        if (refracts && Build.VERSION.SDK_INT >= 33) {
            drawLens(canvas, cx, cy, w, h, held, magnify, dark);
        } else {
            canvas.save();
            canvas.clipPath(lensPath);
            drawFilms(canvas, held, dark);
            drawLitTabs(canvas, magnify);
            canvas.restore();
        }

        thumb.paintSurround(canvas, lens, r, dark, held, refracts);
        if (fold <= 0f) {
            drawBadges(canvas);
        }
    }

    private void drawBadges(Canvas canvas) {
        for (int i = 0; i < shown.size(); i++) {
            final GlassTabView tab = shown.get(i);
            canvas.save();
            canvas.translate(tab.getX(), tab.getY());
            canvas.scale(tab.getScaleX(), tab.getScaleY(), tab.getWidth() / 2f, tab.getHeight() / 2f);
            tab.drawBadge(canvas);
            canvas.restore();
        }
    }

    private void drawFilms(Canvas canvas, float held, boolean dark) {
        fillPaint.setColor(Theme.multAlpha(GlassConfig.lensFill(dark), 1f - held));
        canvas.drawRect(lens, fillPaint);
        fillPaint.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? 0.05f : 0.16f) * held));
        canvas.drawRect(lens, fillPaint);
    }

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
    private void drawLens(Canvas canvas, float cx, float cy, float w, float h, float held, float magnify, boolean dark) {
        if (lensNode == null) {
            lensNode = new RenderNode("dockLens");
            glyphNode = new RenderNode("dockGlyphs");
            lensEffect = new LiquidGlassEffect(lensNode);
            glyphEffect = new LiquidGlassEffect(glyphNode);
            lensOptics = new LiquidGlassEffect.Optics();
            glyphOptics = new LiquidGlassEffect.Optics();
        }
        // Fixed for the whole gesture, so that a drag does not reallocate the buffers.
        final int nodeWidth = (int) Math.ceil(tabWidth() * LENS_ROOM);
        final int nodeHeight = (int) Math.ceil((getHeight() - getPaddingTop() - getPaddingBottom()) * LENS_HEADROOM * RefractiveThumbRenderer.LIFTED_HEIGHT);
        final int left = (int) Math.floor(cx - nodeWidth / 2f), top = (int) Math.floor(cy - nodeHeight / 2f);

        lensNode.setPosition(0, 0, nodeWidth, nodeHeight);
        RecordingCanvas c = lensNode.beginRecording(nodeWidth, nodeHeight);
        c.translate(-left, -top);
        final float ox = glass.getSourceOffsetX(), oy = glass.getSourceOffsetY();
        c.save();
        c.translate(-ox, -oy);
        glass.getSource().draw(c, left + ox, top + oy, left + ox + nodeWidth, top + oy + nodeHeight);
        c.restore();
        glass.draw(c);
        lensNode.endRecording();

        final float depth = GlassConfig.lensHeightRatio(), pull = GlassConfig.lensAmountRatio();
        lensOptics.lensHeight = Math.min(dpf2(LENS_EDGE_DP) * depth, h / 2f * GlassDrop.MENISCUS) * held;
        lensOptics.setSheen(w, h, Math.min(1.1f, GlassConfig.rimRatio()) * held);
        lensOptics.lensAmount = dpf2(LENS_BEND_DP) * pull * held;
        lensOptics.dispersion = GlassConfig.chromaticAberration ? 0.35f : 0.1f;
        lensOptics.saturation = 1.1f;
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

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
