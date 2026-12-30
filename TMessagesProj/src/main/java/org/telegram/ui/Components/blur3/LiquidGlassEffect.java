package org.telegram.ui.Components.blur3;

import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.Components.glass.GlassConfig;

import java.util.Arrays;

@RequiresApi(api = 33)
public class LiquidGlassEffect {

    public static class Optics {
        public float lensHeight, lensAmount;
        public boolean depth;
        public float dispersion;
        public float saturation = 1f;
        public float legibility;
        public int film;
        public int rim;
        public float rimWidth, rimFalloff = 1f;
        public float sheenReach, sheenPole, sheenSide;

        /** Light that gathers softly at the top and bottom of a lifted lens, never a line around it. */
        public void setSheen(float width, float height, float strength) {
            sheenReach = Math.min(AndroidUtilities.dpf2(7f), Math.min(width, height) * 0.5f * 0.36f);
            sheenPole = 0.24f * strength;
            sheenSide = 0.04f * strength;
        }

        public static Optics forBar(int width, int height, boolean dark) {
            final Optics o = new Optics();
            final float edge = GlassConfig.lensHeightPx();
            final float fit = edge <= 0 ? 1f : Math.min(1f, Math.min(width, height) / 2f * 0.85f / edge);
            o.lensHeight = edge * fit;
            o.lensAmount = GlassConfig.lensAmountPx() * fit;
            o.depth = GlassConfig.depthEffect;
            o.dispersion = GlassConfig.chromaticAberration ? 1f : 0f;
            o.legibility = dark ? GlassConfig.curve().legibility : -GlassConfig.curve().legibility;
            o.film = GlassConfig.barTint(dark);
            o.rim = GlassConfig.barRim(dark);
            o.rimWidth = AndroidUtilities.dpf2(0.8f);
            o.rimFalloff = GlassConfig.highContrast ? 0f : dark ? -1f : 3f;
            return o;
        }
    }

    private final RenderNode node;
    private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.liquid_glass_shader));
    private float[] state = new float[27];
    private float[] next = new float[27];
    private @Nullable RenderEffect appliedInner;
    private boolean applied;

    public LiquidGlassEffect(RenderNode node) {
        this.node = node;
    }

    public void clear() {
        if (applied) {
            applied = false;
            node.setRenderEffect(null);
        }
    }

    public void update(float width, float height, float leftTop, float rightTop, float rightBottom, float leftBottom, Optics o) {
        update(width, height, leftTop, rightTop, rightBottom, leftBottom, o, null);
    }

    public void update(float width, float height, float leftTop, float rightTop, float rightBottom, float leftBottom, Optics o, @Nullable RenderEffect inner) {
        update(width / 2f, height / 2f, width, height, leftTop, rightTop, rightBottom, leftBottom, o, inner);
    }

    public void update(float centerX, float centerY, float width, float height, float leftTop, float rightTop, float rightBottom, float leftBottom, Optics o, @Nullable RenderEffect inner) {
        final float[] n = next;
        n[0] = width / 2f;
        n[1] = height / 2f;
        n[2] = leftTop;
        n[3] = rightTop;
        n[4] = rightBottom;
        n[5] = leftBottom;
        final float corner = Math.min(Math.max(Math.max(leftTop, rightTop), Math.max(rightBottom, leftBottom)), Math.min(width, height) / 2f);
        final float band = corner <= 0f || o.lensHeight <= 0f ? 1f : Math.min(1f, corner / o.lensHeight);
        n[6] = o.lensHeight * band;
        n[7] = o.lensAmount * band;
        n[8] = o.depth ? 1f : 0f;
        n[9] = o.dispersion;
        n[10] = o.saturation;
        n[11] = o.legibility;
        final float filmAlpha = Color.alpha(o.film) / 255f;
        n[12] = Color.red(o.film) / 255f * filmAlpha;
        n[13] = Color.green(o.film) / 255f * filmAlpha;
        n[14] = Color.blue(o.film) / 255f * filmAlpha;
        n[15] = filmAlpha;
        n[16] = Color.red(o.rim) / 255f;
        n[17] = Color.green(o.rim) / 255f;
        n[18] = Color.blue(o.rim) / 255f;
        n[19] = Color.alpha(o.rim) / 255f;
        n[20] = Math.max(o.rimWidth, 0.1f);
        n[21] = o.rimFalloff;
        n[22] = centerX;
        n[23] = centerY;
        n[24] = o.sheenPole <= 0f ? 0f : o.sheenReach;
        n[25] = o.sheenPole;
        n[26] = o.sheenSide;
        if (applied && inner == appliedInner && Arrays.equals(state, n)) {
            return;
        }
        next = state;
        state = n;
        shader.setFloatUniform("center", n[22], n[23]);
        shader.setFloatUniform("size", n[0], n[1]);
        shader.setFloatUniform("radius", n[2], n[3], n[4], n[5]);
        shader.setFloatUniform("lens", n[6], n[7]);
        shader.setFloatUniform("depth", n[8]);
        shader.setFloatUniform("dispersion", n[9]);
        shader.setFloatUniform("saturation", n[10]);
        shader.setFloatUniform("legibility", n[11]);
        shader.setFloatUniform("film", n[12], n[13], n[14], n[15]);
        shader.setFloatUniform("rim", n[16], n[17], n[18], n[19]);
        shader.setFloatUniform("rim_shape", n[20], n[21]);
        shader.setFloatUniform("sheen", n[24], n[25], n[26]);
        applied = true;
        appliedInner = inner;
        final RenderEffect effect = RenderEffect.createRuntimeShaderEffect(shader, "img");
        node.setRenderEffect(inner == null ? effect : RenderEffect.createChainEffect(effect, inner));
    }
}
