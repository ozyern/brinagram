package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.core.graphics.ColorUtils;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.motion.ElasticTouchController;
import org.telegram.ui.Components.glass.GlassRim;
import org.telegram.ui.Components.voip.CallActionButton;

/** A ring that opens into a capsule with the running time while the call is being saved. */
@SuppressLint("ViewConstructor")
public class RecordCallButton extends View {

    private static final int CRIMSON = 0xA6851519;
    private static final float CAPSULE_HALF_WIDTH_DP = 39f, CAPSULE_HALF_HEIGHT_DP = 22f;
    private static final long PULSE_MS = 1800, TICK_MS = 50;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint timePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final CallActionButton.Pane pane = new CallActionButton.Pane();
    private final GlassRim rim = new GlassRim();
    private final RectF shape = new RectF();
    private final String idle = LocaleController.getString(R.string.BrinaRecord), busy = LocaleController.getString(R.string.BrinaRecordStop);

    private boolean recording;
    private float opened;
    private int shownSecond = -1;
    private String time = "";
    private float timeWidth;

    private final SpringAnimation spring = new SpringAnimation(this, new FloatPropertyCompat<RecordCallButton>("opened") {
        @Override
        public float getValue(RecordCallButton view) {
            return view.opened;
        }

        @Override
        public void setValue(RecordCallButton view, float value) {
            view.opened = value;
            view.invalidate();
        }
    }).setSpring(new SpringForce().setDampingRatio(0.72f).setStiffness(380f)).setMinimumVisibleChange(0.002f);

    public RecordCallButton(Context context) {
        super(context);
        ring.setStyle(Paint.Style.STROKE);
        timePaint.setColor(0xFFFFFFFF);
        timePaint.setTextSize(dpf2(14));
        timePaint.setTypeface(AndroidUtilities.semibold());
        timePaint.setFontFeatureSettings("tnum");
        labelPaint.setColor(CallActionButton.LABEL_COLOR);
        labelPaint.setTextSize(dpf2(CallActionButton.LABEL_SIZE_DP));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        ElasticTouchController.attach(this);
        update(false);
    }

    public void update(boolean animated) {
        final boolean now = CallRecorder.isRecording();
        setContentDescription(now ? busy : idle);
        if (now == recording) {
            return;
        }
        recording = now;
        shownSecond = -1;
        if (animated && isAttachedToWindow()) {
            spring.animateToFinalPosition(now ? 1f : 0f);
        } else {
            spring.cancel();
            opened = now ? 1f : 0f;
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(CallActionButton.HEIGHT_DP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float shown = Math.max(0f, Math.min(1f, opened));
        final float cx = getWidth() / 2f, cy = dp(CallActionButton.SIZE_DP) / 2f, circle = dp(CallActionButton.SIZE_DP) / 2f;
        final float halfWidth = Math.min(lerp(circle, dpf2(CAPSULE_HALF_WIDTH_DP), opened), getWidth() / 2f - dp(1)), halfHeight = lerp(circle, dpf2(CAPSULE_HALF_HEIGHT_DP), opened);
        shape.set(cx - halfWidth, cy - halfHeight, cx + halfWidth, cy + halfHeight);
        final float corner = Math.min(halfWidth, halfHeight);
        if (shown <= 0f) {
            pane.draw(canvas, cx, cy, circle);
        } else {
            fill.setColor(ColorUtils.blendARGB(0x2EFFFFFF, CRIMSON, shown));
            canvas.drawRoundRect(shape, corner, corner, fill);
            rim.draw(canvas, shape, ColorUtils.blendARGB(0x80FFFFFF, 0x99FFB4AE, shown), dpf2(1f));
        }

        if (shown < 1f) {
            final int alpha = (int) (255 * (1f - shown));
            ring.setColor(ColorUtils.setAlphaComponent(0xFFFFFFFF, alpha));
            ring.setStrokeWidth(dpf2(2f));
            canvas.drawCircle(cx, cy, dpf2(11f), ring);
            dot.setColor(ColorUtils.setAlphaComponent(0xFFFFFFFF, alpha));
            canvas.drawCircle(cx, cy, dpf2(5.5f), dot);
        }
        if (shown > 0f && recording) {
            readTime();
            final float size = dpf2(4f), gap = dpf2(6f), total = size * 2 + gap + timeWidth;
            final float left = cx - total / 2f;
            final double turn = SystemClock.uptimeMillis() % PULSE_MS * 2 * Math.PI / PULSE_MS;
            final float glow = 0.8f + 0.2f * (float) Math.cos(turn);
            dot.setColor(ColorUtils.setAlphaComponent(0xFFFF4D4F, (int) (255 * glow * shown)));
            canvas.drawCircle(left + size, cy, size, dot);
            timePaint.setAlpha((int) (255 * shown));
            canvas.drawText(time, left + size * 2 + gap, cy + dpf2(5f), timePaint);
            postInvalidateDelayed(TICK_MS);
        }
        canvas.drawText(recording ? busy : idle, cx, dp(CallActionButton.SIZE_DP + 8) + dpf2(CallActionButton.LABEL_SIZE_DP), labelPaint);
    }

    private void readTime() {
        final int second = (int) (CallRecorder.elapsedMs() / 1000);
        if (second != shownSecond) {
            shownSecond = second;
            time = AndroidUtilities.formatLongDuration(second);
            timeWidth = timePaint.measureText(time);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }
}
