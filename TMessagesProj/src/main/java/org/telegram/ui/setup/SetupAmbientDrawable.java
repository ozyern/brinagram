package org.telegram.ui.setup;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.Components.CubicBezierInterpolator;

public final class SetupAmbientDrawable extends Drawable {

    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private final boolean dark;
    private @Nullable Object shader;
    private float glow, phase;
    private int alpha = 255;
    private @Nullable ValueAnimator animator;

    public SetupAmbientDrawable(boolean dark) {
        this.dark = dark;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                shader = new Shaders(dark);
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
    }

    public boolean isDark() {
        return dark;
    }

    public void setGlow(float target, long duration) {
        if (animator != null) {
            animator.cancel();
        }
        if (duration <= 0 || !SharedConfig.animationsEnabled() || !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)) {
            glow = target;
            invalidateSelf();
            return;
        }
        final float fromGlow = glow, fromPhase = phase;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(duration);
        animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(a -> {
            final float t = (float) a.getAnimatedValue();
            glow = AndroidUtilities.lerp(fromGlow, target, t);
            phase = fromPhase + 1.6f * t;
            invalidateSelf();
        });
        animator.start();
    }

    public void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onBoundsChange(@NonNull Rect b) {
        if (shader == null) {
            paint.setShader(new LinearGradient(0, b.top, 0, b.top + b.height() * 0.42f,
                dark ? new int[] {0xFF0B1A2C, 0xFF1E1710, 0xFF1A0F14, 0xFF000000} : new int[] {0xFFE0ECF7, 0xFFF1E8DE, 0xFFECE1E4, 0xFFF1F0F3},
                new float[] {0f, 0.35f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        if (b.isEmpty() || alpha == 0) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            if (canvas.isHardwareAccelerated()) {
                Shaders.drawLayer((Shaders) shader, canvas, b, paint, glow, phase, alpha);
                return;
            }
            ((Shaders) shader).update(paint, b.width(), b.height(), glow, phase);
        }
        paint.setAlpha(alpha);
        canvas.drawRect(b, paint);
    }

    @Override
    public void setAlpha(int value) {
        if (alpha != value) {
            alpha = value;
            invalidateSelf();
        }
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return alpha == 255 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
    }

    /** A separate class, so that older Android versions never load RuntimeShader. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private static final class Shaders {
        private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.brina_setup_ambient));
        private final RenderNode layer = new RenderNode("ambient");
        private float layerGlow = Float.NaN, layerPhase;

        Shaders(boolean dark) {
            shader.setFloatUniform("dark", dark ? 1f : 0f);
            shader.setFloatUniform("arc", 1f);
            layer.setUseCompositingLayer(true, null);
        }

        static void drawLayer(Shaders shaders, Canvas canvas, Rect b, Paint paint, float glow, float phase, int alpha) {
            final RenderNode layer = shaders.layer;
            final boolean resized = layer.setPosition(b);
            if (resized || !layer.hasDisplayList() || shaders.layerGlow != glow || shaders.layerPhase != phase) {
                shaders.update(paint, b.width(), b.height(), glow, phase);
                paint.setAlpha(255);
                layer.beginRecording().drawRect(0, 0, b.width(), b.height(), paint);
                layer.endRecording();
                shaders.layerGlow = glow;
                shaders.layerPhase = phase;
            }
            layer.setAlpha(alpha / 255f);
            canvas.drawRenderNode(layer);
        }

        void update(Paint paint, float w, float h, float glow, float phase) {
            shader.setFloatUniform("extent", w, h);
            shader.setFloatUniform("glow", glow);
            shader.setFloatUniform("phase", phase);
            paint.setShader(shader);
        }
    }
}
