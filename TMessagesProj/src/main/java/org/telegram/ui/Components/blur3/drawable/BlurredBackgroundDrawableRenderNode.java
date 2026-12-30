package org.telegram.ui.Components.blur3.drawable;

import org.telegram.ui.Components.glass.GlassFrame;
import org.telegram.messenger.AndroidUtilities;
import android.graphics.Shader;
import android.graphics.RenderEffect;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;
import org.telegram.ui.Components.blur3.source.BlurredBackgroundSource;
import org.telegram.ui.Components.blur3.source.BlurredBackgroundSourceBitmap;
import org.telegram.ui.Components.glass.GlassConfig;

@RequiresApi(api = Build.VERSION_CODES.Q)
public class BlurredBackgroundDrawableRenderNode extends BlurredBackgroundDrawable {
    private final BlurredBackgroundSource source;
    private final Outline outline = new Outline();
    private final Rect outlineRect = new Rect();
    private final RectF frameRect = new RectF();

    private final RenderNode renderNode;
    private final RenderNode renderNodeFill;

    private final Paint paintShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintStrokeTop = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintStrokeBottom = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean renderNodeInvalidated;

    public BlurredBackgroundDrawableRenderNode(BlurredBackgroundSource source) {
        this.renderNode = new RenderNode("BlurredNode");
        this.renderNodeFill = new RenderNode("BlurredFill");
        this.renderNode.setClipToOutline(true);
        this.renderNode.setClipToBounds(true);

        this.source = source;
        this.live = source instanceof BlurredBackgroundSourceBitmap;

        this.paintShadow.setColor(0);
        this.paintStrokeTop.setStyle(Paint.Style.STROKE);
        this.paintStrokeBottom.setStyle(Paint.Style.STROKE);
    }

    @Override
    public BlurredBackgroundDrawable setClipToOutline(boolean clipToOutline) {
        renderNode.setClipToOutline(clipToOutline);
        return super.setClipToOutline(clipToOutline);
    }

    private LiquidGlassEffect liquidGlassEffect;
    private boolean dock, menu;
    /** A bitmap can change without notifying its drawables. */
    private final boolean live;
    private boolean glassLens;
    private boolean glassPlain;
    private boolean darkSurface;
    private final GlassFrame frame = new GlassFrame();
    private RenderEffect calmBlur;
    private float calmBlurDp = -1f;
    private int glassFilm;
    private int glassVersion = -1;

    public void setDock(boolean dock) {
        this.dock = dock;
        renderNodeInvalidated = true;
    }

    public void setMenu() {
        menu = true;
        renderNodeInvalidated = true;
    }

