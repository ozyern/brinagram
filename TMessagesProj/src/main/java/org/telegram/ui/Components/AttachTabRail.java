package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.utils.ViewOutlineProviderImpl;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Brinagram.motion.SpringSolver;
import org.telegram.ui.Components.glass.ActiveTabFill;
import org.telegram.ui.Components.glass.GlassConfig;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Components.glass.SoftShadow;

/** The scrolling tabs of the attachment sheet. A drag only scrolls; a tap selects. */
public class AttachTabRail extends RecyclerListView {

    public interface Tab {
        GlassTabView getTabView();
    }

    private static final int INSET_DP = 11, RADIUS_DP = 24, FADE_DP = 18, REVEAL_DP = 70;
    private static final float GLIDE_STIFFNESS = 420f, GLIDE_RATIO = 0.86f;

    private final ActiveTabFill darkFill = new ActiveTabFill();
    private final Paint lightFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF capsule = new RectF();

    private View active;
    /** Offsets from the active tab, so that scrolling moves the capsule and its glide together with the tab. */
    private float fromLeft, fromWidth;
    private long glideStart;
    private boolean gliding;

    public AttachTabRail(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, resourcesProvider);
        setPadding(dp(INSET_DP), dp(INSET_DP), dp(INSET_DP), dp(INSET_DP));
        setClipChildren(true);
        setClipToPadding(false);
        setClipToOutline(true);
        setOutlineProvider(ViewOutlineProviderImpl.boundsWithPaddingRoundRect(dp(INSET_DP), dp(RADIUS_DP)));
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

    private void updateCapsule(View tab) {
        final float left = tab.getLeft() + tab.getTranslationX(), width = tab.getWidth();
        if (tab != active) {
            gliding = active != null && active.getParent() == this && !capsule.isEmpty();
            if (gliding) {
                fromLeft = capsule.left - left;
                fromWidth = capsule.width() - width;
                glideStart = getDrawingTime();
            }
            active = tab;
        }
        float rest = 0f;
        if (gliding) {
            final float seconds = (getDrawingTime() - glideStart) / 1000f * MotionTokens.speed();
            rest = SpringSolver.distance(1f, 0f, GLIDE_STIFFNESS, GLIDE_RATIO, seconds);
            if (seconds > SpringSolver.settleTime(1f, 0f, GLIDE_STIFFNESS, GLIDE_RATIO, 0.002f)) {
                gliding = false;
                rest = 0f;
            } else {
                postInvalidateOnAnimation();
            }
        }
        final float x = left + fromLeft * rest;
        capsule.set(x, getPaddingTop(), x + Math.max(0f, width + fromWidth * rest), getHeight() - getPaddingBottom());
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        final View tab = findActive();
        if (tab == null) {
            active = null;
            gliding = false;
            capsule.setEmpty();
        } else {
            updateCapsule(tab);
            if (capsule.right > 0 && capsule.left < getWidth()) {
                final float radius = Math.min(capsule.width(), capsule.height()) / 2f;
                if (GlassTabView.isGlassDark(resourcesProvider)) {
                    canvas.drawRoundRect(capsule, radius, radius, darkFill.paint(capsule));
                } else {
                    SoftShadow.draw(canvas, capsule, radius, dp(5), 0, dpf2(1), 0x14000000);
                    lightFill.setColor(GlassConfig.lensFill(false));
                    canvas.drawRoundRect(capsule, radius, radius, lightFill);
                }
            }
        }
        super.dispatchDraw(canvas);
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
