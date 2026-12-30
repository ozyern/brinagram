package org.telegram.ui.Components.glass;

final class LensFilm {

    static final float DURATION = 1.7f;
    static final float SPEED = 1.2f;
    static final float SETTLED = 1.05f;
    static final float EXIT_AT = 1.15f;
    static final float DISPERSION = 22f;

    private static final float CONTENT_HALF_WIDTH = 0.82f;
    private static final float DOME_EXPONENT = 3.3f, DOME_HEIGHT = 0.9f;

    private static final Curve RADIUS = new Curve(0.05f, 0.1f, 0.12f, 0.29f, 0.21f, 0.415f, 0.42f, 0.478f, 0.75f, 0.526f, 1.17f, 0.54f);
    private static final Curve HEIGHT = new Curve(0.05f, 0f, 0.12f, 0.1f, 0.21f, 0.1507f, 0.45f, 0.1796f, 0.75f, 0.2432f, 1f, 0.245f, 1.25f, 0.235f, 1.6f, 0.12f);
    private static final Curve SQUARE = new Curve(0.28f, 0f, 0.45f, 1f);
    private static final Curve SETTLE = new Curve(0.21f, 0f, 0.6f, 0.7379f, 1f, 1f);

    float radius, height, exponent, crown, shoulder, fade;

    void at(float t) {
        final float settle = SETTLE.at(t);
        radius = RADIUS.at(t);
        height = HEIGHT.at(t) * DOME_HEIGHT;
        exponent = 2f + (DOME_EXPONENT - 2f) * SQUARE.at(t);
        crown = GlassConfig.mix(0.4597f, 0.1004f, settle);
        shoulder = GlassConfig.mix(0.7245f, 0.4008f, settle);
        fade = LogoMotion.smooth(0f, 0.2f, t);
    }

    static float viewHalf(float aspect) {
        return Math.max(1f, CONTENT_HALF_WIDTH / Math.max(aspect, 1e-3f));
    }

    static final class Curve {
        private final float[] t, v, m;

        Curve(float... keys) {
            final int n = keys.length / 2;
            t = new float[n];
            v = new float[n];
            m = new float[n];
            for (int i = 0; i < n; i++) {
                t[i] = keys[i * 2];
                v[i] = keys[i * 2 + 1];
            }
            final float[] secant = new float[Math.max(0, n - 1)];
            for (int i = 0; i < n - 1; i++) {
                secant[i] = (v[i + 1] - v[i]) / (t[i + 1] - t[i]);
            }
            for (int i = 1; i < n - 1; i++) {
                m[i] = (secant[i - 1] + secant[i]) / 2f;
            }
            for (int i = 0; i < n - 1; i++) {
                final float s = secant[i];
                if (s == 0f) {
                    m[i] = m[i + 1] = 0f;
                    continue;
                }
                final float a = Math.max(0f, m[i] / s), b = Math.max(0f, m[i + 1] / s);
                if (a == 0f) {
                    m[i] = 0f;
                }
                if (b == 0f) {
                    m[i + 1] = 0f;
                }
                final float len = (float) Math.hypot(a, b);
                if (len > 3f) {
                    m[i] = 3f * a * s / len;
                    m[i + 1] = 3f * b * s / len;
                }
            }
        }

        float at(float x) {
            final int n = t.length;
            if (x <= t[0]) {
                return v[0];
            }
            if (x >= t[n - 1]) {
                return v[n - 1];
            }
            int i = 0;
            while (x > t[i + 1]) {
                i++;
            }
            final float dt = t[i + 1] - t[i];
            final float u = (x - t[i]) / dt, u2 = u * u, u3 = u2 * u;
            return (2 * u3 - 3 * u2 + 1) * v[i] + (u3 - 2 * u2 + u) * dt * m[i]
                + (-2 * u3 + 3 * u2) * v[i + 1] + (u3 - u2) * dt * m[i + 1];
        }
    }
}