    private int filmColor() {
        return liquidGlassEffect != null && glassFilm != 0 ? glassFilm : backgroundColor;
    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    private void updateGlass() {
        final boolean on = dock ? GlassConfig.dockEnabled : menu ? GlassConfig.menusEnabled : GlassConfig.barsEnabled;
        glassPlain = on && GlassConfig.style == GlassConfig.STYLE_TRANSPARENT;
        glassLens = on && GlassConfig.style == GlassConfig.STYLE_LIQUID;
        glassFilm = 0;

        final int r = Color.red(backgroundColor), g = Color.green(backgroundColor), b = Color.blue(backgroundColor);
        final int alpha = Color.alpha(backgroundColor);
        final boolean dark = alpha == 0 || ColorUtils.calculateLuminance(backgroundColor | 0xFF000000) < 0.5f;
        final boolean colored = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 48;
        final boolean neutral = alpha > 0 && !colored && dark == Theme.isCurrentThemeDark();
        if (on && !glassPlain && neutral) {
            glassFilm = framed ? GlassConfig.calmTint(dark) : GlassConfig.barTint(dark);
            if (leastFilm > 0f) {
                glassFilm = ColorUtils.setAlphaComponent(glassFilm, Math.max(Color.alpha(glassFilm), Math.round(leastFilm * 255f)));
            }
            if (menu) {
                glassFilm = ColorUtils.setAlphaComponent(backgroundColor, Math.max(Color.alpha(glassFilm), Math.round(alpha * 0.6f)));
            }
        }
        if (!glassLens) {
            liquidGlassEffect.clear();
            return;
        }

        final int width = boundProps.boundsWithPadding.width(), height = boundProps.boundsWithPadding.height();
        final LiquidGlassEffect.Optics optics = LiquidGlassEffect.Optics.forBar(width, height, dark);
        optics.lensAmount *= boundProps.liquidIntensity / 0.75f;
        RenderEffect inner = null;
        if (framed && neutral) {
            optics.lensAmount *= 0.5f;
            optics.saturation = 0.7f;
            optics.film = glassFilm;
            optics.rim = 0;
            inner = calmBlur();
        }
        if (!neutral) {
            optics.legibility = 0f;
            optics.film = backgroundColor;
        } else if (menu) {
            optics.film = glassFilm;
        }
        liquidGlassEffect.update(width, height,
            boundProps.shaderRadii[0], boundProps.shaderRadii[2], boundProps.shaderRadii[4], boundProps.shaderRadii[6], optics, inner);
    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    private RenderEffect calmBlur() {
        final float dp = GlassConfig.calmFrostDp();
        if (calmBlurDp != dp) {
            calmBlurDp = dp;
            final float radius = AndroidUtilities.dpf2(dp);
            calmBlur = radius < 1f ? null : RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP);
        }
        return calmBlur;
    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    public void setLiquidGlassEffectAllowed() {
        liquidGlassEffect = new LiquidGlassEffect(renderNodeFill);
    }


    @Override
    public BlurredBackgroundSource getSource() {
        return source;
    }

    @Override
    protected void onBoundPropsChanged() {
        super.onBoundPropsChanged();

        paintStrokeTop.setStrokeWidth(boundProps.strokeWidthTop);
        paintStrokeBottom.setStrokeWidth(boundProps.strokeWidthBottom);

        outlineRect.set(0, 0,
            boundProps.boundsWithPadding.width(),
            boundProps.boundsWithPadding.height()
        );
        getOutline(outline, outlineRect, boundProps.radii);
        outline.setAlpha(1);

        if (!boundProps.boundsWithPadding.isEmpty()) {
            renderNodeFill.setPosition(0, 0, boundProps.boundsWithPadding.width(), boundProps.boundsWithPadding.height());
            renderNode.setPosition(0, 0, boundProps.boundsWithPadding.width(), boundProps.boundsWithPadding.height());
            renderNode.setOutline(outline);

            renderNodeInvalidated = true;
        }
    }

    @Override
    protected void onSourceOffsetChange(float sourceOffsetX, float sourceOffsetY) {
        super.onSourceOffsetChange(sourceOffsetX, sourceOffsetY);
        renderNodeInvalidated = true;
    }

    @Override
    public boolean hasDisplayList() {
        return renderNode.hasDisplayList();
    }

    @Override
    public void updateDisplayList() {
        final float offsetX = sourceOffsetX;
        final float offsetY = sourceOffsetY;

        Canvas c;

        final float sL = boundProps.boundsWithPadding.left + offsetX;
        final float sT = boundProps.boundsWithPadding.top + offsetY;
        final float sR = boundProps.boundsWithPadding.right + offsetX;
        final float sB = boundProps.boundsWithPadding.bottom + offsetY;

        c = renderNodeFill.beginRecording();
        c.save();
        c.translate(-sL, -sT);
        if (liquidGlassEffect != null && Build.VERSION.SDK_INT >= 33) {
            updateGlass();
        }
        if (!glassPlain) {
            source.draw(c, sL, sT, sR, sB);
        }
        c.restore();
        renderNodeFill.endRecording();


        c = renderNode.beginRecording();
        if (Color.alpha(backgroundColor) == 255) {
            c.drawColor(backgroundColor);
        } else {
            c.drawRenderNode(renderNodeFill);
            if (!glassLens && Color.alpha(filmColor()) != 0) {
                c.drawColor(filmColor());
            }
        }
        if (strokeColorTop != 0 && !glassLens && !framed) {
            drawStroke(c, 0, 0, boundProps.boundsWithPadding.width(),
                    boundProps.boundsWithPadding.height(), boundProps.radii,
                    boundProps.strokeWidthTop, true, paintStrokeTop);
        }
        if (strokeColorBottom != 0 && !glassLens && !framed) {
            drawStroke(c, 0, 0, boundProps.boundsWithPadding.width(),
                    boundProps.boundsWithPadding.height(), boundProps.radii,
                    boundProps.strokeWidthBottom, false, paintStrokeBottom);
        }
        renderNode.endRecording();
    }

    @Override
    public void updateColors() {
        super.updateColors();

        paintStrokeTop.setColor(strokeColorTop);
        paintStrokeBottom.setColor(strokeColorBottom);
        darkSurface = ColorUtils.calculateLuminance(backgroundColor | 0xFF000000) < 0.5f;

        renderNodeInvalidated = true;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (boundProps.boundsWithPadding.isEmpty()) {
            return;
        }

        if (!canvas.isHardwareAccelerated()) {
            drawSource(canvas, source);
            return;
        }

        if (glassVersion != GlassConfig.version) {
            glassVersion = GlassConfig.version;
            renderNodeInvalidated = true;
        }
        if (!renderNode.hasDisplayList()) {
            source.dispatchOnDrawablesRelativePositionChange();
            updateDisplayList();
        } else if (renderNodeInvalidated || live) {
            updateDisplayList();
        }
        renderNodeInvalidated = false;

        int color = Theme.multAlpha(shadowColor, renderNode.getAlpha() * shadowAlpha);
        if (Color.alpha(color) != 0 && !framed) {
            boundProps.drawShadows(canvas, paintShadow, shadowLayerRadius, shadowLayerDx, shadowLayerDy, color, inAppKeyboardOptimization);
        }

        canvas.save();
        canvas.translate(boundProps.boundsWithPadding.left, boundProps.boundsWithPadding.top);
        canvas.drawRenderNode(renderNode);
        canvas.restore();
        if (framed) {
            frameRect.set(boundProps.boundsWithPadding);
            frame.draw(canvas, frameRect, Math.min(boundProps.radii[0], Math.min(frameRect.width(), frameRect.height()) / 2f), darkSurface, renderNode.getAlpha());
        }
    }

    public void invalidateDisplayList() {
        renderNodeInvalidated = true;
    }

    @Override
    public void setAlpha(int alpha) {
        final int oldAlpha = getAlpha();

        super.setAlpha(alpha);
        renderNode.setAlpha(alpha / 255f);
        renderNodeInvalidated = true;

        if (oldAlpha == 0 && alpha > 0) {
            source.dispatchOnDrawablesRelativePositionChange();
        }
    }

    @Override
    protected void onSourceRelativePositionChanged(RectF position) {
        super.onSourceRelativePositionChanged(position);
        source.dispatchOnDrawablesRelativePositionChange();
    }
}
