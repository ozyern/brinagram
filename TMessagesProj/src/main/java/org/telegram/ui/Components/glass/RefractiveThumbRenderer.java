package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import org.telegram.messenger.RenderCores;
import android.view.ViewParent;
import android.view.ViewGroup;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Brinagram.motion.ThumbDragPhysics;

/** The one selection thumb of the app: a quiet fill at rest, a clear bright-rimmed lens standing off its track while it moves. */
public final class RefractiveThumbRenderer {

    public static final float LIFTED_HEIGHT = 1.10f;
    private static final float WIDEN = 0.05f, WIDEN_DP = 6f, STRETCH = 0.2f, STRETCH_DP = 18f, FLATTEN = 0.04f, OVERHANG_DP = 7f;
    private static final float MAGNIFY = 1.03f, EDGE_DP = 8f, BEND_DP = 4f, LIFTED_BODY = 0.42f;
    private static final float MAX_FRAME = 1f / 30f, FADE_SECONDS = 0.12f;
    private static final int NOWHERE = Integer.MIN_VALUE;
    private static final int REST_DARK = 0x21FFFFFF, REST_LIGHT = 0xF5FFFFFF, EDGE_LIGHT = 0x1F000000;

    public interface Content {
        void draw(Canvas canvas);
    }

    public final ThumbDragPhysics physics = new ThumbDragPhysics();

