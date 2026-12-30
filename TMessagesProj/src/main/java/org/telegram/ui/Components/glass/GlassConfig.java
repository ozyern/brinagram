package org.telegram.ui.Components.glass;

import java.util.Map;
import java.util.LinkedHashMap;
import org.telegram.messenger.SettingsBackup;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LiteMode;

public final class GlassConfig {

    private GlassConfig() {}

    public static final int STYLE_LIQUID = 0;
    public static final int STYLE_BLUR = 1;
    public static final int STYLE_TRANSPARENT = 2;

    public static final float DEFAULT_INTENSITY = 0.35f;
    public static final float DEFAULT_VIBRANCY = 2f;
    public static final float DEFAULT_BLUR = 2f;
    public static final float DEFAULT_MENU_RESOLUTION = 1f;
    public static final float DEFAULT_LENS_HEIGHT = 0.60f;
    public static final float DEFAULT_LENS_AMOUNT = 0.69f;
    public static final float DEFAULT_SURFACE_OPACITY = 0.28f;
    public static final float DEFAULT_PUCK_OPACITY = 0.8f;
    public static final float DEFAULT_HIGHLIGHT_OPACITY = 0.33f;

    public static float intensity = DEFAULT_INTENSITY;
    public static float vibrancy = DEFAULT_VIBRANCY;
    public static float blurRadius = DEFAULT_BLUR;
    public static float menuResolution = DEFAULT_MENU_RESOLUTION;
    public static float lensHeight = DEFAULT_LENS_HEIGHT;
    public static float lensAmount = DEFAULT_LENS_AMOUNT;
    public static boolean chromaticAberration;
    public static boolean depthEffect;
    public static int style = STYLE_LIQUID;
    public static int surfaceTint;
    public static float surfaceOpacity = DEFAULT_SURFACE_OPACITY;
    public static int puckColor;
    public static float puckOpacity = DEFAULT_PUCK_OPACITY;
    public static int highlightColor;
    public static float highlightOpacity = DEFAULT_HIGHLIGHT_OPACITY;
    public static boolean adaptiveContrast = true;
    public static int textColor;
    public static boolean dockEnabled = true;
    public static boolean menusEnabled = true;
    public static boolean dialogsEnabled = true;
    public static boolean barsEnabled = true;
    public static boolean reducedTransparency;
    public static boolean highContrast;
    public static boolean refraction = true;
    public static boolean glare = true;

    public static int version;

    static {
        load();
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("brinaglass", Context.MODE_PRIVATE);
    }

    private static void load() {
        if (ApplicationLoader.applicationContext == null) {
            return;
        }
        final SharedPreferences p = prefs();
        intensity = p.getFloat("intensity", intensity);
        vibrancy = p.getFloat("vibrancy", vibrancy);
        blurRadius = p.getFloat("blurRadius", blurRadius);
        menuResolution = p.getFloat("menuResolution", menuResolution);
        lensHeight = p.getFloat("lensHeight", lensHeight);
        lensAmount = p.getFloat("lensAmount", lensAmount);
        chromaticAberration = p.getBoolean("chromaticAberration", chromaticAberration);
        depthEffect = p.getBoolean("depthEffect", depthEffect);
        style = p.getInt("style", style);
        surfaceTint = p.getInt("surfaceTint", surfaceTint);
        surfaceOpacity = p.getFloat("surfaceOpacity", surfaceOpacity);
        puckColor = p.getInt("puckColor", puckColor);
        puckOpacity = p.getFloat("puckOpacity", puckOpacity);
        highlightColor = p.getInt("highlightColor", highlightColor);
        highlightOpacity = p.getFloat("highlightOpacity", highlightOpacity);
        adaptiveContrast = p.getBoolean("adaptiveContrast", adaptiveContrast);
        textColor = p.getInt("textColor", textColor);
        dockEnabled = p.getBoolean("dockEnabled", dockEnabled);
        menusEnabled = p.getBoolean("menusEnabled", menusEnabled);
        dialogsEnabled = p.getBoolean("dialogsEnabled", dialogsEnabled);
        barsEnabled = p.getBoolean("barsEnabled", barsEnabled);
        reducedTransparency = p.getBoolean("reducedTransparency", reducedTransparency);
        highContrast = p.getBoolean("highContrast", highContrast);
        refraction = p.getBoolean("refraction", refraction);
        glare = p.getBoolean("glare", glare);
    }

    public static void touch() {
        version++;
    }

