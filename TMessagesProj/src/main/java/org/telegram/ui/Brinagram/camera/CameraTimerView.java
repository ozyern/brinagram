package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Brinagram.motion.MotionTokens;

/** The running time of a video, in figures that do not shift. */
final class CameraTimerView extends View {

    private final Paint film = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private long since, kept;
    private boolean running, paused;
    private long shownSecond = -1;
    private String shown = "00:00";
    private final Runnable tick = this::tick;

    CameraTimerView(Context context) {
        super(context);
        text.setTypeface(AndroidUtilities.semibold());
        text.setFontFeatureSettings("tnum");
        text.setTextSize(dp(15));
        text.setColor(CameraStyle.STRONG);
        film.setColor(CameraStyle.FILM);
        dot.setColor(CameraStyle.RECORD);
        setAlpha(0f);
        setVisibility(INVISIBLE);
    }

    void start() {
        kept = 0;
        shownSecond = -1;
        since = SystemClock.elapsedRealtime();
        running = true;
        paused = false;
        appear(true);
        tick();
    }

    void setPaused(boolean paused) {
        if (this.paused == paused) {
            return;
        }
        this.paused = paused;
        if (paused) {
            kept = elapsed();
        } else {
            since = SystemClock.elapsedRealtime();
        }
        invalidate();
    }

    void stop() {
        running = false;
        removeCallbacks(tick);
        appear(false);
    }

    private long elapsed() {
        return paused ? kept : kept + SystemClock.elapsedRealtime() - since;
    }

    private void appear(boolean in) {
        animate().cancel();
        setVisibility(VISIBLE);
        animate().alpha(in ? 1f : 0f).setDuration(MotionTokens.MORPH.duration()).setInterpolator(MotionTokens.MORPH.interpolator()).withEndAction(in ? null : () -> setVisibility(INVISIBLE)).start();
    }

    private void tick() {
        final long second = elapsed() / 1000;
        if (second != shownSecond) {
            shownSecond = second;
            shown = AndroidUtilities.formatLongDuration((int) second);
            requestLayout();
        }
        invalidate();
        if (running) {
            postDelayed(tick, 250);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(Math.round(text.measureText(shown)) + dp(36), dp(32));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float cy = getHeight() / 2f;
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), cy, cy, film);
        dot.setAlpha(paused || (SystemClock.elapsedRealtime() - since) / 500 % 2 == 1 ? 90 : 255);
        canvas.drawCircle(dp(15), cy, dpf2(3.5f), dot);
        canvas.drawText(shown, dp(24), cy - (text.ascent() + text.descent()) / 2f, text);
    }
}
