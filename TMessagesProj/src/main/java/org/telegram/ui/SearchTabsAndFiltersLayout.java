package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.view.View;
import org.telegram.ui.Components.ViewPagerFixed;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

public class SearchTabsAndFiltersLayout extends FrameLayout implements Theme.Colorable {
    private final Path clipPath = new Path(), tabsClip = new Path();
    private BlurredBackgroundDrawable blurredBackgroundDrawable;

    public SearchTabsAndFiltersLayout(@NonNull Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clipPath.rewind();
        clipPath.addRoundRect(dp(9), dp(9), w - dp(9), h - dp(9),
                dp(16), dp(16), Path.Direction.CW);
        tabsClip.set(clipPath);
        tabsClip.offset(-getPaddingLeft(), -getPaddingTop());
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        if (child instanceof ViewPagerFixed.TabsView) {
            ((ViewPagerFixed.TabsView) child).setTrackClip(tabsClip);
            return super.drawChild(canvas, child, drawingTime);
        }
        canvas.save();
        canvas.clipPath(clipPath);
        final boolean more = super.drawChild(canvas, child, drawingTime);
        canvas.restore();
        return more;
    }

    public void setBlurredBackground(BlurredBackgroundDrawable drawable) {
        setBackground(blurredBackgroundDrawable = drawable);
    }

    @Override
    public void updateColors() {
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.updateColors();
        }
    }
}
