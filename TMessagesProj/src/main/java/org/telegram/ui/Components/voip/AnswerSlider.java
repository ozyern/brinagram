package org.telegram.ui.Components.voip;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.graphics.ColorUtils;
import androidx.core.math.MathUtils;


/** One button for an incoming call: pull it up to answer, down to decline, let go in between to change your mind. */
final class AnswerSlider {

    private static final int ACCEPT = 0xFF40C749, DECLINE = CallActionButton.END_COLOR;
    private static final float KNOB_DP = 34f, TRAVEL_DP = 62f, COMMIT = 0.82f;

    private final View host;
    private final Drawable glyph;
    private final String acceptLabel, declineLabel;
    private final CallActionButton.Pane pane = new CallActionButton.Pane();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path chevron = new Path();
    private float offset, startY;
    private boolean dragging, armed;

    AnswerSlider(View host, Drawable glyph, String acceptLabel, String declineLabel) {
        this.host = host;
        this.glyph = glyph;
        this.acceptLabel = acceptLabel;
        this.declineLabel = declineLabel;
        arrow.setStyle(Paint.Style.STROKE);
        arrow.setStrokeWidth(dpf2(2.2f));
        arrow.setStrokeCap(Paint.Cap.ROUND);
        arrow.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(dpf2(CallActionButton.LABEL_SIZE_DP));
        chevron.moveTo(-dpf2(7), dpf2(3));
        chevron.lineTo(0, -dpf2(3));
        chevron.lineTo(dpf2(7), dpf2(3));
    }

    private float travel() {
        return Math.min(dpf2(TRAVEL_DP), host.getHeight() / 2f - dpf2(KNOB_DP));
    }

    boolean onTouch(MotionEvent event, AcceptDeclineView.Listener listener) {
        final float cx = host.getWidth() / 2f, cy = host.getHeight() / 2f;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(event.getX() - cx, event.getY() - cy - offset) > dpf2(KNOB_DP + 14)) {
                    return false;
                }
                dragging = true;
                startY = event.getY() - offset;
                host.getParent().requestDisallowInterceptTouchEvent(true);
                HapticEngine.play(HapticTier.THRESHOLD_SNAP);
                host.invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    offset = MathUtils.clamp(event.getY() - startY, -travel(), travel());
                    final boolean nowArmed = Math.abs(offset) >= travel() * COMMIT;
                    if (nowArmed != armed) {
                        armed = nowArmed;
                        HapticEngine.play(HapticTier.MICRO_TICK);
                    }
                    host.invalidate();
                }
                return dragging;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && armed && event.getActionMasked() == MotionEvent.ACTION_UP && listener != null) {
                    if (offset < 0) {
                        listener.onAccept();
                    } else {
                        listener.onDecline();
                    }
                }
                dragging = armed = false;
                host.getParent().requestDisallowInterceptTouchEvent(false);
                host.invalidate();
                return false;
        }
        return false;
    }

    void draw(Canvas canvas) {
        final float cx = host.getWidth() / 2f, cy = host.getHeight() / 2f;
        if (!dragging) {
            offset *= 0.78f;
            if (Math.abs(offset) < 0.5f) {
                offset = 0f;
            }
        }
        final float share = offset / travel();
        final float phase = (SystemClock.uptimeMillis() % 1500) / 1500f;
        drawHint(canvas, cx, cy, -1, phase, Math.max(0f, 1f - Math.max(0f, share) * 2f), acceptLabel);
        drawHint(canvas, cx, cy, 1, phase, Math.max(0f, 1f - Math.max(0f, -share) * 2f), declineLabel);

        final float r = dpf2(KNOB_DP) * (dragging ? 1.06f : 1f);
        final float y = cy + offset;
        pane.draw(canvas, cx, y, r);
        fill.setColor(ColorUtils.setAlphaComponent(share <= 0 ? ACCEPT : DECLINE, Math.round(255 * MathUtils.clamp(offset == 0 ? 0.85f : 0.55f + 0.45f * Math.abs(share), 0f, 1f))));
        canvas.drawCircle(cx, y, r - dpf2(3), fill);
        final int half = dp(14);
        canvas.save();
        canvas.rotate(share <= 0 ? -135f : -135f * (1f - share), cx, y);
        glyph.setBounds((int) cx - half, (int) y - half, (int) cx + half, (int) y + half);
        glyph.draw(canvas);
        canvas.restore();
        host.postInvalidateOnAnimation();
    }

    private void drawHint(Canvas canvas, float cx, float cy, int side, float phase, float alpha, String label) {
        if (alpha <= 0f) {
            return;
        }
        final float from = dpf2(KNOB_DP + 12);
        for (int i = 0; i < 2; i++) {
            final float wave = (float) Math.sin(Math.PI * MathUtils.clamp(phase * 1.6f - i * 0.25f, 0f, 1f));
            arrow.setColor(ColorUtils.setAlphaComponent(0xFFFFFFFF, Math.round(255 * alpha * (0.25f + 0.6f * wave))));
            canvas.save();
            canvas.translate(cx, cy + side * (from + i * dpf2(9)) + (dragging ? offset * 0.25f : 0f));
            canvas.scale(1f, -side);
            canvas.drawPath(chevron, arrow);
            canvas.restore();
        }
        text.setColor(ColorUtils.setAlphaComponent(0xFFFFFFFF, Math.round(220 * alpha)));
        canvas.drawText(label, cx, cy + side * (from + dpf2(24)) + (side > 0 ? dpf2(CallActionButton.LABEL_SIZE_DP * 0.8f) : 0f), text);
    }
}
