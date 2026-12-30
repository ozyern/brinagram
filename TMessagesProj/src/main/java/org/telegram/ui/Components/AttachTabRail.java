package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Path;
import org.telegram.ui.Components.glass.RefractiveThumbRenderer;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.glass.GlassTabView;

/** The scrolling tabs of the attachment sheet. A drag only scrolls; a tap selects. */
public class AttachTabRail extends RecyclerListView {

    public interface Tab {
        GlassTabView getTabView();
    }

    private static final int INSET_DP = 11, RADIUS_DP = 24, FADE_DP = 18, REVEAL_DP = 70;

    private final RefractiveThumbRenderer thumb = new RefractiveThumbRenderer(this);
    private final RefractiveThumbRenderer.Content content = super::dispatchDraw;
    private final RectF segment = new RectF();
    private final Path bar = new Path();
    private View active;
    private int turn;

    public AttachTabRail(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, resourcesProvider);
        setPadding(dp(INSET_DP), dp(INSET_DP), dp(INSET_DP), dp(INSET_DP));
        setClipChildren(true);
        setClipToPadding(false);
        setHorizontalFadingEdgeEnabled(true);
        setFadingEdgeLength(dp(FADE_DP));
        setVerticalScrollBarEnabled(false);
        setHorizontalScrollBarEnabled(false);
        setItemAnimator(null);
        setLayoutAnimation(null);
        setAdaptiveOverScroll();
    }

    public void reveal(View tab) {
        final int left = tab.getLeft() - dp(REVEAL_DP), right = tab.getRight() + dp(REVEAL_DP) - getMeasuredWidth();
        if (left < 0 && canScrollHorizontally(-1)) {
            smoothScrollBy(left, 0);
        } else if (right > 0 && canScrollHorizontally(1)) {
            smoothScrollBy(right, 0);
        }
    }

    @Override
    protected float getLeftFadingEdgeStrength() {
        final View first = getChildCount() == 0 ? null : getChildAt(0);
        return first == null ? 0f : getChildAdapterPosition(first) > 0 ? 1f : hidden(getPaddingLeft() - first.getLeft());
    }

    @Override
    protected float getRightFadingEdgeStrength() {
        final Adapter<?> adapter = getAdapter();
        final View last = getChildCount() == 0 ? null : getChildAt(getChildCount() - 1);
        return last == null || adapter == null ? 0f : getChildAdapterPosition(last) < adapter.getItemCount() - 1 ? 1f : hidden(last.getRight() - getWidth() + getPaddingRight());
    }

    private static float hidden(float distance) {
        return Math.max(0f, Math.min(1f, distance / dp(FADE_DP)));
    }

    private View findActive() {
        for (int a = 0, n = getChildCount(); a < n; a++) {
            final View child = getChildAt(a);
            if (child instanceof Tab && ((Tab) child).getTabView().isTabSelected()) {
                return child;
            }
        }
        return null;
    }

    @Override
    public void onScrolled(int dx, int dy) {
        super.onScrolled(dx, dy);
        thumb.physics.shift(-dx);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final int inset = dp(INSET_DP);
        bar.rewind();
        bar.addRoundRect(inset, inset, w - inset, h - inset, dp(RADIUS_DP), dp(RADIUS_DP), Path.Direction.CW);
        thumb.setTrackClip(bar);
        thumb.setTrackHeight(h - inset * 2);
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        final View tab = findActive();
        if (tab == null) {
            active = null;
            thumb.jump();
            canvas.save();
            canvas.clipPath(bar);
            super.dispatchDraw(canvas);
            canvas.restore();
            return;
        }
        final float left = tab.getLeft() + tab.getTranslationX();
        segment.set(left, getPaddingTop(), left + tab.getWidth(), getHeight() - getPaddingBottom());
        if (active == null) {
            thumb.jump();
        }
        if (active != tab) {
            active = tab;
            turn++;
        }
        thumb.aim(turn, segment);
        thumb.draw(canvas, GlassTabView.isGlassDark(resourcesProvider), 1f, content);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        final int count = getChildCount(), available = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        final boolean allAttached = getAdapter() != null && count == getAdapter().getItemCount();
        float total = 0f;
        for (int a = 0; a < count; a++) {
            final View child = getChildAt(a);
            if (child instanceof Tab) {
                total += ((Tab) child).getTabView().measureAttachTabWidth();
            }
        }
        final int extra = allAttached && count > 0 && available > total ? (int) ((available - total) / count) : 0;
        for (int a = 0; a < count; a++) {
            final View child = getChildAt(a);
            if (child instanceof Tab) {
                ((Tab) child).getTabView().setAdditionalWidth(extra);
            }
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