    public static void save() {
        version++;
        prefs().edit()
            .putFloat("intensity", intensity)
            .putFloat("vibrancy", vibrancy)
            .putFloat("blurRadius", blurRadius)
            .putFloat("menuResolution", menuResolution)
            .putFloat("lensHeight", lensHeight)
            .putFloat("lensAmount", lensAmount)
            .putBoolean("chromaticAberration", chromaticAberration)
            .putBoolean("depthEffect", depthEffect)
            .putInt("style", style)
            .putInt("surfaceTint", surfaceTint)
            .putFloat("surfaceOpacity", surfaceOpacity)
            .putInt("puckColor", puckColor)
            .putFloat("puckOpacity", puckOpacity)
            .putInt("highlightColor", highlightColor)
            .putFloat("highlightOpacity", highlightOpacity)
            .putBoolean("adaptiveContrast", adaptiveContrast)
            .putInt("textColor", textColor)
            .putBoolean("dockEnabled", dockEnabled)
            .putBoolean("menusEnabled", menusEnabled)
            .putBoolean("dialogsEnabled", dialogsEnabled)
            .putBoolean("barsEnabled", barsEnabled)
            .putBoolean("reducedTransparency", reducedTransparency)
            .putBoolean("highContrast", highContrast)
            .putBoolean("refraction", refraction)
            .putBoolean("glare", glare)
            .apply();
    }

    public static Map<String, Object> snapshot() {
        final Map<String, Object> values = new LinkedHashMap<>();
        values.put("intensity", intensity);
        values.put("vibrancy", vibrancy);
        values.put("blurRadius", blurRadius);
        values.put("menuResolution", menuResolution);
        values.put("lensHeight", lensHeight);
        values.put("lensAmount", lensAmount);
        values.put("chromaticAberration", chromaticAberration);
        values.put("depthEffect", depthEffect);
        values.put("style", style);
        values.put("surfaceTint", surfaceTint);
        values.put("surfaceOpacity", surfaceOpacity);
        values.put("puckColor", puckColor);
        values.put("puckOpacity", puckOpacity);
        values.put("highlightColor", highlightColor);
        values.put("highlightOpacity", highlightOpacity);
        values.put("adaptiveContrast", adaptiveContrast);
        values.put("textColor", textColor);
        values.put("dockEnabled", dockEnabled);
        values.put("menusEnabled", menusEnabled);
        values.put("dialogsEnabled", dialogsEnabled);
        values.put("barsEnabled", barsEnabled);
        values.put("reducedTransparency", reducedTransparency);
        values.put("highContrast", highContrast);
        values.put("refraction", refraction);
        values.put("glare", glare);
        return values;
    }

    public static void restore(Map<String, ?> source) {
        SettingsBackup.restore(source, snapshot(), prefs().edit());
        load();
        version++;
    }

    public static boolean enabled() {
        return LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
    }

    public static boolean dock() {
        return enabled() && dockEnabled;
    }

    public static boolean menus() {
        return enabled() && menusEnabled;
    }

    public static boolean dialogs() {
        return enabled() && dialogsEnabled;
    }

    public static boolean menuGlass() {
        return menus() && shaders();
    }

    public static boolean dialogGlass() {
        return dialogs() && shaders();
    }

