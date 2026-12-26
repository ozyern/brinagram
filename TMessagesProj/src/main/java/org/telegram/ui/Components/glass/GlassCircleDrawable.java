package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.ui.ActionBar.Theme;

/**
 * A disc of glass for round bar controls (back button, toolbar icons): the film and lit edge of the
 * bars, from the glass settings, and a soft drop shadow. Can also act as a pressed-state background via {@link #setPressLight}.
 */
public class GlassCircleDrawable extends Drawable {

    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim rim = new GlassRim();
    private final android.graphics.RectF disc = new android.graphics.RectF();
    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pressLight;
    private int alpha = 255;
    private boolean pressedFromState;

    public GlassCircleDrawable(Theme.ResourcesProvider resourcesProvider) {
        this.resourcesProvider = resourcesProvider;
        shadow.setColor(0);
    }

    private Boolean darkGlass;
    private int fixedDiameter;

    /** Draws a disc of this size centered in the bounds instead of filling them. */
    public GlassCircleDrawable setFixedDiameter(int px) {
        fixedDiameter = px;
        invalidateSelf();
        return this;
    }

    private boolean bare;

    /** Draws only the press light, for icons grouped on a capsule that is already the glass. */
    public void setBare(boolean value) {
        if (bare != value) {
            bare = value;
            invalidateSelf();
        }
    }

    /** Overrides the theme: dark glass (for light glyphs) or light glass (for dark glyphs). */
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

        shadow.setShadowLayer(dp(6), 0, dp(1.5f), Theme.multAlpha(0x33000000, a));
        canvas.drawCircle(cx, cy, r - dpf2(0.5f), shadow);

        // nothing blurred lies behind: the film of the bars, a little lifted so the disc still reads
        fill.setColor(Theme.multAlpha(0xFFFFFFFF, (dark ? 0.10f : 0.80f) * a));
        canvas.drawCircle(cx, cy, r, fill);
        fill.setColor(Theme.multAlpha(GlassConfig.barTint(dark), a));
        canvas.drawCircle(cx, cy, r, fill);

        final float press = Math.max(pressLight, pressedFromState ? 0.14f : 0f);
        if (press > 0f) {
            light.setColor(Theme.multAlpha(dark ? 0xFFFFFFFF : 0xFF000000, (dark ? press : press * 0.5f) * a));
            canvas.drawCircle(cx, cy, r, light);
        }

        disc.set(cx - r, cy - r, cx + r, cy + r);
        rim.draw(canvas, disc, Theme.multAlpha(GlassConfig.barRim(dark), a), dpf2(0.8f) * 1.25f);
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
