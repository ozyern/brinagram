package org.telegram.ui.Components.glass;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LiteMode;

/**
 * Settings of the liquid glass material (Settings → Brinagram → Liquid Glass), and the figures every
 * glass surface draws with. Ported from Exhale (GPL-3.0): AppGlassConfig, GlassEffect and
 * ExhaleGlassTokens; the defaults, ranges and curves are Exhale's.
 *
 * <p>Whether there is any glass at all is still {@link LiteMode#FLAG_LIQUID_GLASS}. Surfaces compare
 * {@link #version} to notice a change while they are on screen.
 */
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

    /** 0 clear .. 1 tinted: moves every surface along {@link Curve}. */
    public static float intensity = DEFAULT_INTENSITY;
    public static float vibrancy = DEFAULT_VIBRANCY;
    public static float blurRadius = DEFAULT_BLUR;
    public static float menuResolution = DEFAULT_MENU_RESOLUTION;
    public static float lensHeight = DEFAULT_LENS_HEIGHT;
    public static float lensAmount = DEFAULT_LENS_AMOUNT;
    public static boolean chromaticAberration;
    public static boolean depthEffect;
    public static int style = STYLE_LIQUID;
    /** Colors: 0 follows the theme. */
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

    /** Grows with every change. */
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
    }

    /** Applies the current field values to surfaces on screen, without storing them. */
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
            .apply();
    }

    // ---- which surfaces are glass ----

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

    /** Menus drawn as droplets of glass; otherwise they keep the plain panel. */
    public static boolean menuGlass() {
        return menus() && shaders();
    }

    public static boolean dialogGlass() {
        return dialogs() && shaders();
    }

    /** RuntimeShader (the lens) needs Android 13. */
    public static boolean shaders() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
    }

    // ---- the intensity curve ----

    public static final class Curve {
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
                curve.blurScale = u;
                curve.tintScale = mix(0.35f, 1f, u);
                curve.refractionScale = mix(1.25f, 1f, u);
                curve.rimScale = mix(1.15f, 1f, u);
                curve.tintDepth = 0f;
            } else {
                final float v = (t - DEFAULT_INTENSITY) / (1f - DEFAULT_INTENSITY);
                curve.blurScale = 1f + 6f * v * v;
                curve.tintScale = mix(1f, 1.7f, v);
                curve.refractionScale = mix(1f, 0.85f, v);
                curve.rimScale = mix(1f, 0.95f, v);
                curve.tintDepth = 0.5f * v;
            }
        }
        return curve;
    }

    // ---- bars: the dock, headers, fields and buttons ----

    private static final float MAX_BLUR_DP = 30f;
    private static final float MAX_LENS_DP = 48f;
    private static final float MAX_TINT_ALPHA = 0.6f;
    private static final float TINTED_DARKEN = 0.45f;
    /** Turns the blur dial into dp of frost: 9dp at the default. */
    private static final float BAR_FROST = 4.5f;
    /** Share of the opacity dial the theme's own tint takes: a film, not a fill. */
    private static final float DEFAULT_TINT_SHARE = 0.4f;
    private static final float EDGE_HIGHLIGHT_ALPHA = 0.55f;
    private static final float RIM_GAIN = 1.5f;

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
        return AndroidUtilities.dpf2(lensAmount * MAX_LENS_DP * curve().refractionScale);
    }

    /** The lens dials relative to their defaults, for surfaces with a lens of their own. */
    public static float lensHeightRatio() {
        return lensHeight / DEFAULT_LENS_HEIGHT;
    }

    public static float lensAmountRatio() {
        return lensAmount / DEFAULT_LENS_AMOUNT * curve().refractionScale;
    }

    public static float rimRatio() {
        return highlightOpacity / DEFAULT_HIGHLIGHT_OPACITY * curve().rimScale;
    }

    public static int defaultSurfaceTint(boolean dark) {
        return dark ? 0xFF171717 : 0xFFFBFBFB;
    }

    /** The film over a bar's glass. */
    public static int barTint(boolean dark) {
        final Curve c = curve();
        int color = surfaceTint != 0 ? surfaceTint : defaultSurfaceTint(dark);
        final float share = surfaceTint != 0 ? 1f : DEFAULT_TINT_SHARE;
        final float alpha = clamp(surfaceOpacity * share * c.tintScale, 0f, MAX_TINT_ALPHA);
        if (c.tintDepth > 0f) {
            final int behind = ColorUtils.blendARGB(dark ? 0xFF171717 : 0xFFF5F5F7, 0xFF000000, TINTED_DARKEN);
            color = ColorUtils.blendARGB(color | 0xFF000000, behind, c.tintDepth);
        }
        return ColorUtils.setAlphaComponent(color, Math.round(alpha * 255f));
    }

    /** The lit edge of a bar, opacity included. */
    public static int barRim(boolean dark) {
        final float alpha = clamp((dark ? 0.30f : 0.40f) * highlightOpacity / EDGE_HIGHLIGHT_ALPHA * curve().rimScale * RIM_GAIN, 0f, 1f);
        return ColorUtils.setAlphaComponent(rimColor(), Math.round(alpha * 255f));
    }

    public static int rimColor() {
        return highlightColor != 0 ? highlightColor : 0xFFFFFFFF;
    }

    /** The dock's selection pill at rest. */
    public static int puckFill(boolean dark) {
        if (puckColor != 0) {
            return ColorUtils.setAlphaComponent(puckColor, Math.round(clamp(puckOpacity, 0f, 1f) * 255f));
        }
        final float alpha = clamp(0.1f * puckOpacity / DEFAULT_PUCK_OPACITY, 0f, 1f);
        return ColorUtils.setAlphaComponent(dark ? 0xFFFFFFFF : 0xFF000000, Math.round(alpha * 255f));
    }

    /** Labels and icons on glass: {@code themed}, unless adaptive contrast is off. */
    public static int content(int themed, boolean dark) {
        if (adaptiveContrast) {
            return themed;
        }
        return textColor != 0 ? textColor : (dark ? 0xFFFFFFFF : 0xFF1A1A1A);
    }

    // ---- pop-ups: menus and dialogs ----

    /** What the droplet shader draws a pop-up with. */
    public static final class PanelOptics {
        public float blurDp, saturation, lensHeightDp, lensAmountDp, dispersion;
        public float rimAlpha, innerShade, legibility, shade, shadowAlpha, glow;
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
        o.innerShade = 0.10f;
        o.legibility = 0.34f;
        o.shade = Math.min(0.16f * surfaceOpacity / DEFAULT_SURFACE_OPACITY * c.tintScale, MAX_TINT_ALPHA);
        o.shadowAlpha = 0.28f;
        o.glow = dark ? 0.7f : 0f;
        o.depth = depthEffect;
        if (dialog) {
            o.blurDp = Math.min(o.blurDp * 2.2f, 66f);
            o.saturation = 1f;
            o.rimAlpha *= 0.8f;
            o.shade = Math.min(o.shade + 0.06f, 0.92f);
            o.shadowAlpha = 0f;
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
