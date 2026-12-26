package org.telegram.ui.Components.voip;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;

/**
 * The buttons of a call as a phone's dialer has them: a row of four, and below it one either side of a
 * wide end button. While the call is still ringing in there is no end button; what is shown then sits
 * in one row under the accept buttons.
 */
public class CallPadLayout extends FrameLayout {

    private static final int ROW_PITCH_DP = 112;

    private View[] row = new View[0];
    private View left, end, right;

    public CallPadLayout(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void setButtons(View[] row, View left, View end, View right) {
        this.row = row;
        this.left = left;
        this.end = end;
        this.right = right;
        for (View v : row) {
            addView(v);
        }
        addView(left);
        addView(end);
        addView(right);
    }

    /** Height with both rows, the space under them included. */
    public static int fullHeight() {
        return dp(ROW_PITCH_DP + CallActionButton.HEIGHT_DP) + bottomSpace();
    }

    private static int bottomSpace() {
        return dp(AndroidUtilities.displaySize.y < dp(700) ? 16 : 56);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        return isEnabled() && super.dispatchTouchEvent(ev);
    }

    private boolean twoRows() {
        return end != null && end.getVisibility() != GONE;
    }

    private int pitch(int width) {
        return (int) (Math.min(width, dp(420)) / 4.5f);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int pitch = pitch(width);
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                child.measure(
                    MeasureSpec.makeMeasureSpec(child == end ? pitch * 2 : pitch, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(dp(CallActionButton.HEIGHT_DP), MeasureSpec.EXACTLY));
            }
        }
        setMeasuredDimension(width, twoRows() ? fullHeight() : dp(CallActionButton.HEIGHT_DP));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        final int width = r - l, pitch = pitch(width);
        if (twoRows()) {
            layoutRow(width, pitch, row);
            final int top = dp(ROW_PITCH_DP), start = width / 2 - pitch * 2;
            place(left, start, top);
            place(end, start + pitch, top);
            place(right, start + pitch * 3, top);
        } else {
            final View[] all = new View[row.length + 2];
            all[0] = left;
            System.arraycopy(row, 0, all, 1, row.length);
            all[all.length - 1] = right;
            layoutRow(width, pitch, all);
        }
    }

    private void layoutRow(int width, int pitch, View[] views) {
        int count = 0;
        for (View v : views) {
            if (v.getVisibility() != GONE) {
                count++;
            }
        }
        int x = (width - count * pitch) / 2;
        for (View v : views) {
            if (v.getVisibility() != GONE) {
                place(v, x, 0);
                x += pitch;
            }
        }
    }

    private static void place(View v, int x, int y) {
        if (v.getVisibility() != GONE) {
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }
}
