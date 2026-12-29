package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.Interpolator;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

public final class SelectionLens {

    public static final Interpolator SPRING = t -> {
        if (t >= 1f) {
            return 1f;
        }
        return (float) (1.0 - Math.exp(-6.4 * t) * Math.cos(7.2 * t));
    };

    private static final float MOVE_DAMPING_RATIO = 0.74f;
    private static final float SWELL_STIFFNESS = 250f;
    private static final float SWELL_DAMPING = 2f * 0.6f * (float) Math.sqrt(SWELL_STIFFNESS);
    private static final float FLATTEN = 0.75f;
    private static final float EDGE_DP = 10f, BEND_DP = 12f;

    private final View host;

    private float stiffness = 340f;
    private float damping = 2f * MOVE_DAMPING_RATIO * (float) Math.sqrt(stiffness);

    private float swellWidth = 0.18f;
    private float swellHeight = 0.6f;
    private float stretchWidth = 0.85f;
    private float clearing = 0.7f;
    private float refraction = 1.1f;
    private float tugDp = 4f;
    private float speedForFullSwell = dp(700);

    private boolean initialized;
    private float x, vx, width, vw;
    private float targetX, targetWidth, centerY, restHeight;
    private float swell, vSwell;
    private float stretch, vStretch;
    private float visibility = 1f;
    private float targetVisibility = 1f;
    private boolean pressed;
    private boolean settled = true;
    private long lastNanos;

    private final RectF rect = new RectF();
    private final Path path = new Path();
    private float radius;

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassDrop drop = new GlassDrop();
    private final GlassRim rim = new GlassRim();
    private boolean bent;

    public interface Content {
        void draw(Canvas canvas);
    }

    public SelectionLens(@NonNull View host) {
        this.host = host;
    }

    public SelectionLens setSwell(float widthFraction, float heightFraction) {
        swellWidth = widthFraction;
        swellHeight = heightFraction;
        return this;
    }

    public SelectionLens setStretch(float widthFraction) {
        stretchWidth = widthFraction;
        return this;
    }

    public SelectionLens setClearing(float fraction) {
        clearing = fraction;
        return this;
    }

    public SelectionLens setStiffness(float value) {
        stiffness = value;
        damping = 2f * MOVE_DAMPING_RATIO * (float) Math.sqrt(value);
        return this;
    }

    public SelectionLens setRefraction(float magnification) {
        refraction = magnification;
        return this;
    }

    public SelectionLens setTugDp(float value) {
        tugDp = value;
        return this;
    }

    public void setTarget(float left, float top, float right, float bottom, boolean glue) {
        targetX = (left + right) / 2f;
        targetWidth = right - left;
        centerY = (top + bottom) / 2f;
        restHeight = bottom - top;
        if (!initialized || visibility <= 0.01f || (glue && settled)) {
            snap();
        } else if (Math.abs(targetX - x) > 0.5f || Math.abs(targetWidth - width) > 0.5f) {
            settled = false;
        }
    }

    public void snap() {
        initialized = true;
        x = targetX;
        width = targetWidth;
        vx = vw = 0f;
    }

    public void setPressed(boolean value) {
        if (pressed != value) {
            pressed = value;
            settled = false;
            host.invalidate();
        }
    }

    public void setVisible(boolean visible, boolean animated) {
        targetVisibility = visible ? 1f : 0f;
        if (!animated) {
            visibility = targetVisibility;
        }
        settled = false;
        host.invalidate();
    }

    public boolean isVisible() {
        return visibility > 0.01f;
    }

    public RectF getRect() {
        return rect;
    }

    public float getTugX() {
        if (speedForFullSwell <= 0f) {
            return 0f;
        }
        final float fraction = Math.max(-1f, Math.min(1f, vx / speedForFullSwell));
        return dp(tugDp) * fraction;
    }

