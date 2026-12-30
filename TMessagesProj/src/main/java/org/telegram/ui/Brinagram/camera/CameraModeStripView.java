package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;

import org.telegram.messenger.HapticTier;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Components.glass.RefractiveThumbRenderer;

@SuppressLint("ViewConstructor")
public class CameraModeStripView extends View {

    public static final int MODE_VIDEO = 0;
    public static final int MODE_PHOTO = 1;

    private final String[] labels;
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RefractiveThumbRenderer thumb = new RefractiveThumbRenderer(this);
    private final RefractiveThumbRenderer.Content content = this::drawLabels;
    private final RectF segment = new RectF();
    private final float[] centers = new float[2];
    private final float[] widths = new float[2];
    private final Utilities.Callback<Integer> onModeChanged;
    private int mode = MODE_PHOTO;
    private int nearest = MODE_PHOTO;
    private float downX, grip;
    private boolean carrying;

    public CameraModeStripView(Context context, Utilities.Callback<Integer> onModeChanged) {
        super(context);
        this.onModeChanged = onModeChanged;
        labels = new String[] {
            LocaleController.getString(R.string.BrinaCameraVideo).toUpperCase(),
            LocaleController.getString(R.string.BrinaCameraPhoto).toUpperCase()
        };
        textPaint.setTypeface(AndroidUtilities.bold());
        textPaint.setTextSize(dp(13));
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode, boolean animated) {
        if (this.mode == mode) {
            return;
        }
        this.mode = mode;
        if (!animated) {
            thumb.jump();
        }
        invalidate();
        if (onModeChanged != null) {
            onModeChanged.run(mode);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(32));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final float gap = dp(24);
        widths[0] = textPaint.measureText(labels[0]);
        widths[1] = textPaint.measureText(labels[1]);
        centers[MODE_PHOTO] = w / 2f;
        centers[MODE_VIDEO] = w / 2f - (widths[0] / 2f + gap + widths[1] / 2f);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                carrying = false;
                nearest = mode;
                thumb.physics.hold();
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (!carrying && Math.abs(e.getX() - downX) > AndroidUtilities.touchSlop) {
                    carrying = true;
                    grip = thumb.physics.x() + e.getX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (carrying) {
                    // The labels follow the finger, so the thumb travels the other way along them.
                    final float x = grip - e.getX();
                    final float t = Math.max(0f, Math.min(1f, (x - centers[MODE_VIDEO]) / (centers[MODE_PHOTO] - centers[MODE_VIDEO])));
                    thumb.physics.setRange(centers[MODE_VIDEO], centers[MODE_PHOTO]);
                    thumb.physics.drag(x, lerp(widths[0], widths[1], t) + dp(28));
                    if (Math.round(t) != nearest) {
                        nearest = Math.round(t);
                        CameraStyle.feel(HapticTier.MICRO_TICK);
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                thumb.physics.release();
                if (carrying) {
                    setMode(e.getActionMasked() == MotionEvent.ACTION_UP ? nearest : mode, true);
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    final float x = e.getX() - getWidth() / 2f + thumb.physics.x();
                    final int next = Math.abs(x - centers[MODE_VIDEO]) < Math.abs(x - centers[MODE_PHOTO]) ? MODE_VIDEO : MODE_PHOTO;
                    if (next != mode) {
                        CameraStyle.feel(HapticTier.TOGGLE_FLIP);
                    }
                    setMode(next, true);
                }
                invalidate();
                return true;
            }
        }
        return super.onTouchEvent(e);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float cy = getHeight() / 2f, half = widths[mode] / 2f + dp(14);
        segment.set(centers[mode] - half, cy - dp(14), centers[mode] + half, cy + dp(14));
        thumb.aim(mode, segment);
        thumb.step();
        canvas.save();
        canvas.translate(getWidth() / 2f - thumb.physics.x(), 0);
        thumb.drawRest(canvas, 0xCC1C1C1E);
        thumb.drawRefracted(canvas, content);
        thumb.drawRim(canvas, true);
        canvas.restore();
    }

    private void drawLabels(Canvas canvas) {
        final float baseline = getHeight() / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
        final float position = (thumb.physics.x() - centers[MODE_VIDEO]) / Math.max(1f, centers[MODE_PHOTO] - centers[MODE_VIDEO]);
        for (int i = 0; i < 2; i++) {
            final float active = 1f - Math.min(1f, Math.abs(position - i));
            textPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(CameraStyle.QUIET, CameraStyle.STRONG, active));
            canvas.drawText(labels[i], centers[i] - widths[i] / 2f, baseline, textPaint);
        }
    }
}
