package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

import java.util.Locale;

/** Steps the lens can really reach. Dragging along them opens a dial for everything in between. */
@SuppressLint("ViewConstructor")
final class CameraZoomBarView extends View {

    private static final float[] STEPS = {1f, 2f, 5f, 10f};
    private static final int SLOT_DP = 44, DISC_DP = 34;
    /** Degrees of the dial for one doubling. */
    private static final float DOUBLING = 17f;

    private final Paint film = new Paint(Paint.ANTI_ALIAS_FLAG), tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Utilities.Callback<Float> onZoom;
    private float[] stops = {1f};
    private String[] names = {"1"};
    private String current = "1×";
    private float min = 1f, max = 1f, zoom = 1f, shownZoom = 1f, place, open;
    private boolean dial, down;
    private float downX, downZoom;
    private int lastNotch;
    private long last;
    private final Runnable closeDial = () -> {
        dial = false;
        invalidate();
    };
    private final Runnable openDial = this::openDial;

    CameraZoomBarView(Context context, Utilities.Callback<Float> onZoom) {
        super(context);
        this.onZoom = onZoom;
        text.setTypeface(AndroidUtilities.semibold());
        text.setTextAlign(Paint.Align.CENTER);
        tick.setStrokeCap(Paint.Cap.ROUND);
        tick.setStrokeWidth(dpf2(1.3f));
        setFocusable(true);
    }

    void setRange(float min, float max) {
        this.min = min;
        this.max = max;
        int count = min < 0.95f ? 1 : 0;
        for (float step : STEPS) {
            if (step <= max && step < 10f) {
                count++;
            }
        }
        stops = new float[count];
        names = new String[count];
        int i = 0;
        if (min < 0.95f) {
            stops[i++] = min;
        }
        for (float step : STEPS) {
            if (step <= max && step < 10f) {
                stops[i++] = step;
            }
        }
        for (i = 0; i < count; i++) {
            names[i] = number(stops[i]);
        }
        setZoom(Math.max(min, Math.min(max, zoom)));
        shownZoom = zoom;
        place = nearest();
    }

    private static String number(float v) {
        return Math.abs(v - Math.round(v)) < 0.05f ? String.valueOf(Math.round(v)) : String.format(Locale.US, "%.1f", v);
    }

    float getZoom() {
        return zoom;
    }

    float clamp(float v) {
        return Math.max(min, Math.min(max, v));
    }

    void setZoom(float value) {
        zoom = clamp(value);
        final String next = number(zoom) + "×";
        if (!next.equals(current)) {
            current = next;
            setContentDescription(LocaleController.getString(R.string.BrinaCameraZoom) + " " + current);
        }
        invalidate();
    }

    private int nearest() {
        int best = 0;
        for (int i = 0; i < stops.length; i++) {
            if (zoom >= stops[i] - 0.05f) {
                best = i;
            }
        }
        return best;
    }

    private void choose(float value) {
        if (value != zoom) {
            setZoom(value);
            onZoom.run(zoom);
        }
    }

    private void openDial() {
        if (max > min && down && !dial) {
            dial = true;
            lastNotch = notch(zoom);
            CameraStyle.feel(HapticTier.SOFT_TAP);
            invalidate();
        }
    }

