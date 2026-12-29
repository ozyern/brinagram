package org.telegram.ui.Components.glass;

import androidx.annotation.Nullable;

public enum GlassPreset {

    FROSTED("frosted", GlassConfig.STYLE_LIQUID, 0.55f, 2f, 3f, 0.45f, 0.45f, false, 0.36f),
    CLEAR("clear", GlassConfig.STYLE_LIQUID, 0.20f, 1.8f, 1f, 0.60f, 0.69f, false, 0.16f),
    REFRACTIVE("refractive", GlassConfig.STYLE_LIQUID, 0.30f, 2.2f, 1.2f, 0.85f, 1f, true, 0.18f),
    MINIMAL("minimal", GlassConfig.STYLE_BLUR, 0.35f, 1.6f, 2f, 0f, 0f, false, 0.40f);

    public final String key;
    public final int style;
    public final float intensity, vibrancy, blur, lensHeight, lensAmount, surfaceOpacity;
    public final boolean aberration;

    GlassPreset(String key, int style, float intensity, float vibrancy, float blur, float lensHeight, float lensAmount, boolean aberration, float surfaceOpacity) {
        this.key = key;
        this.style = style;
        this.intensity = intensity;
        this.vibrancy = vibrancy;
        this.blur = blur;
        this.lensHeight = lensHeight;
        this.lensAmount = lensAmount;
        this.aberration = aberration;
        this.surfaceOpacity = surfaceOpacity;
    }

    public boolean matches(int style, float intensity, float vibrancy, float blur, float lensHeight, float lensAmount, boolean aberration, float surfaceOpacity) {
        return this.style == style && same(this.intensity, intensity) && same(this.vibrancy, vibrancy) && same(this.blur, blur)
            && same(this.lensHeight, lensHeight) && same(this.lensAmount, lensAmount) && this.aberration == aberration && same(this.surfaceOpacity, surfaceOpacity);
    }

    private static boolean same(float a, float b) {
        return Math.abs(a - b) < 0.005f;
    }

    @Nullable
    public static GlassPreset current() {
        for (GlassPreset p : values()) {
            if (p.matches(GlassConfig.style, GlassConfig.intensity, GlassConfig.vibrancy, GlassConfig.blurRadius, GlassConfig.lensHeight,
                    GlassConfig.lensAmount, GlassConfig.chromaticAberration, GlassConfig.surfaceOpacity)) {
                return p;
            }
        }
        return null;
    }

    public void apply() {
        GlassConfig.style = style;
        GlassConfig.intensity = intensity;
        GlassConfig.vibrancy = vibrancy;
        GlassConfig.blurRadius = blur;
        GlassConfig.lensHeight = lensHeight;
        GlassConfig.lensAmount = lensAmount;
        GlassConfig.chromaticAberration = aberration;
        GlassConfig.surfaceOpacity = surfaceOpacity;
        GlassConfig.save();
    }
}
