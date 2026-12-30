package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.View;

import androidx.annotation.DrawableRes;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.motion.MotionTokens;

/** The icon of a message field button; a new icon grows in while the last one shrinks away. */
public final class ComposerGlyph {

    public static final float STRENGTH = 0.72f;

    private static final int SIZE_DP = 24;
    private static final long SWAP_MS = 220;
    private static final float SMALLEST = 0.55f;

    private final View host;
    private final SparseArray<Drawable> icons = new SparseArray<>();
    private int icon, lastIcon, color;
    private long swappedAt;
    private PorterDuffColorFilter tint;

    public ComposerGlyph(View host) {
        this.host = host;
    }

    public void draw(Canvas canvas, @DrawableRes int wanted, int wantedColor) {
        final long now = SystemClock.uptimeMillis();
        if (wanted != icon) {
            lastIcon = icon;
            icon = wanted;
            swappedAt = lastIcon == 0 || MotionTokens.reduced() ? 0 : now;
        }
        if (tint == null || color != wantedColor) {
            color = wantedColor;
            tint = new PorterDuffColorFilter(Theme.multAlpha(color, STRENGTH), PorterDuff.Mode.SRC_IN);
        }
        final float t = Math.min(1f, (now - swappedAt) / (float) SWAP_MS);
        if (t >= 1f) {
            drawIcon(canvas, icon, 1f);
            return;
        }
        final float eased = 1f - (1f - t) * (1f - t) * (1f - t);
        drawIcon(canvas, lastIcon, 1f - eased);
        drawIcon(canvas, icon, eased);
        host.invalidate();
    }

    private void drawIcon(Canvas canvas, int res, float shown) {
        Drawable drawable = icons.get(res);
        if (drawable == null) {
            icons.put(res, drawable = StencilDrawable.of(host.getContext(), res));
        }
        final int size = dp(SIZE_DP), left = (host.getWidth() - size) / 2, top = (host.getHeight() - size) / 2;
        final float scale = SMALLEST + (1f - SMALLEST) * shown;
        drawable.setBounds(left, top, left + size, top + size);
        drawable.setColorFilter(tint);
        drawable.setAlpha(Math.round(255 * shown));
        canvas.save();
        canvas.scale(scale, scale, host.getWidth() / 2f, host.getHeight() / 2f);
        drawable.draw(canvas);
        canvas.restore();
    }
}
