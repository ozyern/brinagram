package org.telegram.ui.Components.glass;

import android.view.View;
import android.view.MotionEvent;
import android.os.SystemClock;
import android.os.Build;
import android.animation.ValueAnimator;
import android.animation.Animator;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;

/**
 * Popup panel: a faintly translucent charcoal (or, on light themes, near-white) gradient with a
 * thin lit rim, so whatever is behind the menu stays dimly visible through it.
 *
 * <p>It wraps the themed nine-patch, which keeps providing the soft shadow and the paddings that
 * popup positioning code relies on; only the shadow around the panel is drawn from it.
 */
public class GlassMenuDrawable extends Drawable {

    private final Drawable base;
    private final Rect padding = new Rect();
    private final RectF inner = new RectF();
    private final Path panelPath = new Path();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alpha = 255;
    private boolean dark = true;
    private boolean invisible;
    private float shaderTop = Float.NaN;
    private float shaderBottom = Float.NaN;

    public GlassMenuDrawable(@NonNull Drawable base) {
        this.base = base;
        base.getPadding(padding);
        rimPaint.setStyle(Paint.Style.STROKE);
    }

    /** Picks the dark or light panel to suit the color the popup was themed with. */
    public void setBaseColor(int color) {
        invisible = (color >>> 24) == 0;
        final boolean newDark = androidx.core.graphics.ColorUtils.calculateLuminance(color | 0xFF000000) < 0.5f;
        if (newDark != dark) {
            dark = newDark;
            shaderTop = Float.NaN;
        }
        invalidateSelf();
    }

    // ---- liquid glass ----

    private static final float CORNER_DP = 40f, DIALOG_CORNER_DP = 16f;
    private static final float DROPLET_RADIUS_DP = 22f, NECK_DP = 26f, BEAD_DP = 40f;
    private static final float SWELL_BY = 0.06f, LAND_BY = 0.42f, SPREAD_FROM = 0.14f;

    private @Nullable View glassHost;
    private @Nullable GlassPane pane;
    private GlassPane.Shape shape;
    private boolean dialog;
    /** The menu's growth out of its droplet: 0 not there yet, 1 open. */
    private float progress = 1f;
    private float triggerX = Float.NaN, triggerY = Float.NaN;
    private boolean triggerKnown;
    private @Nullable ValueAnimator animator;
    private final RectF panel = new RectF();

    /** Makes this the liquid glass background of {@code host}, if the device and the settings allow it. */
    public void setGlassHost(@NonNull View host, boolean dialog) {
        if (Build.VERSION.SDK_INT >= 33 && (dialog ? GlassConfig.dialogGlass() : GlassConfig.menuGlass())) {
            glassHost = host;
            this.dialog = dialog;
            if (GlassConfig.style != GlassConfig.STYLE_TRANSPARENT) {
                pane = new GlassPane(host, dialog);
            }
        }
    }

    public boolean isGlass() {
        return glassHost != null && !invisible;
    }

    public float cornerRadius() {
        return isGlass() ? dp(dialog ? DIALOG_CORNER_DP : CORNER_DP) : dp(LiquidGlassStyle.MENU_RADIUS_DP);
    }

    private static float lastTouchX, lastTouchY;
    private static long lastTouchTime;

