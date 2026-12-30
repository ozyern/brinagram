package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

public class GlassCircleDrawable extends Drawable {

    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassFrame frame = new GlassFrame();
    private final android.graphics.RectF disc = new android.graphics.RectF();
    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pressLight;
    private int alpha = 255;
    private boolean pressedFromState;

    public GlassCircleDrawable(Theme.ResourcesProvider resourcesProvider) {
        this.resourcesProvider = resourcesProvider;
    }

    private Boolean darkGlass;
    private int fixedDiameter;

    public GlassCircleDrawable setFixedDiameter(int px) {
        fixedDiameter = px;
        invalidateSelf();
        return this;
    }

    private static final float RAISED_BLUR_DP = 3.5f;
    private static final int RAISED_SHADOW_LIGHT = 0x2E000000;
    private static final int RAISED_SHADOW_DARK = 0x66000000;

    private boolean raised;

    /** Keeps the disc apart from bright or dark rows that pass behind it. */
    public GlassCircleDrawable setRaised(boolean value) {
        raised = value;
        invalidateSelf();
        return this;
    }

    private boolean bare;

    public void setBare(boolean value) {
        if (bare != value) {
            bare = value;
            invalidateSelf();
        }
    }

    public void setDarkGlass(boolean darkGlass) {
        this.darkGlass = darkGlass;
        invalidateSelf();
    }

    public void setPressLight(float pressLight) {
        if (this.pressLight != pressLight) {
            this.pressLight = pressLight;
            invalidateSelf();
        }
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        boolean pressed = false;
        for (int s : state) {
            if (s == android.R.attr.state_pressed) {
                pressed = true;
                break;
            }
        }
        if (pressed != pressedFromState) {
            pressedFromState = pressed;
            invalidateSelf();
            return true;
        }
        return false;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        final boolean dark = darkGlass != null ? darkGlass : GlassTabView.isGlassDark(resourcesProvider);
        final float cx = b.exactCenterX(), cy = b.exactCenterY();
        final float r = fixedDiameter > 0 ? Math.min(fixedDiameter, Math.min(b.width(), b.height())) / 2f : Math.min(b.width(), b.height()) / 2f;
        final float a = alpha / 255f;

        if (bare) {
            final float bareLight = Math.max(pressLight, pressedFromState ? 0.14f : 0f);
            if (bareLight > 0f) {
                light.setColor(Theme.multAlpha(dark ? 0xFFFFFFFF : 0xFF000000, (dark ? bareLight : bareLight * 0.5f) * a));
                canvas.drawCircle(cx, cy, r, light);
            }
            return;
        }

        int tint = GlassConfig.barTint(dark);
        if (raised) {
            disc.set(cx - r, cy - r, cx + r, cy + r);
            SoftShadow.draw(canvas, disc, r, dpf2(RAISED_BLUR_DP), 0f, dpf2(1f), Theme.multAlpha(dark ? RAISED_SHADOW_DARK : RAISED_SHADOW_LIGHT, a));
            if (dark) {
                tint = ColorUtils.setAlphaComponent(tint, Math.max(Color.alpha(tint), Math.round(255 * GlassConfig.DENSE_FILM)));
            }
        }
        fill.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? 0.10f : raised ? 0.96f : 0.80f) * a));
        canvas.drawCircle(cx, cy, r, fill);
        fill.setColor(Theme.multAlpha(tint, a));
        canvas.drawCircle(cx, cy, r, fill);

        final float press = Math.max(pressLight, pressedFromState ? 0.14f : 0f);
        if (press > 0f) {
            light.setColor(Theme.multAlpha(dark ? 0xFFFFFFFF : 0xFF000000, (dark ? press : press * 0.5f) * a));
            canvas.drawCircle(cx, cy, r, light);
        }

        disc.set(cx - r, cy - r, cx + r, cy + r);
        frame.draw(canvas, disc, r, dark, a);
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
