package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

/** A small chat that follows the appearance settings as they change. */
public class LookPreviewView extends View {

    private static final int HEIGHT_DP = 212;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final Shader avatar;

    public LookPreviewView(Context context) {
        super(context);
        avatar = new LinearGradient(0, 0, 0, dp(48), 0xFFFFA85C, 0xFFFF5C8A, Shader.TileMode.CLAMP);
        setContentDescription(getString(R.string.BrinaLookPreview));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(HEIGHT_DP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        clip.rewind();
        clip.addRoundRect(0, 0, w, h, dp(20), dp(20), Path.Direction.CW);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        canvas.save();
        canvas.clipPath(clip);
        drawBackground(canvas);
        drawHeader(canvas);
        drawBubble(canvas, getString(R.string.BrinaLookIn), dp(76), false);
        drawBubble(canvas, getString(R.string.BrinaLookOut), dp(140), true);
        canvas.restore();
    }

    private void drawBackground(Canvas canvas) {
        final Drawable wallpaper = BrinaConfig.plainChatBackground ? null : Theme.getCachedWallpaperNonBlocking();
        if (wallpaper == null) {
            canvas.drawColor(Theme.isCurrentThemeDark() ? 0xFF000000 : 0xFFFFFFFF);
            return;
        }
        wallpaper.setBounds(0, 0, getWidth(), getWidth() * 2);
        wallpaper.draw(canvas);
    }

    private void drawHeader(Canvas canvas) {
        final boolean dark = Theme.isCurrentThemeDark();
        rect.set(dp(12), dp(12), getWidth() - dp(12), dp(60));
        paint.setColor(dark ? 0xF21C1C1E : 0xF2FFFFFF);
        paint.setShadowLayer(dp(8), 0, dp(1), 0x24000000);
        canvas.drawRoundRect(rect, dp(24), dp(24), paint);
        paint.clearShadowLayer();

        canvas.save();
        canvas.translate(dp(18), dp(18));
        paint.setColor(0xFFFFFFFF);
        paint.setShader(avatar);
        final float r = BrinaConfig.avatarRadius(18);
        canvas.drawRoundRect(0, 0, dp(36), dp(36), r, r, paint);
        paint.setShader(null);
        text.setTypeface(AndroidUtilities.bold());
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(dp(16));
        text.setColor(0xFFFFFFFF);
        canvas.drawText("B", dp(18), dp(23.5f), text);
        canvas.restore();

        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(dp(15));
        text.setColor(dark ? 0xFFFFFFFF : 0xFF000000);
        canvas.drawText(getString(R.string.AppName), dp(64), dp(34), text);
        text.setTypeface(null);
        text.setTextSize(dp(12));
        text.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        canvas.drawText(getString(R.string.Online), dp(64), dp(50), text);
    }

    private void drawBubble(Canvas canvas, String message, float top, boolean out) {
        text.setTypeface(null);
        text.setTextSize(dp(15));
        final float width = text.measureText(message);
        final boolean time = BrinaConfig.showMessageTime;
        final float w = width + dp(28) + (time ? dp(42) : 0), h = dp(40);
        final float left = out ? getWidth() - dp(16) - w : dp(16);
        rect.set(left, top, left + w, top + h);
        paint.setColor(Theme.getColor(out ? Theme.key_chat_outBubble : Theme.key_chat_inBubble));
        canvas.drawRoundRect(rect, dp(20), dp(20), paint);
        if (!out) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 0.08f));
            canvas.drawRoundRect(rect, dp(20), dp(20), paint);
            paint.setStyle(Paint.Style.FILL);
        }
        final int ink = Theme.getColor(out ? Theme.key_chat_messageTextOut : Theme.key_chat_messageTextIn);
        text.setColor(ink);
        canvas.drawText(message, left + dp(14), top + dp(25.5f), text);
        if (time) {
            text.setTextSize(dp(11));
            text.setColor(Theme.multAlpha(ink, 0.6f));
            canvas.drawText("10:24", left + dp(14) + width + dp(10), top + dp(27), text);
        }
    }
}
