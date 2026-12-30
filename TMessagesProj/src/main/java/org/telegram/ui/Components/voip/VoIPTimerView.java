package org.telegram.ui.Components.voip;

import org.telegram.messenger.voip.VoIPServiceState;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.voip.VoIPService;

public class VoIPTimerView extends View {

    StaticLayout timerLayout;
    String currentTimeStr;
    TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private static final int BADGE_DP = 26, CLEAR_SOUND_BARS = 3;
    private final TextPaint badgePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private int signalBarCount = 4;
    private boolean isDrawCallIcon = false;
    private final Drawable callsDeclineDrawable;

    Runnable updater = () -> {
        if (getVisibility() == View.VISIBLE) {
            updateTimer();
        }
    };

    public VoIPTimerView(Context context) {
        super(context);
        textPaint.setTextSize(AndroidUtilities.dp(18));
        textPaint.setFontFeatureSettings("tnum");
        badgePaint.setTypeface(AndroidUtilities.semibold());
        badgePaint.setTextAlign(Paint.Align.CENTER);
        badgePaint.setTextSize(AndroidUtilities.dpf2(8.5f));
        textPaint.setTypeface(AndroidUtilities.semibold());
        textPaint.setColor(Color.WHITE);
        callsDeclineDrawable = ContextCompat.getDrawable(context, R.drawable.calls_decline);
        callsDeclineDrawable.setBounds(0, 0, AndroidUtilities.dp(24), AndroidUtilities.dp(24));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final StaticLayout timerLayout = this.timerLayout;
        if (timerLayout != null) {
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), timerLayout.getHeight());
        } else {
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), AndroidUtilities.dp(20));
        }
    }

    public void updateTimer() {
        removeCallbacks(updater);
        VoIPServiceState service = VoIPService.getSharedState();
        if (service == null) {
            return;
        }
        String str = AndroidUtilities.formatLongDuration((int) (service.getCallDuration() / 1000));
        if (currentTimeStr == null || !currentTimeStr.equals(str)) {
            currentTimeStr = str;
            if (timerLayout == null) {
                requestLayout();
            }
            timerLayout = new StaticLayout(currentTimeStr, textPaint, (int) textPaint.measureText(currentTimeStr), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false);
        }
        postDelayed(updater, 300);

        invalidate();
    }

    @Override
    public void setVisibility(int visibility) {
        if (getVisibility() != visibility) {
            if (visibility == VISIBLE) {
                currentTimeStr = "00:00";
                timerLayout = new StaticLayout(currentTimeStr, textPaint, (int) textPaint.measureText(currentTimeStr), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false);
                updateTimer();
            } else {
                currentTimeStr = null;
                timerLayout = null;
            }
        }
        super.setVisibility(visibility);

    }

    @Override
    protected void onDraw(Canvas canvas) {
        final StaticLayout timerLayout = this.timerLayout;
        int totalWidth = timerLayout == null ? 0 : timerLayout.getWidth() + AndroidUtilities.dp(BADGE_DP);
        canvas.save();
        canvas.translate((getMeasuredWidth() - totalWidth) / 2f, 0);
        canvas.save();
        if (isDrawCallIcon) {
            canvas.translate(-AndroidUtilities.dp(7), AndroidUtilities.dp(0));
            callsDeclineDrawable.draw(canvas);
        } else {
            final float cx = AndroidUtilities.dp(BADGE_DP) / 2f - AndroidUtilities.dp(3), cy = getMeasuredHeight() / 2f;
            badgePaint.setColor(ColorUtils.setAlphaComponent(Color.WHITE, signalBarCount >= CLEAR_SOUND_BARS ? 0xFF : 0x66));
            canvas.drawText("HD", cx, cy - AndroidUtilities.dpf2(0.6f), badgePaint);
            badgePaint.setColor(Color.WHITE);
            canvas.drawText("VoIP", cx, cy + AndroidUtilities.dpf2(7.6f), badgePaint);
        }
        canvas.restore();

        if (timerLayout != null) {
            canvas.translate(AndroidUtilities.dp(BADGE_DP), 0);
            timerLayout.draw(canvas);
        }
        canvas.restore();
    }

    public void setSignalBarCount(int count) {
        signalBarCount = count;
        invalidate();
    }

    public void setDrawCallIcon() {
        isDrawCallIcon = true;
        invalidate();
    }
}