    /** RuntimeShader requires API 33. */
    public static boolean shaders() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
    }

    public static final class Curve {
        public float legibility;
        public float blurScale, tintScale, refractionScale, rimScale, tintDepth;
    }

    private static final Curve curve = new Curve();
    private static float curveFor = Float.NaN;

    public static Curve curve() {
        if (curveFor != intensity) {
            curveFor = intensity;
            final float t = clamp(intensity, 0f, 1f);
            if (t <= DEFAULT_INTENSITY) {
                final float u = t / DEFAULT_INTENSITY;
                curve.legibility = mix(0.56f, 0.7f, u);
                curve.blurScale = u;
                curve.tintScale = mix(0.35f, 1f, u);
                curve.refractionScale = mix(1.25f, 1f, u);
                curve.rimScale = mix(1.15f, 1f, u);
                curve.tintDepth = 0f;
            } else {
                final float v = (t - DEFAULT_INTENSITY) / (1f - DEFAULT_INTENSITY);
                curve.legibility = mix(0.7f, 0.78f, v);
                curve.blurScale = 1f + 6f * v * v;
                curve.tintScale = mix(1f, 1.7f, v);
                curve.refractionScale = mix(1f, 0.85f, v);
                curve.rimScale = mix(1f, 0.95f, v);
                curve.tintDepth = 0.5f * v;
            }
        }
        return curve;
    }

    /** Slider position: 0 is clear, the middle is the default, 1 is frosted. */
    public static float clarity() {
        final float t = clamp(intensity, 0f, 1f);
        return t <= DEFAULT_INTENSITY ? t / DEFAULT_INTENSITY * 0.5f : 0.5f + (t - DEFAULT_INTENSITY) / (1f - DEFAULT_INTENSITY) * 0.5f;
    }

    public static void setClarity(float position) {
        final float t = clamp(position, 0f, 1f);
        intensity = t <= 0.5f ? t * 2f * DEFAULT_INTENSITY : mix(DEFAULT_INTENSITY, 1f, t * 2f - 1f);
    }

    private static final float MAX_BLUR_DP = 30f;
    private static final float MAX_LENS_DP = 48f;
    private static final float MAX_TINT_ALPHA = 0.6f;
    private static final float TINTED_DARKEN = 0.45f;
    private static final float BAR_FROST = 4.5f;
    private static final float DEFAULT_TINT_SHARE = 0.4f;
    private static final float EDGE_HIGHLIGHT_ALPHA = 0.55f;
    private static final float RIM_GAIN = 1.5f;
    private static final float SOFT_GLARE = 0.3f;

    public static float frostDp() {
        return Math.min(blurRadius * BAR_FROST * curve().blurScale, MAX_BLUR_DP);
    }

    public static float saturation() {
        return 1f + 0.5f * clamp(vibrancy, 0f, 2f);
    }

    public static float lensHeightPx() {
        return AndroidUtilities.dpf2(lensHeight * MAX_LENS_DP);
    }

    public static float lensAmountPx() {
        return refraction ? AndroidUtilities.dpf2(lensAmount * MAX_LENS_DP * curve().refractionScale) : 0f;
    }

    public static float lensHeightRatio() {
        return lensHeight / DEFAULT_LENS_HEIGHT;
    }

    public static float lensAmountRatio() {
        return refraction ? lensAmount / DEFAULT_LENS_AMOUNT * curve().refractionScale : 0f;
    }

    public static float rimRatio() {
        return highlightOpacity / DEFAULT_HIGHLIGHT_OPACITY * curve().rimScale * (glare ? 1f : SOFT_GLARE);
    }

    public static int defaultSurfaceTint(boolean dark) {
        return dark ? SmokedGlass.FILM : 0xFFFBFBFB;
    }

    public static int barTint(boolean dark) {
        if (dark && surfaceTint == 0) {
            return smoke(SmokedGlass.BAR_ALPHA);
        }
        final Curve c = curve();
        int color = surfaceTint != 0 ? surfaceTint : defaultSurfaceTint(dark);
        final float share = surfaceTint != 0 ? 1f : DEFAULT_TINT_SHARE;
        final float alpha = Math.max(leastTintAlpha(), clamp(surfaceOpacity * share * c.tintScale, 0f, MAX_TINT_ALPHA));
        if (c.tintDepth > 0f) {
            final int behind = ColorUtils.blendARGB(dark ? 0xFF171717 : 0xFFF5F5F7, 0xFF000000, TINTED_DARKEN);
            color = ColorUtils.blendARGB(color | 0xFF000000, behind, c.tintDepth);
        }
        return ColorUtils.setAlphaComponent(color, Math.round(alpha * 255f));
    }

    private static float smokeAlpha(float share) {
        final float strength = 0.55f + 0.45f * curve().tintScale;
        return Math.max(leastTintAlpha(), clamp(share * strength * surfaceOpacity / DEFAULT_SURFACE_OPACITY, 0f, 0.94f));
    }

    private static int smoke(float share) {
        final int color = ColorUtils.blendARGB(SmokedGlass.FILM, 0xFF000000, TINTED_DARKEN * curve().tintDepth);
        return ColorUtils.setAlphaComponent(color, Math.round(smokeAlpha(share) * 255f));
    }

    private static final float CALM_FROST = 16f;

    /** Extra blur for the bars that float over the chat list, in dp. */
    public static float calmFrostDp() {
        return Math.min(CALM_FROST * curve().blurScale, MAX_BLUR_DP);
    }

    /** Least film for bars that float over photos and avatars. */
    public static final float DENSE_FILM = 0.88f;

    public static int calmTint(boolean dark) {
        if (dark && surfaceTint == 0) {
            return smoke(SmokedGlass.CALM_ALPHA);
        }
        final int color = surfaceTint != 0 ? surfaceTint : 0xFFF6F6F8;
        final float strength = 0.55f + 0.45f * curve().tintScale;
        final float alpha = Math.max(leastTintAlpha(), clamp((dark ? 0.68f : 0.66f) * strength * surfaceOpacity / DEFAULT_SURFACE_OPACITY, 0f, 0.94f));
        return ColorUtils.setAlphaComponent(color, Math.round(alpha * 255f));
    }

    public static int lensFill(boolean dark) {
        if (puckColor != 0) {
            return puckFill(dark);
        }
        final float alpha = clamp((dark ? 0.12f : 0.94f) * puckOpacity / DEFAULT_PUCK_OPACITY, 0f, 1f);
        return ColorUtils.setAlphaComponent(0xFFFFFFFF, Math.round(alpha * 255f));
    }

    public static boolean nearlySolid() {
        return reducedTransparency || highContrast;
    }

    private static float leastTintAlpha() {
        return reducedTransparency ? 0.94f : highContrast ? 0.8f : 0f;
    }

    public static int barRim(boolean dark) {
        if (highContrast) {
            return dark ? 0xCCFFFFFF : 0x99000000;
        }
        final float alpha = clamp((dark ? 0.15f : 0.40f) * highlightOpacity / EDGE_HIGHLIGHT_ALPHA * curve().rimScale * RIM_GAIN * (glare ? 1f : SOFT_GLARE), 0f, 1f);
        return ColorUtils.setAlphaComponent(rimColor(), Math.round(alpha * 255f));
    }

    public static int rimColor() {
        return highlightColor != 0 ? highlightColor : 0xFFFFFFFF;
    }

    public static int puckFill(boolean dark) {
        if (puckColor != 0) {
            return ColorUtils.setAlphaComponent(puckColor, Math.round(clamp(puckOpacity, 0f, 1f) * 255f));
        }
        final float alpha = clamp(0.1f * puckOpacity / DEFAULT_PUCK_OPACITY, 0f, 1f);
        return ColorUtils.setAlphaComponent(dark ? 0xFFFFFFFF : 0xFF000000, Math.round(alpha * 255f));
    }

    public static int content(int themed, boolean dark) {
        if (adaptiveContrast) {
            return themed;
        }
        return textColor != 0 ? textColor : (dark ? 0xFFFFFFFF : 0xFF1A1A1A);
    }

    public static final class PanelOptics {
        public float blurDp, saturation, lensHeightDp, lensAmountDp, dispersion;
        public float rimAlpha, rimFloor, innerShade, legibility, shade, shadowAlpha, glow;
        public boolean depth;
    }

    public static PanelOptics panelOptics(boolean dark, boolean dialog) {
        final PanelOptics o = new PanelOptics();
        final Curve c = curve();
        o.blurDp = clamp(15f * blurRadius / DEFAULT_BLUR * c.blurScale, 6f, MAX_BLUR_DP);
        o.saturation = 1f + 0.3f * vibrancy / 2f;
        if (style == STYLE_LIQUID) {
            o.lensHeightDp = 14f * lensHeightRatio();
            o.lensAmountDp = 28f * lensAmountRatio();
        }
        o.dispersion = chromaticAberration ? 0.18f : 0.06f;
        o.rimAlpha = clamp(0.42f * rimRatio(), 0f, 1f);
        if (dark) {
            o.rimAlpha *= 0.52f;
        }
        o.rimFloor = dark ? 0.2f : 0.05f;
        o.innerShade = dark ? 0.06f : 0.02f;
        o.legibility = Math.max(0f, c.legibility - 0.14f);
        o.shade = Math.min(0.16f * surfaceOpacity / DEFAULT_SURFACE_OPACITY * c.tintScale, MAX_TINT_ALPHA);
        if (dark) {
            o.shade = smokeAlpha(SmokedGlass.MENU_ALPHA);
        }
        o.shadowAlpha = 0.28f;
        o.glow = dark && glare ? 0.7f : 0f;
        o.depth = depthEffect;
        if (dialog) {
            o.blurDp = Math.min(o.blurDp * 2.2f, 66f);
            o.saturation = 1f;
            o.rimAlpha *= 0.8f;
            o.shade = Math.min(o.shade + 0.06f, 0.92f);
            o.shadowAlpha = 0f;
        }
        o.shade = Math.max(o.shade, leastTintAlpha());
        if (highContrast) {
            o.rimAlpha = 1f;
            o.rimFloor = 0.7f;
            o.legibility = Math.max(o.legibility, 0.6f);
        }
        return o;
    }

    static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
