package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import androidx.core.graphics.ColorUtils;

final class CometTrail {

    private static final float UNIT = 100f;

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private Shader tailShader, glowShader;
    private int color;

    private void setColor(int newColor) {
        if (tailShader != null && color == newColor) {
            return;
        }
        color = newColor;
        final int bright = ColorUtils.blendARGB(newColor, 0xFFFFFFFF, 0.35f);
        tailShader = new LinearGradient(0, 0, UNIT, 0,
            new int[] {ColorUtils.setAlphaComponent(newColor, 0x60), newColor, bright}, new float[] {0f, 0.75f, 1f}, Shader.TileMode.CLAMP);
        glowShader = new RadialGradient(0, 0, UNIT,
            new int[] {ColorUtils.setAlphaComponent(newColor, 0x90), ColorUtils.setAlphaComponent(newColor, 0x2C), ColorUtils.setAlphaComponent(newColor, 0)}, new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        tail.setShader(tailShader);
        glow.setShader(glowShader);
        head.setColor(0xFFFFFFFF);
    }

    void draw(Canvas canvas, float left, float right, float buffered, float x, float cy, float held, int trackColor, int bufferedColor, int progressColor) {
        setColor(progressColor);
        final float half = dpf2(2f + held);
        track.setColor(trackColor);
        canvas.drawRoundRect(left, cy - half, right, cy + half, half, half, track);
        if (buffered > left) {
            track.setColor(bufferedColor);
            canvas.drawRoundRect(left, cy - half, Math.min(right, buffered), cy + half, half, half, track);
        }
        matrix.setScale(Math.max(1f, x - left) / UNIT, 1f);
        matrix.postTranslate(left, 0);
        tailShader.setLocalMatrix(matrix);
        canvas.drawRoundRect(left, cy - half, Math.max(x, left + half * 2f), cy + half, half, half, tail);

        final float radius = dpf2(13f + 5f * held);
        matrix.setScale(radius / UNIT * 1.5f, radius / UNIT);
        matrix.postTranslate(x - radius * 0.3f, cy);
        glowShader.setLocalMatrix(matrix);
        canvas.drawOval(x - radius * 1.8f, cy - radius, x + radius * 1.2f, cy + radius, glow);
        canvas.drawCircle(x, cy, dpf2(5f + 2f * held), tail);
        canvas.drawCircle(x, cy, dpf2(2.6f + 1.2f * held), head);
    }
}
