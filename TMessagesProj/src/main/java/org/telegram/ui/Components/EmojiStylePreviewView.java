package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.glass.ServiceCapsule;

/** A channel post with reactions, views and time in the chosen emoji style. */
public class EmojiStylePreviewView extends View implements NotificationCenter.NotificationCenterDelegate {

    private static final String[] REACTIONS = {"\uD83D\uDD25", "\uD83D\uDE0D", "\u2764"};
    private static final String[] COUNTS = {"3", "2", "4"};
    private static final int CHOSEN = 1;
    private static final String VIEWS = "137", TIME = "5:07 PM";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Drawable[] emoji = new Drawable[REACTIONS.length];
    private final Drawable eye;

    public EmojiStylePreviewView(Context context) {
        super(context);
        eye = context.getResources().getDrawable(R.drawable.brina_views).mutate();
        for (int i = 0; i < emoji.length; i++) {
            emoji[i] = Emoji.getEmojiDrawable(REACTIONS[i]);
        }
        text.setFontFeatureSettings("tnum");
        setContentDescription(getString(R.string.BrinaEmojiStyle));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(132));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.emojiLoaded);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final int bubble = Theme.getColor(Theme.key_chat_inBubble) | 0xFF000000;
        final boolean dark = AndroidUtilities.computePerceivedBrightness(bubble) < 0.72f;
        final int accent = Theme.getColor(Theme.key_chat_inReactionButtonBackground);

        rect.set(dp(16), dp(14), getWidth() - dp(16), getHeight() - dp(14));
        paint.setColor(bubble);
        canvas.drawRoundRect(rect, dp(18), dp(18), paint);
        ServiceCapsule.drawRim(canvas, rect, dp(18), dark, 1f);

        text.setTypeface(null);
        text.setTextSize(dp(16));
        text.setColor(Theme.getColor(Theme.key_chat_messageTextIn));
        canvas.drawText(getString(R.string.BrinaEmojiSample), dp(30), dp(42), text);

        text.setTypeface(AndroidUtilities.bold());
        text.setTextSize(dp(12));
        float x = dp(28);
        for (int i = 0; i < emoji.length; i++) {
            final boolean chosen = i == CHOSEN;
            rect.set(x, dp(56), x + dp(44) + text.measureText(COUNTS[i]), dp(84));
            paint.setColor(ServiceCapsule.reactionFill(dark, chosen, accent));
            canvas.drawRoundRect(rect, dp(14), dp(14), paint);
            ServiceCapsule.drawReactionRim(canvas, rect, dp(14), dark, chosen, accent, 1f);
            if (emoji[i] != null) {
                emoji[i].setBounds((int) x + dp(10), dp(60), (int) x + dp(30), dp(80));
                emoji[i].setAlpha(255);
                emoji[i].draw(canvas);
            }
            text.setColor(ServiceCapsule.reactionInk(dark, chosen, accent));
            canvas.drawText(COUNTS[i], x + dp(34), dp(74.3f), text);
            x = rect.right + dp(6);
        }

        text.setTypeface(null);
        text.setColor(Theme.getColor(Theme.key_chat_inTimeText));
        final float baseline = dp(106), middle = baseline - text.getTextSize() * 0.36f;
        final float timeX = getWidth() - dp(30) - text.measureText(TIME), viewsX = timeX - dp(10) - text.measureText(VIEWS);
        canvas.drawText(TIME, timeX, baseline, text);
        canvas.drawText(VIEWS, viewsX, baseline, text);
        canvas.drawCircle(timeX - dp(5), middle, dpf2(0.9f), text);
        eye.setColorFilter(Theme.getColor(Theme.key_chat_inViews), android.graphics.PorterDuff.Mode.SRC_IN);
        eye.setBounds((int) (viewsX - dp(17)), (int) (middle - dp(5)), (int) (viewsX - dp(3)), (int) (middle + dp(5)));
        eye.draw(canvas);
    }
}