    private final View host;
    private final RectF rest = new RectF(), rect = new RectF();
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader rimShader = new LinearGradient(0, 0, 0, 1,
        new int[] {0x2EFFFFFF, 0x0AFFFFFF, 0x0AFFFFFF, 0x1FFFFFFF}, new float[] {0f, 0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP);
    private final GlassDrop drop = new GlassDrop();
    private final Runnable lensBackdrop = this::drawBackdrop;
    private Content lensContent;
    private Path trackClip;
    private boolean refracted;
    private float radius, lensScale, corner = Float.MAX_VALUE;
    private int place = NOWHERE;
    private float visibility = 1f, targetVisibility = 1f;
    private long lastNanos;

    public RefractiveThumbRenderer(@NonNull View host) {
        this.host = host;
        physics.setOverhang(dpf2(OVERHANG_DP));
        rim.setStyle(Paint.Style.STROKE);
        rim.setShader(rimShader);
        edge.setStyle(Paint.Style.STROKE);
    }

    /** Height of the bar the thumb lies in. The lifted thumb stands out above and below it. */
    /** What of the content shows outside the lens. The lens itself stands out over the track and is never cut. */
    public void setTrackClip(Path trackClip) {
        this.trackClip = trackClip;
    }

    private void drawInTrack(Canvas canvas, Content content) {
        if (trackClip == null) {
            content.draw(canvas);
            return;
        }
        canvas.save();
        canvas.clipPath(trackClip);
        content.draw(canvas);
        canvas.restore();
    }

    /** For segments that are tiles rather than pills. */
    public RefractiveThumbRenderer setCorner(float corner) {
        this.corner = corner;
        return this;
    }

    /** The next segment is taken without a glide. */
    public void jump() {
        place = NOWHERE;
        host.invalidate();
    }

    /** Glides when the index changes, and otherwise stays glued to a segment that scrolls or resizes. */
    public void aim(int index, RectF segment) {
        if (place == NOWHERE) {
            place = index;
            place(segment.left, segment.top, segment.right, segment.bottom);
            physics.snap(rest.centerX(), rest.width());
        } else if (place != index) {
            place = index;
            glide(segment.left, segment.top, segment.right, segment.bottom);
        } else {
            stay(segment.left, segment.top, segment.right, segment.bottom);
        }
    }

    /** Everything a plain strip needs: the thumb below its content, seen through it, and the rim on top. */
    public void draw(Canvas canvas, boolean dark, float alpha, Content content) {
        step();
        drawRest(canvas, dark, alpha);
        drawRefracted(canvas, content);
        drawRim(canvas, dark);
    }

    public static float liftedWidth(float width, float lift, float stretch) {
        return width + Math.min(width * WIDEN, dpf2(WIDEN_DP)) * lift + Math.min(width * STRETCH, dpf2(STRETCH_DP)) * stretch * Math.min(1f, lift);
    }

    public static float liftedHeight(float height, float lift, float stretch) {
        return height * (1f + (LIFTED_HEIGHT * (1f - FLATTEN * stretch) - 1f) * lift);
    }

    private void place(float left, float top, float right, float bottom) {
        rest.set(left, top, right, bottom);
    }

    public void glide(float left, float top, float right, float bottom) {
        place(left, top, right, bottom);
        if (visibility <= 0.01f || MotionTokens.reduced()) {
            physics.snap(rest.centerX(), rest.width());
        } else if (!physics.isHeld()) {
            physics.glide(rest.centerX(), rest.width());
        }
    }

    public void follow(float left, float top, float right, float bottom) {
        place(left, top, right, bottom);
        if (!physics.isHeld()) {
            physics.follow(rest.centerX(), rest.width());
        }
    }

    /** Keeps a resting thumb glued to a segment that moves with its page; a moving thumb still arrives by itself. */
    public void stay(float left, float top, float right, float bottom) {
        if (physics.isResting()) {
            place(left, top, right, bottom);
            physics.snap(rest.centerX(), rest.width());
        } else {
            glide(left, top, right, bottom);
        }
    }

    public void setVisible(boolean visible, boolean animated) {
        targetVisibility = visible ? 1f : 0f;
        if (!animated) {
            visibility = targetVisibility;
        }
        host.invalidate();
    }

    public boolean isVisible() {
        return visibility > 0.01f;
    }

    public boolean isMoving() {
        return !physics.isResting() || visibility != targetVisibility;
    }

    public RectF getRect() {
        return rect;
    }

    public float getRadius() {
        return radius;
    }

    /** Advances to now. Call once per drawn frame. */
    public void step() {
        final long now = System.nanoTime();
        final float dt = lastNanos == 0 ? 0f : Math.min(MAX_FRAME, (now - lastNanos) / 1e9f);
        lastNanos = now;
        physics.step(dt, MotionTokens.speed());
        if (visibility != targetVisibility) {
            final float by = dt / FADE_SECONDS;
            visibility = visibility < targetVisibility ? Math.min(targetVisibility, visibility + by) : Math.max(targetVisibility, visibility - by);
        }
        final float w = liftedWidth(physics.width(), physics.rawLift(), physics.stretch());
        final float h = liftedHeight(rest.height(), physics.rawLift(), physics.stretch());
        rect.set(physics.x() - w / 2f, rest.centerY() - h / 2f, physics.x() + w / 2f, rest.centerY() + h / 2f);
        radius = Math.min(corner, Math.min(w, h) / 2f);
        path.rewind();
        path.addRoundRect(rect, radius, radius, Path.Direction.CW);
        if (rect.top < 0 || rect.bottom > host.getHeight()) {
            standOut();
        }
        if (isMoving()) {
            RenderCores.holdFast();
            host.invalidate();
        }
    }

    /** A host no taller than its track would otherwise have the lens cut at its own bounds. */
    private void standOut() {
        final ViewParent parent = host.getParent();
        if (parent instanceof ViewGroup && ((ViewGroup) parent).getClipChildren()) {
            ((ViewGroup) parent).setClipChildren(false);
        }
    }

    public void drawRest(Canvas canvas, boolean dark, float alpha) {
        final float strength = visibility * alpha * (1f - physics.lift());
        final float solid = visibility * alpha * (1f - (1f - LIFTED_BODY) * physics.lift());
        if (solid <= 0.004f || rect.isEmpty()) {
            return;
        }
        if (!dark) {
            SoftShadow.draw(canvas, rect, radius, dp(5), 0, dp(1), Theme.multAlpha(0xFF000000, 0.14f * strength));
        }
        body.setColor(Theme.multAlpha(dark ? REST_DARK : REST_LIGHT, solid));
        canvas.drawRoundRect(rect, radius, radius, body);
        if (!dark) {
            outline(canvas, rect, radius, strength);
        }
    }

    public void drawRest(Canvas canvas, int color) {
        final float strength = visibility * (1f - (1f - LIFTED_BODY) * physics.lift());
        if (strength > 0.004f && !rect.isEmpty()) {
            body.setColor(Theme.multAlpha(color, strength));
            canvas.drawRoundRect(rect, radius, radius, body);
        }
    }

    public void drawRefracted(Canvas canvas, Content content) {
        final float lift = physics.lift();
        if (lift <= 0.01f || visibility <= 0f || rect.isEmpty()) {
            drawInTrack(canvas, content);
            return;
        }
        canvas.save();
        GlassMetrics.clipOut(canvas, path);
        drawInTrack(canvas, content);
        canvas.restore();

        final float scale = 1f + (MAGNIFY - 1f) * lift;
        lensScale = scale;
        lensContent = content;
        final boolean bent = drop.drawLens(canvas, rect, radius, lift, visibility, dp(EDGE_DP), dp(BEND_DP), 0, lensBackdrop);
        refracted = bent;
        if (!bent || visibility < 1f) {
            canvas.save();
            canvas.clipPath(path);
            if (bent) {
                canvas.saveLayerAlpha(rect.left, rect.top, rect.right, rect.bottom, Math.round(255 * (1f - visibility)));
            }
            canvas.scale(scale, scale, rect.centerX(), rect.centerY());
            content.draw(canvas);
            if (bent) {
                canvas.restore();
            }
            canvas.restore();
        }
    }

    private void drawBackdrop() {
        final Canvas c = drop.canvas();
        c.scale(lensScale, lensScale, rect.centerX(), rect.centerY());
        lensContent.draw(c);
    }

    public void drawRim(Canvas canvas, boolean dark) {
        final float strength = physics.lift() * visibility;
        if (strength <= 0.01f || rect.isEmpty()) {
            return;
        }
        paintSurround(canvas, rect, radius, dark, strength, refracted);
    }

    /** The shadow under a lifted lens. The light on it comes from the shader, or from here where there is none. */
    public void paintSurround(Canvas canvas, RectF shape, float corner, boolean dark, float strength, boolean lit) {
        path.rewind();
        path.addRoundRect(shape, corner, corner, Path.Direction.CW);
        canvas.save();
        GlassMetrics.clipOut(canvas, path);
        SoftShadow.draw(canvas, shape, corner, dp(9), 0, dp(2), Theme.multAlpha(0xFF000000, (dark ? 0.30f : 0.15f) * strength));
        canvas.restore();
        if (GlassConfig.highContrast) {
            outline(canvas, shape, corner, 2f * strength);
        }
        if (lit) {
            return;
        }
        final float width = dpf2(2f), inset = width / 2f;
        matrix.setScale(1f, shape.height());
        matrix.postTranslate(0, shape.top);
        rimShader.setLocalMatrix(matrix);
        rim.setStrokeWidth(width);
        rim.setAlpha(Math.round(255 * strength));
        canvas.drawRoundRect(shape.left + inset, shape.top + inset, shape.right - inset, shape.bottom - inset, corner - inset, corner - inset, rim);
    }

    private void outline(Canvas canvas, RectF shape, float corner, float strength) {
        final float width = dpf2(0.66f), out = width / 2f;
        edge.setStrokeWidth(width);
        edge.setColor(Theme.multAlpha(EDGE_LIGHT, Math.min(2f, strength)));
        canvas.drawRoundRect(shape.left - out, shape.top - out, shape.right + out, shape.bottom + out, corner + out, corner + out, edge);
    }
}
