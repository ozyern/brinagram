package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.glass.BrinaWordmarkDrawable;

/** The picture at the top of the About page: two folded ribbons of light seen through a lens. */
public final class AboutHeroView extends View {

    private static final int[] NIGHT = {0xFF120A08, 0xFF3A1D14, 0xFFF8E8CF, 0xFFE07A4C, 0xFFD2243F, 0xFF5B1030};
    private static final int[] DAY = {0xFF3E86D8, 0xFF76B5F3, 0xFFFFFFFF, 0xFFBFE0FF, 0xFFFF9FB4, 0xFFD2243F};
    private static final float CORNER_DP = 28f, INSET_DP = 16f;

    private final BrinaWordmarkDrawable wordmark = new BrinaWordmarkDrawable(30);
    private final Paint back = new Paint(Paint.ANTI_ALIAS_FLAG), upper = new Paint(Paint.ANTI_ALIAS_FLAG), lower = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lens = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), veil = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path card = new Path(), upperFold = new Path(), lowerFold = new Path();
    private final int[] palette;
    private final String version, footer;
    private float lensX, lensY, lensRadius;

    public AboutHeroView(Context context, boolean powder, String version, String footer) {
        super(context);
        palette = powder ? DAY : NIGHT;
        this.version = version;
        this.footer = footer;
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM));
        edge.setStyle(Paint.Style.STROKE);
        setContentDescription(version + ", " + footer);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.min(width - dp(INSET_DP) * 2, dp(380)) + dp(INSET_DP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float left = dp(INSET_DP), right = w - left, height = h - dp(INSET_DP), width = right - left;
        card.rewind();
        card.addRoundRect(left, 0, right, height, dpf2(CORNER_DP), dpf2(CORNER_DP), Path.Direction.CW);

        upperFold.rewind();
        upperFold.moveTo(left, height * 0.40f);
        upperFold.cubicTo(left + width * 0.30f, height * 0.52f, left + width * 0.48f, height * 0.72f, left + width * 0.74f, height * 0.68f);
        upperFold.cubicTo(left + width * 0.88f, height * 0.66f, left + width * 0.95f, height * 0.62f, right, height * 0.58f);
        upperFold.lineTo(right, height * 0.26f);
        upperFold.cubicTo(left + width * 0.78f, height * 0.14f, left + width * 0.52f, height * 0.30f, left + width * 0.34f, height * 0.18f);
        upperFold.cubicTo(left + width * 0.20f, height * 0.09f, left + width * 0.10f, height * 0.10f, left, height * 0.14f);
        upperFold.close();

        lowerFold.rewind();
        lowerFold.moveTo(left, height * 0.76f);
        lowerFold.cubicTo(left + width * 0.18f, height * 0.58f, left + width * 0.38f, height * 0.62f, left + width * 0.56f, height * 0.74f);
        lowerFold.cubicTo(left + width * 0.74f, height * 0.86f, left + width * 0.88f, height * 0.90f, right, height * 0.94f);
        lowerFold.lineTo(right, height);
        lowerFold.lineTo(left, height);
        lowerFold.close();

        back.setShader(new LinearGradient(left, 0, right, height, palette[0], palette[1], Shader.TileMode.CLAMP));
        upper.setShader(new LinearGradient(left, height * 0.1f, right, height * 0.7f,
            new int[] {palette[5], palette[4], palette[3], palette[2]}, new float[] {0f, 0.38f, 0.74f, 1f}, Shader.TileMode.CLAMP));
        lower.setShader(new LinearGradient(left, height * 0.6f, right, height,
            new int[] {palette[3], palette[4], palette[5]}, new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        lensX = left + width * 0.66f;
        lensY = height * 0.56f;
        lensRadius = width * 0.38f;
        lens.setShader(new RadialGradient(lensX, lensY, lensRadius,
            new int[] {0x00FFFFFF, 0x0AFFFFFF, 0x3DFFFFFF}, new float[] {0f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        edge.setStrokeWidth(dpf2(1f));
        edge.setShader(new LinearGradient(lensX, lensY - lensRadius, lensX, lensY + lensRadius, 0x99FFFFFF, 0x0DFFFFFF, Shader.TileMode.CLAMP));
        veil.setShader(new RadialGradient(w / 2f, height * 0.44f, width * 0.5f, 0x59000000, 0, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float height = getHeight() - dp(INSET_DP), cx = getWidth() / 2f;
        canvas.save();
        canvas.clipPath(card);
        canvas.drawPaint(back);
        canvas.drawPath(upperFold, upper);
        canvas.drawPath(lowerFold, lower);
        canvas.drawCircle(lensX, lensY, lensRadius, lens);
        canvas.drawCircle(lensX, lensY, lensRadius, edge);
        canvas.drawPaint(veil);

        final int w = wordmark.getIntrinsicWidth(), h = wordmark.getIntrinsicHeight();
        final int top = Math.round(height * 0.38f - h / 2f);
        wordmark.setBounds(Math.round(cx - w / 2f), top, Math.round(cx + w / 2f), top + h);
        wordmark.draw(canvas);
        text.setTextSize(dpf2(17));
        canvas.drawText(version, cx, top + h + dpf2(26), text);
        text.setTextSize(dpf2(15));
        canvas.drawText(footer, cx, height * 0.86f, text);
        canvas.restore();
    }
}
