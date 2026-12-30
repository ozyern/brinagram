package org.telegram.ui.Components.glass;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;

/** The quiet pill behind the menu row under a finger. It fades, and never slides from row to row. */
public final class RowHighlight {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AnimatedFloat shown;
    private boolean visible;

    public RowHighlight(@NonNull View host) {
        shown = new AnimatedFloat(host, 0, 120, CubicBezierInterpolator.DEFAULT);
    }

    public void hide() {
        visible = false;
    }

    public void show(float left, float top, float right, float bottom) {
        visible = true;
        rect.set(left, top, right, bottom);
    }

    public void draw(Canvas canvas, int color) {
        final float alpha = shown.set(visible);
        if (alpha > 0f) {
            final float radius = Math.min(rect.width(), rect.height()) / 2f;
            paint.setColor(Theme.multAlpha(color, alpha));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }
}
