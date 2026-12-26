package org.telegram.ui.Components.voip;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.glass.GlassRim;

/**
 * A button of the call screen with one job: a glyph on a pane of glass with its name below. The end
 * button is the same thing as a wide red pill.
 */
@SuppressLint("ViewConstructor")
public class CallActionButton extends View {

    public static final int SIZE_DP = 64;
    public static final int HEIGHT_DP = 94;
    public static final int END_COLOR = 0xFFD2483B;
    public static final int LABEL_COLOR = 0x99FFFFFF;
    public static final float LABEL_SIZE_DP = 12.5f;
    public static final float PRESSED_SCALE = 0.94f;

    private static final int PILL_WIDTH_DP = 140, PILL_HEIGHT_DP = 58;
    private static final int GLYPH_DP = 27;

    /** The pane behind a round button: a film that thickens towards a lit edge. */
    public static class Pane {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GlassRim rim = new GlassRim();
        private final RectF rect = new RectF();
        private float shaderRadius;

        public Pane() {
            edge.setStyle(Paint.Style.STROKE);
            edge.setColor(0x1FFFFFFF);
        }

        public void draw(Canvas canvas, float cx, float cy, float r) {
            if (r <= 0f) {
                return;
            }
            if (shaderRadius != r) {
                shaderRadius = r;
                fill.setShader(new RadialGradient(0, 0, r,
                    new int[] {0x26FFFFFF, 0x26FFFFFF, 0x45FFFFFF}, new float[] {0f, 0.76f, 1f}, Shader.TileMode.CLAMP));
            }
            canvas.save();
            canvas.translate(cx, cy);
            canvas.drawCircle(0, 0, r, fill);
            canvas.restore();
            final float width = dpf2(1f);
            edge.setStrokeWidth(width);
            canvas.drawCircle(cx, cy, r - width / 2f, edge);
            rect.set(cx - r, cy - r, cx + r, cy + r);
            rim.draw(canvas, rect, 0x80FFFFFF, width);
        }
    }

    public int animationDelay;

    private final boolean pill;
    private final Drawable glyph;
    private final String label;
    private CharSequence shownLabel;
    private final Pane pane = new Pane();
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlassRim pillRim = new GlassRim();
    private final RectF pillRect = new RectF();
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator pressAnimator;
    private float press;

    public CallActionButton(Context context, int iconRes, String label, boolean pill) {
        super(context);
        this.pill = pill;
        this.label = label;
        glyph = context.getResources().getDrawable(iconRes).mutate();
        glyph.setColorFilter(new PorterDuffColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN));
        labelPaint.setTextSize(dpf2(LABEL_SIZE_DP));
        labelPaint.setColor(LABEL_COLOR);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(label);
        setClickable(true);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(HEIGHT_DP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        shownLabel = TextUtils.ellipsize(label, labelPaint, w - dp(4), TextUtils.TruncateAt.END);
        final float cx = w / 2f, cy = dp(SIZE_DP) / 2f;
        final float pw = Math.min(w - dp(8), dp(PILL_WIDTH_DP)), ph = dp(PILL_HEIGHT_DP);
        pillRect.set(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f);
        // brighter along the top and bottom, where the light bends into the edge
        pillPaint.setShader(new LinearGradient(0, pillRect.top, 0, pillRect.bottom,
            new int[] {0xFFE4604F, 0xFFC94D3D, END_COLOR, 0xFFE8604E}, new float[] {0f, 0.1f, 0.88f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void setPressed(boolean pressed) {
        if (pressed != isPressed()) {
            if (pressAnimator != null) {
                pressAnimator.cancel();
            }
            pressAnimator = ValueAnimator.ofFloat(press, pressed ? 1f : 0f);
            pressAnimator.addUpdateListener(a -> {
                press = (float) a.getAnimatedValue();
                invalidate();
            });
            pressAnimator.setDuration(pressed ? 120 : 260);
            pressAnimator.setInterpolator(pressed ? CubicBezierInterpolator.EASE_OUT : CubicBezierInterpolator.EASE_OUT_BACK);
            pressAnimator.start();
        }
        super.setPressed(pressed);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float cx = getWidth() / 2f, cy = dp(SIZE_DP) / 2f;
        final float scale = 1f - (1f - PRESSED_SCALE) * press;
        canvas.save();
        canvas.scale(scale, scale, cx, cy);
        if (pill) {
            canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillPaint);
            pillRim.draw(canvas, pillRect, 0x8CFFB4A6, dpf2(1f));
        } else {
            pane.draw(canvas, cx, cy, dp(SIZE_DP) / 2f);
        }
        final int half = dp(pill ? 36 : GLYPH_DP) / 2;
        glyph.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
        glyph.draw(canvas);
        canvas.restore();
        if (shownLabel != null) {
            canvas.drawText(shownLabel, 0, shownLabel.length(), cx, dp(SIZE_DP + 8) + dpf2(LABEL_SIZE_DP), labelPaint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }
}
