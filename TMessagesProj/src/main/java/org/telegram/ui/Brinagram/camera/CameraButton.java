package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.Brinagram.motion.ElasticTouchController;

/** An icon or a short word, by itself or on a smoked disc. Icons fade into each other and stay upright when the phone is turned. */
@SuppressLint("ViewConstructor")
final class CameraButton extends View {

    private final Paint film = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final boolean disc;
    private final int iconSize;
    private Drawable icon, leaving;
    private int iconId;
    private String text;
    private float change = 1f, lit, turn;
    private int turnTarget;
    private boolean active;
    private long last;

    CameraButton(Context context, boolean disc, int iconDp) {
        super(context);
        this.disc = disc;
        iconSize = dp(iconDp);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(dpf2(0.66f));
        edge.setColor(CameraStyle.EDGE);
        label.setTypeface(AndroidUtilities.semibold());
        label.setTextSize(dp(13));
        ElasticTouchController.attach(this);
    }

    CameraButton onClick(Runnable action) {
        setOnClickListener(v -> {
            CameraStyle.feel(HapticTier.SOFT_TAP);
            action.run();
        });
        return this;
    }

    CameraButton icon(int id, CharSequence description) {
        setContentDescription(description);
        if (iconId != id) {
            leaving = icon;
            iconId = id;
            icon = getContext().getResources().getDrawable(id).mutate();
            icon.setBounds(-iconSize / 2, -iconSize / 2, iconSize - iconSize / 2, iconSize - iconSize / 2);
            change = leaving == null ? 1f : 0f;
            invalidate();
        }
        return this;
    }

    CameraButton text(String value, CharSequence description) {
        setContentDescription(description);
        if (!value.equals(text)) {
            text = value;
            requestLayout();
            invalidate();
        }
        return this;
    }

    void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            invalidate();
        }
    }

    void setTurn(int degrees) {
        int delta = ((degrees - turnTarget) % 360 + 540) % 360 - 180;
        turnTarget += delta;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(text != null ? Math.max(height, Math.round(label.measureText(text)) + dp(disc ? 24 : 16)) : MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(widthMeasureSpec) : height, height);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final long now = android.os.SystemClock.uptimeMillis();
        final float dt = Math.min(0.034f, (now - last) / 1000f);
        last = now;
        change = CameraStyle.towards(change, 1f, dt * 6f);
        lit = CameraStyle.towards(lit, active ? 1f : 0f, dt * 7f);
        turn += (turnTarget - turn) * Math.min(1f, dt * 14f);
        if (Math.abs(turnTarget - turn) < 0.3f) {
            turn = turnTarget;
        }
        final float cx = getWidth() / 2f, cy = getHeight() / 2f, r = cy;
        if (disc) {
            film.setColor(ColorUtils.blendARGB(CameraStyle.FILM, CameraStyle.STRONG, lit));
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, film);
            final float half = edge.getStrokeWidth() / 2f;
            canvas.drawRoundRect(half, half, getWidth() - half, getHeight() - half, r, r, edge);
        }
        final int ink = ColorUtils.blendARGB(CameraStyle.STRONG, CameraStyle.INK, disc ? lit : 0f);
        canvas.save();
        canvas.translate(cx, cy);
        if (text != null) {
            label.setColor(ink);
            canvas.drawText(text, -label.measureText(text) / 2f, -(label.ascent() + label.descent()) / 2f, label);
        } else {
            canvas.rotate(turn);
            if (leaving != null && change < 1f) {
                draw(canvas, leaving, ink, 1f - change);
            }
            if (icon != null) {
                draw(canvas, icon, ink, change);
            }
        }
        canvas.restore();
        if (change < 1f || lit != (active ? 1f : 0f) || turn != turnTarget) {
            invalidate();
        }
    }

    private int tintedWith;
    private Drawable tinted;

    private void draw(Canvas canvas, Drawable drawable, int ink, float alpha) {
        if (tintedWith != ink || tinted != drawable) {
            tintedWith = ink;
            tinted = drawable;
            drawable.setColorFilter(ink, PorterDuff.Mode.SRC_IN);
        }
        drawable.setAlpha(Math.round(255 * alpha));
        final float scale = 0.7f + 0.3f * alpha;
        canvas.save();
        canvas.scale(scale, scale);
        drawable.draw(canvas);
        canvas.restore();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
        info.setSelected(active);
    }
}
