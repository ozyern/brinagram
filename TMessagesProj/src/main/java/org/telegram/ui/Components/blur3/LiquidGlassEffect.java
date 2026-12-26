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

/** The lens, film and lit edge of one glass surface, as the render effect of the node holding its backdrop. */
@RequiresApi(api = 33)
public class LiquidGlassEffect {

    /** How a surface bends, tints and catches light; pixels. */
    public static class Optics {
        public float lensHeight, lensAmount;
        public boolean depth;
        public float dispersion;
        public float saturation = 1f;
        public float legibility;
        public int film;
        public int rim;
        public float rimWidth, rimFalloff = 1f;

        /** The material of the bars, from the glass settings, cut for a pane of this size. */
        public static Optics forBar(int width, int height, boolean dark) {
            final Optics o = new Optics();
            // the lens is cut for a 68dp bar; smaller panes get a proportionally smaller one
            final float edge = GlassConfig.lensHeightPx();
            final float fit = edge <= 0 ? 1f : Math.min(1f, Math.min(width, height) / 2f * 0.85f / edge);
            o.lensHeight = edge * fit;
            o.lensAmount = GlassConfig.lensAmountPx() * fit;
            o.depth = GlassConfig.depthEffect;
            o.dispersion = GlassConfig.chromaticAberration ? 1f : 0f;
            o.legibility = dark ? 0.5f : -0.5f;
            o.film = GlassConfig.barTint(dark);
            o.rim = GlassConfig.barRim(dark);
            o.rimWidth = AndroidUtilities.dpf2(0.8f);
            o.rimFalloff = 3f;
            return o;
        }
    }

    private final RenderNode node;
    private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.liquid_glass_shader));
    private float[] state = new float[24];
    private float[] next = new float[24];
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

    /** @param inner runs on the backdrop before the lens, e.g. a blur */
    public void update(float width, float height, float leftTop, float rightTop, float rightBottom, float leftBottom, Optics o, @Nullable RenderEffect inner) {
        update(width / 2f, height / 2f, width, height, leftTop, rightTop, rightBottom, leftBottom, o, inner);
    }

    /** For a pane smaller than its node, centered at {@code centerX, centerY}. */
    public void update(float centerX, float centerY, float width, float height, float leftTop, float rightTop, float rightBottom, float leftBottom, Optics o, @Nullable RenderEffect inner) {
        final float[] n = next;
        n[0] = width / 2f;
        n[1] = height / 2f;
        n[2] = leftTop;
        n[3] = rightTop;
        n[4] = rightBottom;
        n[5] = leftBottom;
        n[6] = o.lensHeight;
        n[7] = o.lensAmount;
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
        applied = true;
        appliedInner = inner;
        final RenderEffect effect = RenderEffect.createRuntimeShaderEffect(shader, "img");
        node.setRenderEffect(inner == null ? effect : RenderEffect.createChainEffect(effect, inner));
    }
}
