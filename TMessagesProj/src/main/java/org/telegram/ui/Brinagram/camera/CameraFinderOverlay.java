package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.text.TextPaint;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Brinagram.motion.SpringSolver;

/** Everything drawn over the picture: the frosted hand-over between modes, grid, level, focus and exposure, countdown and the blink of a photo. */
@SuppressLint("ViewConstructor")
final class CameraFinderOverlay extends View implements SensorEventListener {

    static final int GRID_NONE = 0, GRID_THIRDS = 1, GRID_GOLDEN = 2, GRID_DIAGONAL = 3;
    private static final int EV_TRACK_DP = 108;
    private static final long FOCUS_SHOWN_MS = 3200;
    private static final float LEVEL_DEGREES = 0.8f;

    interface FrameListener {
        void onFrame(RectF viewport);
    }

    private final FrameListener listener;
    private final RectF view = new RectF(), wanted = new RectF(), speed = new RectF(), shape = new RectF();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.FILTER_BITMAP_FLAG), fill = new Paint(), scrim = new Paint();
    private final TextPaint digits = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Rect source = new Rect();
    private Bitmap cover;
    private float coverAlpha = 1f, blink, soft, softTarget;
    private boolean coverShown = true;
    private int grid;
    private boolean level, sensing, aligned;
    private float roll, shownRoll;
    private float focusX, focusY, focusScale = 1f, focusAlpha, exposure;
    private int focusState;
    private boolean focusLocked, focusHeld;
    private long focusUntil;
    private int count;
    private float countPhase;
    private long last;

    CameraFinderOverlay(Context context, FrameListener listener) {
        super(context);
        this.listener = listener;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        digits.setTypeface(AndroidUtilities.semibold());
        digits.setTextAlign(Paint.Align.CENTER);
        digits.setColor(Color.WHITE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setViewport(RectF rect, boolean animated) {
        wanted.set(rect);
        if (!animated || view.isEmpty()) {
            view.set(rect);
            speed.setEmpty();
            listener.onFrame(view);
        }
        wake();
    }

    RectF getViewport() {
        return wanted;
    }

    Bitmap getCover() {
        return cover;
    }

    void setCover(Bitmap bitmap) {
        cover = bitmap;
        coverShown = true;
        coverAlpha = 1f;
        wake();
    }

    void hideCover() {
        coverShown = false;
        wake();
    }

    boolean isCovered() {
        return coverShown;
    }

    void setGrid(int grid) {
        this.grid = grid;
        wake();
    }

    void setLevel(boolean level) {
        this.level = level;
        sense(level && isAttachedToWindow());
        wake();
    }

    void blink() {
        blink = 1f;
        wake();
    }

    /** Lights a face with the screen, for lenses without a flash. */
    void setSoftLight(boolean on) {
        softTarget = on ? 1f : 0f;
        wake();
    }

    void showFocus(float x, float y, boolean lock) {
        focusX = x;
        focusY = y;
        focusLocked = lock;
        focusScale = 1.45f;
        focusState = CameraEngine.FOCUS_SEARCHING;
        focusUntil = System.currentTimeMillis() + FOCUS_SHOWN_MS;
        focusHeld = true;
        wake();
    }

    void setFocusState(int state) {
        focusState = state;
        wake();
    }

    void hideFocus() {
        focusHeld = false;
        focusLocked = false;
        wake();
    }

    boolean isFocusShown() {
        return focusHeld;
    }

    boolean isFocusLocked() {
        return focusLocked;
    }

    /** @param value from -1 to 1 */
    void setExposure(float value) {
        exposure = value;
        focusUntil = System.currentTimeMillis() + FOCUS_SHOWN_MS;
        wake();
    }

    void setCount(int count) {
        this.count = count;
        countPhase = 0f;
        wake();
    }

    private void wake() {
        last = 0;
        invalidate();
    }

    private float spring(float value, float target, float v, float dt) {
        return target + SpringSolver.distance(value - target, v, MotionTokens.MORPH.stiffness(), 1f, dt);
    }

    private float springSpeed(float value, float target, float v, float dt) {
        return SpringSolver.velocity(value - target, v, MotionTokens.MORPH.stiffness(), 1f, dt);
    }

    private boolean stepViewport(float dt) {
        if (Math.abs(view.left - wanted.left) + Math.abs(view.top - wanted.top) + Math.abs(view.right - wanted.right) + Math.abs(view.bottom - wanted.bottom) < 1f) {
            if (view.equals(wanted)) {
                return false;
            }
            view.set(wanted);
            speed.setEmpty();
        } else {
            final float l = springSpeed(view.left, wanted.left, speed.left, dt), t = springSpeed(view.top, wanted.top, speed.top, dt);
            final float r = springSpeed(view.right, wanted.right, speed.right, dt), b = springSpeed(view.bottom, wanted.bottom, speed.bottom, dt);
            view.set(spring(view.left, wanted.left, speed.left, dt), spring(view.top, wanted.top, speed.top, dt), spring(view.right, wanted.right, speed.right, dt), spring(view.bottom, wanted.bottom, speed.bottom, dt));
            speed.set(l, t, r, b);
        }
        listener.onFrame(view);
        return true;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        scrim.setShader(new LinearGradient(0, 0, 0, 1, new int[] {0x66000000, 0x24000000, 0}, new float[] {0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final long now = System.nanoTime();
        final float dt = last == 0 ? 0.008f : Math.min(0.034f, (now - last) / 1e9f);
        last = now;
        boolean moving = stepViewport(dt);
        coverAlpha = CameraStyle.towards(coverAlpha, coverShown ? 1f : 0f, dt * 4.5f);
        moving |= coverAlpha != (coverShown ? 1f : 0f);

        canvas.save();
        canvas.clipRect(view);
        if (coverAlpha > 0f) {
            if (cover != null) {
                fitCover();
                picture.setAlpha(Math.round(255 * coverAlpha));
                canvas.drawBitmap(cover, source, view, picture);
                fill.setColor(Color.argb(Math.round(0x33 * coverAlpha), 0, 0, 0));
            } else {
                fill.setColor(Color.argb(Math.round(255 * coverAlpha), 0x12, 0x12, 0x14));
            }
            canvas.drawRect(view, fill);
        }
        drawScrims(canvas);
        if (grid != GRID_NONE) {
            drawGrid(canvas, 1f - 0.7f * coverAlpha);
        }
        if (level) {
            moving |= drawLevel(canvas, dt);
        }
        moving |= drawFocus(canvas, dt);
        if (blink > 0f) {
            blink = Math.max(0f, blink - dt * 6f);
            fill.setColor(Color.argb(Math.round(210 * (blink > 0.7f ? (1f - blink) / 0.3f : blink / 0.7f)), 0, 0, 0));
            canvas.drawRect(view, fill);
            moving = true;
        }
        canvas.restore();
        soft = CameraStyle.towards(soft, softTarget, dt * 7f);
        moving |= soft != softTarget;
        if (soft > 0f) {
            fill.setColor(Color.argb(Math.round(255 * soft), 255, 246, 235));
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            final float inset = dp(26) * soft;
            canvas.drawRect(0, 0, getWidth(), view.top + inset, fill);
            canvas.drawRect(0, view.bottom - inset, getWidth(), getHeight(), fill);
            canvas.drawRect(0, view.top + inset, view.left + inset, view.bottom - inset, fill);
            canvas.drawRect(view.right - inset, view.top + inset, getWidth(), view.bottom - inset, fill);
            canvas.restore();
        }
        if (count > 0) {
            countPhase = Math.min(1f, countPhase + dt * 3f);
            final float in = countPhase * (2f - countPhase);
            digits.setTextSize(dp(116));
            digits.setAlpha(Math.round(235 * in));
            digits.setShadowLayer(dp(16), 0, 0, 0x4D000000);
            canvas.save();
            canvas.translate(view.centerX(), view.centerY());
            canvas.scale(1.25f - 0.25f * in, 1.25f - 0.25f * in);
            canvas.drawText(String.valueOf(count), 0, -(digits.ascent() + digits.descent()) / 2f, digits);
            canvas.restore();
            digits.clearShadowLayer();
            moving |= countPhase < 1f;
        }
        if (moving) {
            invalidate();
        } else {
            last = 0;
            if (focusHeld && !focusLocked) {
                postInvalidateDelayed(Math.max(16, focusUntil - System.currentTimeMillis()));
            }
        }
    }

    private void fitCover() {
        final float scale = Math.min(cover.getWidth() / view.width(), cover.getHeight() / view.height());
        final int w = Math.round(view.width() * scale), h = Math.round(view.height() * scale);
        final int x = (cover.getWidth() - w) / 2, y = (cover.getHeight() - h) / 2;
        source.set(x, y, x + w, y + h);
    }

    private void drawScrims(Canvas canvas) {
        final float top = dp(150) - view.top, bottom = dp(210) - (getHeight() - view.bottom);
        if (top > dp(20)) {
            canvas.save();
            canvas.translate(view.left, view.top);
            canvas.scale(view.width(), top);
            canvas.drawRect(0, 0, 1, 1, scrim);
            canvas.restore();
        }
        if (bottom > dp(20)) {
            canvas.save();
            canvas.translate(view.left, view.bottom);
            canvas.scale(view.width(), -bottom);
            canvas.drawRect(0, 0, 1, 1, scrim);
            canvas.restore();
        }
    }

    private void drawGrid(Canvas canvas, float alpha) {
        line.setStrokeWidth(dpf2(0.66f));
        line.setColor(Color.argb(Math.round(110 * alpha), 255, 255, 255));
        if (grid == GRID_DIAGONAL) {
            canvas.drawLine(view.left, view.top, view.right, view.bottom, line);
            canvas.drawLine(view.right, view.top, view.left, view.bottom, line);
            return;
        }
        final float part = grid == GRID_GOLDEN ? 0.381966f : 1f / 3f;
        for (int i = 0; i < 2; i++) {
            final float at = i == 0 ? part : 1f - part;
            final float x = view.left + view.width() * at, y = view.top + view.height() * at;
            canvas.drawLine(x, view.top, x, view.bottom, line);
            canvas.drawLine(view.left, y, view.right, y, line);
        }
    }

    private boolean drawLevel(Canvas canvas, float dt) {
        shownRoll += (roll - shownRoll) * Math.min(1f, dt * 14f);
        final boolean straight = Math.abs(shownRoll) < LEVEL_DEGREES;
        if (straight != aligned) {
            aligned = straight;
            if (straight) {
                CameraStyle.feel(HapticTier.THRESHOLD_SNAP);
            }
        }
        final float cx = view.centerX(), cy = view.centerY(), inner = dp(26), outer = dp(58);
        line.setStrokeWidth(dpf2(straight ? 2f : 1.3f));
        line.setColor(straight ? 0xFFFFFFFF : 0x99FFFFFF);
        canvas.drawLine(cx - outer, cy, cx - inner - dp(3), cy, line);
        canvas.drawLine(cx + inner + dp(3), cy, cx + outer, cy, line);
        canvas.save();
        canvas.rotate(straight ? 0f : shownRoll, cx, cy);
        canvas.drawLine(cx - inner, cy, cx + inner, cy, line);
        canvas.restore();
        return Math.abs(roll - shownRoll) > 0.05f;
    }

    private boolean drawFocus(Canvas canvas, float dt) {
        final long now = System.currentTimeMillis();
        if (focusHeld && !focusLocked && now > focusUntil) {
            focusHeld = false;
        }
        focusAlpha = CameraStyle.towards(focusAlpha, focusHeld ? 1f : 0f, dt * 6f);
        focusScale += (1f - focusScale) * Math.min(1f, dt * 15f);
        if (focusAlpha <= 0f) {
            return false;
        }
        final float shade = focusState == CameraEngine.FOCUS_FAILED ? 0.5f : 1f, half = dp(34) * focusScale, arm = dp(9);
        final int white = Color.argb(Math.round(255 * focusAlpha * shade), 255, 255, 255);
        line.setStrokeWidth(dpf2(1.4f));
        line.setColor(white);
        shape.set(focusX - half, focusY - half, focusX + half, focusY + half);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                final float x = focusX + sx * half, y = focusY + sy * half;
                canvas.drawLine(x, y, x - sx * arm, y, line);
                canvas.drawLine(x, y, x, y - sy * arm, line);
            }
        }
        if (focusState == CameraEngine.FOCUS_DONE) {
            fill.setColor(white);
            canvas.drawCircle(focusX, focusY, dpf2(1.8f), fill);
        }
        final float side = focusX + dp(64) > view.right - dp(10) ? -1f : 1f;
        final float x = focusX + side * dp(54), track = dp(EV_TRACK_DP) / 2f, knob = focusY - exposure * track, gap = dp(12);
        line.setStrokeWidth(dpf2(1f));
        line.setColor(Color.argb(Math.round(140 * focusAlpha), 255, 255, 255));
        if (knob - gap > focusY - track) {
            canvas.drawLine(x, focusY - track, x, knob - gap, line);
        }
        if (knob + gap < focusY + track) {
            canvas.drawLine(x, knob + gap, x, focusY + track, line);
        }
        line.setStrokeWidth(dpf2(1.5f));
        line.setColor(Color.argb(Math.round(255 * focusAlpha), 255, 255, 255));
        canvas.drawCircle(x, knob, dpf2(3.4f), line);
        for (int i = 0; i < 8; i++) {
            canvas.save();
            canvas.rotate(i * 45f, x, knob);
            canvas.drawLine(x, knob - dpf2(6.2f), x, knob - dpf2(8f), line);
            canvas.restore();
        }
        return focusAlpha != (focusHeld ? 1f : 0f) || focusScale > 1.004f;
    }

    static float evTrack() {
        return dp(EV_TRACK_DP) / 2f;
    }

    private void sense(boolean on) {
        if (sensing == on) {
            return;
        }
        sensing = on;
        final SensorManager sensors = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        if (on) {
            Sensor gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (gravity == null) {
                gravity = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
            sensors.registerListener(this, gravity, SensorManager.SENSOR_DELAY_UI);
        } else {
            sensors.unregisterListener(this);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sense(level);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        sense(false);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        final float x = event.values[0], y = event.values[1];
        if (x * x + y * y < 6f) {
            return;
        }
        final float tilt = (float) Math.toDegrees(Math.atan2(x, y));
        float off = tilt - Math.round(tilt / 90f) * 90f;
        if (Math.abs(off - roll) > 0.12f) {
            roll = off;
            invalidate();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
