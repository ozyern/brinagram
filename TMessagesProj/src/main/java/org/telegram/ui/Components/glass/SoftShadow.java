package org.telegram.ui.Components.glass;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.NinePatchDrawable;

import androidx.annotation.Nullable;

import org.telegram.ui.Components.blur3.utils.NinePatchBuilder;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Shadows of rounded shapes that move or change their size. A shadow layer makes the GPU blur a new mask for every new
 * size and keep the old ones, so these stretch one small blurred picture instead.
 */
public final class SoftShadow {

    /** The blur of every stored picture. Wider blurs are scaled up from it, which keeps the pictures small. */
    private static final float BLUR = 10f;
    private static final int LIMIT = 24;
    /** Radii this close share a picture, so a breathing shape does not leave a trail of them. */
    private static final float TOLERANCE = 0.15f;

    private static final ArrayList<SoftShadow> CACHE = new ArrayList<>();

    private final float radius, dx, dy;
    private final int color;
    private final boolean ring;
    private final int left, top, right, bottom;
    private final NinePatchDrawable picture;

    private SoftShadow(float radius, float dx, float dy, int color, boolean ring) {
        this.radius = radius;
        this.dx = dx;
        this.dy = dy;
        this.color = color;
        this.ring = ring;
        final int pad = (int) Math.ceil(2f * BLUR);
        left = pad + (int) Math.ceil(Math.max(0f, -dx));
        right = pad + (int) Math.ceil(Math.max(0f, dx));
        top = pad + (int) Math.ceil(Math.max(0f, -dy));
        bottom = pad + (int) Math.ceil(Math.max(0f, dy));

        final float[] radii = new float[8];
        Arrays.fill(radii, radius);
        picture = NinePatchBuilder.createNinePatch(null, radii, BLUR, dx, dy, NinePatchBuilder.NO_COLOR, (canvas, rect, r) -> {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(color);
            paint.setMaskFilter(new BlurMaskFilter(BLUR, BlurMaskFilter.Blur.NORMAL));
            if (ring) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(BLUR);
            }
            rect.offset(dx, dy);
            canvas.drawRoundRect(rect, radius, radius, paint);
        });
        picture.setFilterBitmap(true);
    }

    public static void draw(Canvas canvas, RectF rect, float radius, float blur, float dx, float dy, int color) {
        draw(canvas, rect, radius, blur, dx, dy, color, false);
    }

    /** A blurred outline as thick as its blur. */
    public static void drawRing(Canvas canvas, RectF rect, float radius, float blur, int color) {
        draw(canvas, rect, radius, blur, 0f, 0f, color, true);
    }

    private static synchronized void draw(Canvas canvas, RectF rect, float radius, float blur, float dx, float dy, int color, boolean ring) {
        final float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2f);
        if (r <= 0f || blur <= 0f || Color.alpha(color) == 0) {
            return;
        }
        final float scale = blur / BLUR;
        final SoftShadow s = obtain(Math.max(1f, r / scale), dx / scale, dy / scale, color | 0xFF000000, ring);
        final float k = r / s.radius;
        final int w = Math.max(1, Math.round(rect.width() / k)), h = Math.max(1, Math.round(rect.height() / k));
        canvas.save();
        canvas.translate(rect.left, rect.top);
        canvas.scale(rect.width() / w, rect.height() / h);
        s.picture.setAlpha(Color.alpha(color));
        s.picture.setBounds(-s.left, -s.top, w + s.right, h + s.bottom);
        s.picture.draw(canvas);
        canvas.restore();
    }

    private static SoftShadow obtain(float radius, float dx, float dy, int color, boolean ring) {
        final int last = CACHE.size() - 1;
        SoftShadow found = find(radius, dx, dy, color, ring);
        if (found == null) {
            found = new SoftShadow(radius, dx, dy, color, ring);
            if (last + 1 >= LIMIT) {
                CACHE.remove(0);
            }
            CACHE.add(found);
        } else if (CACHE.get(last) != found) {
            CACHE.remove(found);
            CACHE.add(found);
        }
        return found;
    }

    @Nullable
    private static SoftShadow find(float radius, float dx, float dy, int color, boolean ring) {
        SoftShadow best = null;
        float gap = TOLERANCE * radius;
        for (int i = CACHE.size() - 1; i >= 0; i--) {
            final SoftShadow s = CACHE.get(i);
            if (s.color == color && s.ring == ring && Math.abs(s.dx - dx) < 0.1f && Math.abs(s.dy - dy) < 0.1f && Math.abs(s.radius - radius) <= gap) {
                best = s;
                gap = Math.abs(s.radius - radius);
            }
        }
        return best;
    }
}
