package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

/** Sound bars on glass. While the call is being saved the glass turns crimson, the bars move and the label counts. */
@SuppressLint("ViewConstructor")
public class CallRecordButtonView extends CallControlButtonView {

    private static final float[] BARS = {0.6f, 10f, 17f, 29f, 17f, 10f, 0.6f};
    private static final float PITCH_DP = 4.7f, BAR_DP = 2.5f;
    private static final long PULSE_MS = 2200, TICK_MS = 33;

    private final Paint bars = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String idle = LocaleController.getString(R.string.BrinaRecord), busy = LocaleController.getString(R.string.BrinaRecordStop);
    private boolean recording;
    private int shownSecond;
    private String time = "";
    private float timeWidth;

    public CallRecordButtonView(Context context, CallBackdropView backdrop) {
        super(context, backdrop, 0, LocaleController.getString(R.string.BrinaRecord));
        bars.setColor(0xFFFFFFFF);
        bars.setStrokeCap(Paint.Cap.ROUND);
        bars.setStrokeWidth(dpf2(BAR_DP));
        labelPaint.setFontFeatureSettings("tnum");
        asToggle();
        update();
    }

    public void update() {
        final boolean now = CallRecorder.isRecording();
        setContentDescription(now ? busy : idle);
        if (now != recording) {
            recording = now;
            shownSecond = -1;
            setOn(now);
            invalidate();
        }
    }

    private static float wave(long now, float shift) {
        return 0.5f + 0.5f * (float) Math.sin((now % PULSE_MS) * 2 * Math.PI / PULSE_MS + shift);
    }

    @Override
    protected void drawBody(Canvas canvas, float lit) {
        super.drawBody(canvas, 0f);
        if (lit > 0f) {
            final float pulse = recording ? wave(SystemClock.uptimeMillis(), 0f) : 0.5f;
            glass.tinted(canvas, circle, circle.width() / 2f, ColorUtils.setAlphaComponent(0xFFB3202A, Math.round((150 + 50 * pulse) * lit)));
            glass.sheen(canvas, circle, circle.width() / 2f, lit);
        }
    }

    @Override
    protected void drawGlyph(Canvas canvas, float cx, float cy, float strength, float lit) {
        final long now = SystemClock.uptimeMillis();
        bars.setAlpha(Math.round(255 * strength));
        for (int i = 0; i < BARS.length; i++) {
            final float x = cx + (i - BARS.length / 2) * dpf2(PITCH_DP);
            final float moving = 0.45f + 0.55f * wave(now * 3, i * 1.7f);
            final float half = dpf2(BARS[i]) / 2f * (1f + (moving - 1f) * lit);
            canvas.drawLine(x, cy - half, x, cy + half, bars);
        }
        if (recording) {
            postInvalidateDelayed(TICK_MS);
        }
    }

    @Override
    protected void drawLabel(Canvas canvas, float cx, float baseline, float strength) {
        if (!recording) {
            super.drawLabel(canvas, cx, baseline, strength);
            return;
        }
        final int second = (int) (CallRecorder.elapsedMs() / 1000);
        if (second != shownSecond) {
            shownSecond = second;
            time = AndroidUtilities.formatLongDuration(second);
            timeWidth = labelPaint.measureText(time);
        }
        final float r = dpf2(3f), gap = dpf2(5f), left = cx - (2 * r + gap + timeWidth) / 2f;
        dot.setColor(ColorUtils.setAlphaComponent(0xFFFF4D4F, Math.round(255 * (0.55f + 0.45f * wave(SystemClock.uptimeMillis(), 0f)))));
        canvas.drawCircle(left + r, baseline - dpf2(4.6f), r, dot);
        labelPaint.setColor(0xFFFFFFFF);
        canvas.drawText(time, left + 2 * r + gap + timeWidth / 2f, baseline, labelPaint);
    }
}