    /** A menu grows out of the touch that asked for it. */
    public static void noteTouch(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN || event.getActionMasked() == MotionEvent.ACTION_UP) {
            lastTouchX = event.getRawX();
            lastTouchY = event.getRawY();
            lastTouchTime = SystemClock.uptimeMillis();
        }
    }

    private void locateTrigger() {
        if (triggerKnown || glassHost == null) {
            return;
        }
        triggerKnown = true;
        if (SystemClock.uptimeMillis() - lastTouchTime < 3000) {
            final int[] at = new int[2];
            glassHost.getLocationOnScreen(at);
            triggerX = lastTouchX - at[0];
            triggerY = lastTouchY - at[1];
        } else {
            triggerX = inner.right - dp(36);
            triggerY = inner.top + dp(22);
        }
    }

    private static float ramp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private float growth() {
        return Math.max((progress - SPREAD_FROM) / (1f - SPREAD_FROM), 0f);
    }

    /** How far the rows have come in. */
    public float contentAlpha() {
        return isGlass() ? ramp((growth() - 0.30f) / 0.40f) : 1f;
    }

    /** The panel as it stands, between the droplet and its full size. */
    public RectF currentPanel() {
        return panel;
    }

    /** The panel's full size. */
    public RectF fullPanel() {
        return inner;
    }

    public float currentCorner() {
        return shape == null ? cornerRadius() : shape.corner;
    }

    private void updateShape() {
        if (shape == null) {
            shape = new GlassPane.Shape();
        }
        final GlassPane.Shape s = shape;
        final float corner = Math.min(cornerRadius(), Math.min(inner.width(), inner.height()) / 2f);
        if (progress == 1f) {
            panel.set(inner);
            s.centerX = inner.centerX();
            s.centerY = inner.centerY();
            s.halfWidth = inner.width() / 2f;
            s.halfHeight = inner.height() / 2f;
            s.corner = corner;
            s.dropRadius = 0f;
            s.neck = 1f;
            s.presence = 1f;
            return;
        }
        locateTrigger();
        final float reach = dp(DROPLET_RADIUS_DP), bead = dp(BEAD_DP);
        // the window ends just past the panel, so the droplet has to rise inside it
        final float room = Math.min(dp(14), Math.min(inner.width(), inner.height()) / 2f);
        final float fromX = Math.max(inner.left + room, Math.min(inner.right - room, triggerX));
        final float fromY = Math.max(inner.top + room, Math.min(inner.bottom - room, triggerY));
        final float swell = ramp(progress / SWELL_BY);
        final float t = ramp(progress / LAND_BY), travel = t * t * (3f - 2f * t);
        final float growth = growth();
        final float start = Math.min(bead, 2f * reach) * swell;
        final float width = Math.max(1f, start + (inner.width() - start) * growth);
        final float height = Math.max(1f, start + (inner.height() - start) * growth);
        final float drained = ramp((travel - 0.25f) / 0.6f);
        s.centerX = fromX + (inner.centerX() - fromX) * travel;
        s.centerY = fromY + (inner.centerY() - fromY) * travel;
        s.halfWidth = width / 2f;
        s.halfHeight = height / 2f;
        final float half = Math.min(width, height) / 2f;
        s.corner = Math.min(corner + (half - corner) * ramp(1f - growth), half);
        s.dropX = fromX;
        s.dropY = fromY;
        s.dropRadius = reach * swell * (1f - drained);
        s.neck = dp(NECK_DP) * (1f - 0.6f * drained);
        s.presence = ramp(swell * (0.35f + 0.65f * growth));
        panel.set(s.centerX - s.halfWidth, s.centerY - s.halfHeight, s.centerX + s.halfWidth, s.centerY + s.halfHeight);
    }

    private void drawGlass(Canvas canvas) {
        updateShape();
        if (progress <= 0f) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && pane != null && pane.draw(canvas, shape, dark, alpha)) {
            return;
        }
        // no view of the page: before the first copy of it lands, or in the plain style
        final boolean plain = GlassConfig.style == GlassConfig.STYLE_TRANSPARENT;
        fillPaint.setShader(null);
        fillPaint.setColor(dark ? 0xFF222222 : 0xFFF5F5F7);
        fillPaint.setAlpha(Math.round(alpha * (plain ? 0.88f : 1f) * shape.presence));
        canvas.drawRoundRect(panel, shape.corner, shape.corner, fillPaint);
        if (shape.dropRadius > 0f) {
            canvas.drawCircle(shape.dropX, shape.dropY, shape.dropRadius, fillPaint);
        }
    }

    private void setProgress(float progress) {
        this.progress = progress;
        if (glassHost != null) {
            glassHost.invalidate();
        }
        invalidateSelf();
    }

    /** The menu rising out of its droplet, or sinking back into it. Not started. */
    @NonNull
    public Animator morph(boolean open) {
        if (animator != null) {
            animator.cancel();
        }
        final float from = open ? 0f : progress;
        if (open) {
            triggerKnown = false;
            setProgress(0f);
        }
        final double stiffness = open ? 300 : 700, damping = open ? 0.68 : 0.92;
        final long duration = open ? 560 : 270;
        final ValueAnimator morph = animator = ValueAnimator.ofFloat(0f, duration / 1000f);
        morph.setInterpolator(null);
        morph.setDuration(duration);
        morph.addUpdateListener(a -> {
            final float done = BrinaMotion.spring((float) a.getAnimatedValue(), stiffness, damping);
            final boolean ended = a.getAnimatedFraction() >= 1f;
            setProgress(open ? (ended ? 1f : done) : (ended ? 0f : Math.max(0f, from * (1f - done))));
        });
        return morph;
    }

    /** Back to an open menu at rest: some callers show the same window again. */
    public void reset() {
        progress = 1f;
        triggerKnown = false;
    }

    @Override
    public boolean getPadding(@NonNull Rect out) {
        out.set(padding);
        return true;
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        base.setBounds(bounds);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect b = getBounds();
        inner.set(b.left + padding.left, b.top + padding.top, b.right - padding.right, b.bottom - padding.bottom);
        final float r = dp(LiquidGlassStyle.MENU_RADIUS_DP);
        if (invisible || inner.width() <= 0 || inner.height() <= 0) {
            base.draw(canvas);
            return;
        }
        if (isGlass()) {
            drawGlass(canvas);
            return;
        }
        // the nine-patch's own body would show through the translucent panel: keep only its shadow
        panelPath.rewind();
        panelPath.addRoundRect(inner, r, r, Path.Direction.CW);
        canvas.save();
        LiquidGlassStyle.clipOut(canvas, panelPath);
        base.draw(canvas);
        canvas.restore();
        if (inner.top != shaderTop || inner.bottom != shaderBottom) {
            shaderTop = inner.top;
            shaderBottom = inner.bottom;
            fillPaint.setShader(new LinearGradient(0, inner.top, 0, inner.bottom,
                dark ? 0xEE222222 : 0xF7FFFFFF,
                dark ? 0xEE141414 : 0xF7F4F4F6,
                Shader.TileMode.CLAMP));
            rimPaint.setShader(new LinearGradient(0, inner.top, 0, inner.bottom,
                dark ? 0x38FFFFFF : 0xFFFFFFFF,
                dark ? 0x0DFFFFFF : 0x0D000000,
                Shader.TileMode.CLAMP));
        }
        fillPaint.setAlpha(alpha);
        canvas.drawRoundRect(inner, r, r, fillPaint);

        final float stroke = AndroidUtilities.dpf2(1f);
        final float inset = stroke / 2f;
        rimPaint.setStrokeWidth(stroke);
        rimPaint.setAlpha(alpha);
        inner.inset(inset, inset);
        canvas.drawRoundRect(inner, r - inset, r - inset, rimPaint);
    }

    @Override
    public void setAlpha(int value) {
        alpha = value;
        base.setAlpha(value);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        base.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
