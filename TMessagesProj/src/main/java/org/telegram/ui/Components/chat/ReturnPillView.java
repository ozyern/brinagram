package org.telegram.ui.Components.chat;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** Offers the way back after a jump to a replied or pinned message. */
@SuppressLint("ViewConstructor")
public class ReturnPillView extends TextView {

    public static final int HEIGHT_DP = 52;
    private static final int SHADOW_DP = 6;

    private boolean shown;

    public ReturnPillView(Context context, BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider colors, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        final BlurredBackgroundDrawable glass = factory.create(this, colors);
        glass.setPadding(dp(SHADOW_DP));
        glass.setRadius(dp((HEIGHT_DP - SHADOW_DP * 2) / 2f));
        setBackground(glass);
        final int color = Theme.getColor(Theme.key_glass_defaultText, resourcesProvider);
        final Drawable arrow = context.getResources().getDrawable(R.drawable.msg_reply_small).mutate();
        arrow.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        setCompoundDrawablesWithIntrinsicBounds(arrow, null, null, null);
        setCompoundDrawablePadding(dp(6));
        setTextColor(color);
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        setTypeface(AndroidUtilities.bold());
        setGravity(Gravity.CENTER);
        setSingleLine();
        setPadding(dp(SHADOW_DP + 14), dp(SHADOW_DP), dp(SHADOW_DP + 16), dp(SHADOW_DP));
        setText(getString(R.string.BrinaReturnToMessage));
        ScaleStateListAnimator.apply(this, 0.04f, 1.4f);
        setVisibility(GONE);
        setAlpha(0f);
    }

    public void show(boolean show) {
        if (shown == show) {
            return;
        }
        shown = show;
        animate().cancel();
        if (show) {
            setVisibility(VISIBLE);
            setScaleX(0.85f);
            setScaleY(0.85f);
        }
        animate().alpha(show ? 1f : 0f).scaleX(show ? 1f : 0.85f).scaleY(show ? 1f : 0.85f)
            .setDuration(show ? 320 : 180)
            .setInterpolator(show ? CubicBezierInterpolator.EASE_OUT_BACK : CubicBezierInterpolator.DEFAULT)
            .withEndAction(() -> {
                if (!shown) {
                    setVisibility(GONE);
                }
            });
    }

    public boolean isShowing() {
        return shown;
    }
}