    private static int notch(float zoom) {
        return (int) Math.floor(Math.log(zoom) / Math.log(2) * 10 + 0.001);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                final float reach = dp(SLOT_DP) * stops.length / 2f + dp(12);
                if (!dial && (Math.abs(event.getX() - getWidth() / 2f) > reach || event.getY() < getHeight() - dp(SLOT_DP))) {
                    return false;
                }
                down = true;
                downX = event.getX();
                downZoom = zoom;
                removeCallbacks(closeDial);
                postDelayed(openDial, ViewConfiguration.getLongPressTimeout() / 2);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (!dial && Math.abs(event.getX() - downX) > AndroidUtilities.touchSlop) {
                    removeCallbacks(openDial);
                    downX = event.getX();
                    openDial();
                }
                if (dial) {
                    final float doublings = (downX - event.getX()) / dp(92);
                    choose(clamp(downZoom * (float) Math.pow(2, doublings)));
                    final int at = notch(zoom);
                    if (at != lastNotch) {
                        lastNotch = at;
                        CameraStyle.feel(HapticTier.MICRO_TICK);
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                down = false;
                removeCallbacks(openDial);
                if (dial) {
                    postDelayed(closeDial, 900);
                } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    final int slot = (int) Math.floor((event.getX() - getWidth() / 2f) / dp(SLOT_DP) + stops.length / 2f);
                    if (slot >= 0 && slot < stops.length) {
                        CameraStyle.feel(HapticTier.TOGGLE_FLIP);
                        choose(stops[slot]);
                    }
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final long now = System.nanoTime();
        final float dt = last == 0 ? 0f : Math.min(0.034f, (now - last) / 1e9f);
        last = now;
        final int at = nearest();
        place += (at - place) * Math.min(1f, dt * 16f);
        if (Math.abs(at - place) < 0.005f) {
            place = at;
        }
        open = CameraStyle.towards(open, dial ? 1f : 0f, dt * 5f);
        shownZoom = zoom;
        if (open < 1f) {
            drawStops(canvas, 1f - open, at);
        }
        if (open > 0f) {
            drawDial(canvas, open * open * (3f - 2f * open));
        }
        if (place != at || open != (dial ? 1f : 0f)) {
            invalidate();
        } else {
            last = 0;
        }
    }

    private void drawStops(Canvas canvas, float alpha, int at) {
        final float cy = getHeight() - dp(SLOT_DP) / 2f, slot = dp(SLOT_DP), first = getWidth() / 2f - slot * (stops.length - 1) / 2f;
        film.setColor(CameraStyle.FILM);
        film.setAlpha(Math.round(0x99 * alpha));
        canvas.drawCircle(first + place * slot, cy, dp(DISC_DP) / 2f, film);
        for (int i = 0; i < stops.length; i++) {
            final float near = Math.max(0f, 1f - Math.abs(place - i));
            text.setTextSize(dpf2(13.5f));
            text.setColor(CameraStyle.STRONG);
            text.setAlpha(Math.round(255 * alpha * (0.8f + 0.2f * near)));
            text.setShadowLayer(dp(3), 0, 0, 0x59000000);
            canvas.drawText(i == at ? current : names[i], first + i * slot, cy - (text.ascent() + text.descent()) / 2f, text);
        }
        text.clearShadowLayer();
    }

    /** Numbers stay upright and of one size: glyphs are drawn anew for every angle and scale, which a moving dial has in every frame. */
    private void drawDial(Canvas canvas, float alpha) {
        final float cx = getWidth() / 2f, radius = dp(230), top = dp(30) + dp(14) * (1f - alpha), cy = top + radius;
        film.setColor(ColorUtils.setAlphaComponent(0xFF161619, Math.round(0x8C * alpha)));
        canvas.drawCircle(cx, cy, radius, film);
        final double octave = Math.log(shownZoom) / Math.log(2);
        final int from = (int) Math.ceil(Math.log(min) / Math.log(2) * 10 - 0.01), to = (int) Math.floor(Math.log(max) / Math.log(2) * 10 + 0.01);
        for (int i = from; i <= to; i++) {
            final float angle = (float) (i / 10.0 - octave) * DOUBLING;
            if (Math.abs(angle) > 48f) {
                continue;
            }
            final boolean whole = i % 10 == 0;
            tick.setColor(CameraStyle.STRONG);
            tick.setAlpha(Math.round((whole ? 230 : 110) * alpha * (1f - Math.abs(angle) / 48f)));
            canvas.save();
            canvas.rotate(angle, cx, cy);
            canvas.drawLine(cx, top + dp(8), cx, top + dp(whole ? 17 : 13), tick);
            canvas.restore();
        }
        for (int i = 0; i < stops.length; i++) {
            final float angle = (float) (Math.log(stops[i]) / Math.log(2) - octave) * DOUBLING;
            if (Math.abs(angle) < 48f) {
                final double turn = Math.toRadians(angle);
                final float reach = cy - top - dp(29);
                text.setTextSize(dpf2(11.5f));
                text.setColor(CameraStyle.STRONG);
                text.setAlpha(Math.round(190 * alpha * (1f - Math.abs(angle) / 48f)));
                canvas.drawText(names[i], cx + (float) Math.sin(turn) * reach, cy - (float) Math.cos(turn) * reach - (text.ascent() + text.descent()) / 2f, text);
            }
        }
        tick.setColor(CameraStyle.STRONG);
        tick.setAlpha(Math.round(255 * alpha));
        tick.setStrokeWidth(dpf2(2.2f));
        canvas.drawLine(cx, top - dp(3), cx, top + dp(19), tick);
        tick.setStrokeWidth(dpf2(1.3f));
        text.setTextSize(dpf2(15f));
        text.setColor(CameraStyle.STRONG);
        text.setAlpha(Math.round(255 * alpha));
        canvas.drawText(current, cx, top - dp(11), text);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    @Override
    public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            choose(clamp(zoom * (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1.5f : 1f / 1.5f)));
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }
}
