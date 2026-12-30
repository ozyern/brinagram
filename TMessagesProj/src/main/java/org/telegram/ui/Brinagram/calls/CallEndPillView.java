package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.telegram.messenger.R;

/** Hangs up. As wide as the two middle columns of the deck. */
@SuppressLint("ViewConstructor")
public class CallEndPillView extends CallControlButtonView {

    private static final int WIDTH_DP = 144, PILL_DP = 62;

    private final RectF pill = new RectF();

    public CallEndPillView(Context context, String label) {
        super(context, null, R.drawable.brina_call_end, label);
    }

    @Override
    protected void drawBody(Canvas canvas, float lit) {
        final float halfWidth = Math.min(getWidth(), dp(WIDTH_DP)) / 2f, halfHeight = dp(PILL_DP) / 2f;
        pill.set(circle.centerX() - halfWidth, circle.centerY() - halfHeight, circle.centerX() + halfWidth, circle.centerY() + halfHeight);
        glass.solid(canvas, pill, halfHeight, CallGlass.CORAL, 1f);
    }

    @Override
    protected void drawGlyph(Canvas canvas, float cx, float cy, float strength, float lit) {
        canvas.save();
        canvas.scale(0.53f, 0.53f, cx, cy);
        super.drawGlyph(canvas, cx, cy, strength, lit);
        canvas.restore();
    }
}