    /** Advances the spring to now. Call once per drawn frame. */
    public void step() {
        final long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0f : (now - lastNanos) / 1e9f;
        lastNanos = now;
        if (dt > 1f / 30f) {
            dt = 1f / 30f;
        }
        if (!settled && dt > 0f) {
            final float h = dt / 2f;
            for (int i = 0; i < 2; i++) {
                vx += (stiffness * (targetX - x) - damping * vx) * h;
                x += vx * h;
                vw += (stiffness * (targetWidth - width) - damping * vw) * h;
                width += vw * h;
                final float speed = Math.min(1f, Math.abs(vx) / speedForFullSwell);
                final float swellTarget = pressed ? 1f : speed;
                vSwell += (SWELL_STIFFNESS * (swellTarget - swell) - SWELL_DAMPING * vSwell) * h;
                swell += vSwell * h;
                vStretch += (SWELL_STIFFNESS * (speed - stretch) - SWELL_DAMPING * vStretch) * h;
                stretch += vStretch * h;
            }
            final float rate = dt / 0.12f;
            if (visibility < targetVisibility) {
                visibility = Math.min(targetVisibility, visibility + rate);
            } else if (visibility > targetVisibility) {
                visibility = Math.max(targetVisibility, visibility - rate);
            }
            if (Math.abs(targetX - x) < 0.5f && Math.abs(vx) < 4f
                && Math.abs(targetWidth - width) < 0.5f && Math.abs(vw) < 4f
                && !pressed && Math.abs(swell) < 0.003f && Math.abs(vSwell) < 0.01f
                && Math.abs(stretch) < 0.003f && Math.abs(vStretch) < 0.01f
                && visibility == targetVisibility) {
                settled = true;
                x = targetX;
                width = targetWidth;
                vx = vw = swell = vSwell = stretch = vStretch = 0f;
            }
        }
        final float s = Math.max(0f, swell);
        final float st = Math.max(0f, stretch);
        final float w = width * (1f + swellWidth * s + stretchWidth * st);
        final float h = restHeight * (1f + swellHeight * s * (1f - FLATTEN * Math.min(1f, st)));
        rect.set(x - w / 2f, centerY - h / 2f, x + w / 2f, centerY + h / 2f);
        radius = Math.min(w, h) / 2f;
        path.rewind();
        path.addRoundRect(rect, radius, radius, Path.Direction.CW);
        if (!settled) {
            host.invalidate();
        }
    }

    public void drawBody(Canvas canvas, int color, boolean dark) {
        if (visibility <= 0f || rect.isEmpty()) {
            return;
        }
        final float s = Math.max(0f, Math.min(1f, swell));
        bodyPaint.setShader(null);
        bodyPaint.setColor(Theme.multAlpha(color, visibility * (1f - clearing * s)));
        canvas.drawRoundRect(rect, radius, radius, bodyPaint);
        if (s > 0.01f && clearing > 0f) {
            bodyPaint.setColor(Theme.multAlpha(0xFF000000, (dark ? 0.16f : 0.04f) * s * visibility));
            canvas.drawRoundRect(rect, radius, radius, bodyPaint);
        }
    }

    public void drawRefracted(Canvas canvas, Content content) {
        bent = false;
        final float s = Math.max(0f, Math.min(1f, swell));
        if (s <= 0.01f || visibility <= 0f || rect.isEmpty()) {
            content.draw(canvas);
            return;
        }
        canvas.save();
        GlassMetrics.clipOut(canvas, path);
        content.draw(canvas);
        canvas.restore();

        final float magnify = 1f + (refraction - 1f) * s;
        final int film = Theme.multAlpha(0xFFFFFFFF, 0.05f * s);
        bent = drop.drawLens(canvas, rect, s, visibility, dp(EDGE_DP), dp(BEND_DP), film, () -> {
            final Canvas c = drop.canvas();
            c.scale(magnify, magnify, rect.centerX(), rect.centerY());
            content.draw(c);
        });
        if (!bent || visibility < 1f) {
            canvas.save();
            canvas.clipPath(path);
            if (bent) {
                canvas.saveLayerAlpha(rect.left, rect.top, rect.right, rect.bottom, Math.round(255 * (1f - visibility)));
            }
            canvas.scale(magnify, magnify, rect.centerX(), rect.centerY());
            content.draw(canvas);
            if (bent) {
                canvas.restore();
            }
            canvas.restore();
        }
    }

    public void drawGlass(Canvas canvas, boolean dark) {
        final float amount = Math.max(0f, Math.min(1f, swell)) * visibility;
        if (amount <= 0.01f || rect.isEmpty()) {
            return;
        }
        canvas.save();
        GlassMetrics.clipOut(canvas, path);
        shadowPaint.setColor(Theme.multAlpha(0xFF000000, 0.04f * amount));
        shadowPaint.setShadowLayer(dp(12), 0, dp(3), Theme.multAlpha(0xFF000000, 0.12f * amount));
        canvas.drawRoundRect(rect, radius, radius, shadowPaint);
        canvas.restore();
        if (!bent) {
            rim.draw(canvas, rect, Theme.multAlpha(GlassConfig.rimColor(), 0.6f * Math.min(1f, GlassConfig.rimRatio()) * amount), AndroidUtilities.dpf2(0.75f));
        }
    }
}
