package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.List;

@RequiresApi(api = 33)
final class GlassPane {

    static final class Shape {
        float centerX, centerY, halfWidth, halfHeight;
        float corner;
        float dropX, dropY, dropRadius, neck = 1f;
        float presence = 1f;
    }

    private static final long LIVELY_MS = 600;

    private final View host;
    private final boolean dialog;
    private final RenderNode node = new RenderNode("glassPane");
    private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.liquid_droplet_shader));
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private Bitmap front, back;
    private final Rect frontArea = new Rect();
    private final int[] location = new int[2];
    private final Rect area = new Rect();
    private final RectF target = new RectF();

    private boolean attached, busy, scheduled;
    private long openedAt;

    GlassPane(View host, boolean dialog) {
        this.host = host;
        this.dialog = dialog;
        host.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                attached = true;
                openedAt = SystemClock.uptimeMillis();
                failed = false;
                host.invalidate();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                attached = false;
                host.removeCallbacks(recapture);
                scheduled = false;
                front = back = null;
                node.discardDisplayList();
            }
        });
        attached = host.isAttachedToWindow();
        openedAt = SystemClock.uptimeMillis();
    }

    boolean draw(Canvas canvas, Shape s, boolean dark, int alpha) {
        if (!canvas.isHardwareAccelerated() || host.getWidth() == 0 || host.getHeight() == 0) {
            return false;
        }
        if (attached && !busy && !scheduled) {
            capture();
        }
        if (front == null) {
            return false;
        }
        final int width = host.getWidth(), height = host.getHeight();
        host.getLocationOnScreen(location);
        target.set(frontArea);
        target.offset(-location[0], -location[1]);

        node.setPosition(0, 0, width, height);
        final RecordingCanvas c = node.beginRecording(width, height);
        c.drawColor(dark ? SmokedGlass.FILM : 0xFFF5F5F7);
        c.drawBitmap(front, null, target, bitmapPaint);
        node.endRecording();
        node.setRenderEffect(effect(s, dark, width, height));
        node.setAlpha(alpha / 255f);
        canvas.drawRenderNode(node);
        return true;
    }

    private RenderEffect effect(Shape s, boolean dark, int width, int height) {
        final GlassConfig.PanelOptics o = GlassConfig.panelOptics(dark, dialog);
        final float minHalf = Math.max(1f, Math.min(s.halfWidth, s.halfHeight));
        final float smooth = GlassConfig.clamp((1f - s.corner / minHalf) / 0.3f, 0f, 1f);
        shader.setFloatUniform("inset", 0f);
        shader.setFloatUniform("extent", width, height);
        shader.setFloatUniform("panelCenter", s.centerX, s.centerY);
        shader.setFloatUniform("panelHalf", s.halfWidth, s.halfHeight);
        shader.setFloatUniform("corner", GlassConfig.clamp(s.corner * (1f + 0.21f * smooth), 1f, minHalf));
        shader.setFloatUniform("squircle", 2f + 0.5f * smooth);
        shader.setFloatUniform("closed", 1f);
        shader.setFloatUniform("dropCenter", s.dropX, s.dropY);
        shader.setFloatUniform("dropRadius", s.dropRadius);
        shader.setFloatUniform("neck", Math.max(1f, s.neck));
        shader.setFloatUniform("lens", Math.max(1f, dpf2(o.lensHeightDp)), dpf2(o.lensAmountDp) * s.presence);
        shader.setFloatUniform("dispersion", o.dispersion);
        shader.setFloatUniform("rim", dpf2(0.8f), o.rimAlpha * s.presence, o.rimFloor);
        shader.setFloatUniform("legibility", o.legibility, o.shade);
        shader.setFloatUniform("gain", 1f);
        shader.setFloatUniform("body", o.innerShade * s.presence, o.depth ? 1f : 0f);
        // The window ends 8dp past the panel, so the shadow must end before that.
        shader.setFloatUniform("shadow", dpf2(7f), dark ? o.shadowAlpha : o.shadowAlpha * 0.32f);
        shader.setFloatUniform("dark", dark ? 1f : 0f);
        shader.setFloatUniform("drawn", 1f);
        shader.setFloatUniform("glow", o.glow, dpf2(24f));

        final ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(o.saturation);
        final RenderEffect vibrancy = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(matrix));
        final float blur = Math.max(0.5f, dpf2(o.blurDp) * s.presence);
        return RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(shader, "content"),
            RenderEffect.createBlurEffect(blur, blur, vibrancy, Shader.TileMode.CLAMP));
    }

    private boolean failed;

    private final Runnable recapture = () -> {
        scheduled = false;
        if (attached && !busy) {
            capture();
        }
    };

    private void capture() {
        if (failed) {
            return;
        }
        final View own = host.getRootView();
        final List<View> windows = AndroidUtilities.allGlobalViews();
        final ArrayList<View> below = new ArrayList<>();
        host.getLocationOnScreen(location);
        area.set(location[0], location[1], location[0] + host.getWidth(), location[1] + host.getHeight());
        if (windows != null) {
            for (View window : windows) {
                if (window == own) {
                    break;
                }
                if (window.getVisibility() == View.VISIBLE && window.isAttachedToWindow() && window.getWidth() > 0) {
                    window.getLocationOnScreen(location);
                    if (area.intersects(location[0], location[1], location[0] + window.getWidth(), location[1] + window.getHeight())) {
                        below.add(window);
                    }
                }
            }
        }
        if (below.isEmpty()) {
            // An inline pane has no window beneath it to copy.
            failed = true;
            return;
        }
        // At this blur radius half resolution is indistinguishable.
        final float scale = Math.max(0.1f, GlassConfig.menuResolution * 0.5f);
        final int width = Math.max(1, Math.round(area.width() * scale)), height = Math.max(1, Math.round(area.height() * scale));
        if (back == null || back.getWidth() != width || back.getHeight() != height) {
            back = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        } else {
            back.eraseColor(0);
        }
        busy = true;
        copy(below, 0, new Rect(area), scale, back, false);
    }

    private void copy(ArrayList<View> windows, int index, Rect area, float scale, Bitmap into, boolean any) {
        if (index >= windows.size()) {
            busy = false;
            if (!attached) {
                return;
            }
            if (!any) {
                failed = front == null;
                return;
            }
            back = front;
            front = into;
            frontArea.set(area);
            host.invalidate();
            scheduled = true;
            host.postDelayed(recapture, SystemClock.uptimeMillis() - openedAt < LIVELY_MS ? 32 : 160);
            return;
        }
        final View window = windows.get(index);
        final int[] at = new int[2];
        window.getLocationOnScreen(at);
        final Rect source = new Rect(at[0], at[1], at[0] + window.getWidth(), at[1] + window.getHeight());
        if (!window.isAttachedToWindow() || !source.intersect(area)) {
            copy(windows, index + 1, area, scale, into, any);
            return;
        }
        final RectF to = new RectF((source.left - area.left) * scale, (source.top - area.top) * scale,
            (source.right - area.left) * scale, (source.bottom - area.top) * scale);
        source.offset(-at[0], -at[1]);
        try {
            final Bitmap piece = Bitmap.createBitmap(Math.max(1, Math.round(to.width())), Math.max(1, Math.round(to.height())), Bitmap.Config.ARGB_8888);
            final PixelCopy.OnPixelCopyFinishedListener done = result -> {
                boolean copied = any;
                if (result == PixelCopy.SUCCESS) {
                    new Canvas(into).drawBitmap(piece, null, to, bitmapPaint);
                    copied = true;
                }
                piece.recycle();
                copy(windows, index + 1, area, scale, into, copied);
            };
            if (Build.VERSION.SDK_INT >= 34) {
                PixelCopy.request(PixelCopy.Request.Builder.ofWindow(window).setSourceRect(source).setDestinationBitmap(piece).build(),
                    host.getContext().getMainExecutor(), result -> done.onPixelCopyFinished(result.getStatus()));
                return;
            }
            final Window own = windowOf(window);
            if (own != null) {
                PixelCopy.request(own, source, piece, done, new Handler(Looper.getMainLooper()));
                return;
            }
            piece.recycle();
        } catch (Throwable e) {
            FileLog.e(e);
        }
        copy(windows, index + 1, area, scale, into, any);
    }


    /** Before API 34 PixelCopy needs a Window, so only the activity's can be copied. */
    @Nullable
    private Window windowOf(View root) {
        if (LaunchActivity.instance != null && LaunchActivity.instance.getWindow() != null && LaunchActivity.instance.getWindow().getDecorView() == root) {
            return LaunchActivity.instance.getWindow();
        }
        Context context = root.getContext();
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                final Window window = ((Activity) context).getWindow();
                return window != null && window.getDecorView() == root ? window : null;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}
