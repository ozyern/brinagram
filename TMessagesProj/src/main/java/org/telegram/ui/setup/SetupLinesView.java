package org.telegram.ui.setup;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;

final class SetupLinesView extends View {

    private static final int LINES = 7, POINTS = 48;
    private static final long DURATION = 7000;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private @Nullable LinearGradient color;
    private float time = 1f;
    private @Nullable ValueAnimator animator;

    SetupLinesView(Context context) {
        super(context);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(AndroidUtilities.dpf2(1.2f));
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void play(long delay) {
        stop();
        if (!SharedConfig.animationsEnabled()) {
            time = 1f;
            invalidate();
            return;
        }
        time = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setStartDelay(delay);
        animator.setDuration(DURATION);
        animator.setInterpolator(null);
        animator.addUpdateListener(a -> {
            time = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final int line = SetupStyle.dark() ? 0xFFE9E9E9 : 0xFF000000;
        color = new LinearGradient(0, 0, w, 0,
            new int[] {line, line, 0xFF8A3FFC, 0xFF0080FF, 0xFFFF7700, line, line},
            new float[] {0f, 0.22f, 0.36f, 0.5f, 0.64f, 0.78f, 1f}, Shader.TileMode.CLAMP);
        paint.setShader(color);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (color == null || time <= 0f) {
            return;
        }
        final float w = getWidth(), h = getHeight();
        final float drawn = ease(Math.min(1f, time / 0.22f));
        final float calm = 1f - ease(time);
        matrix.setTranslate(w * (1.3f * time - 0.3f) * 0.9f, 0);
        color.setLocalMatrix(matrix);
        for (int i = 0; i < LINES; i++) {
            final float lane = i / (LINES - 1f) - 0.5f;
            path.rewind();
            for (int p = 0; p <= POINTS; p++) {
                final float t = p / (float) POINTS;
                if (t > drawn) {
                    break;
                }
                final float open = t * t * (3f - 2f * t);
                final double wave = Math.sin(t * 7.5 + lane * 2.2 - time * 16.0) * (0.03 + 0.07 * calm);
                final float y = (float) (h * (0.5 + lane * 0.62 * open + wave * open));
                if (p == 0) {
                    path.moveTo(0, y);
                } else {
                    path.lineTo(t * w, y);
                }
            }
            canvas.drawPath(path, paint);
        }
    }

    private static float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }
}
