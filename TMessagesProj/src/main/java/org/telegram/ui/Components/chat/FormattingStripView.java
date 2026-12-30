package org.telegram.ui.Components.chat;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.Editable;
import android.text.TextUtils;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextCaption;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** Formatting buttons above the composer. They act on the selection, or on the word at the cursor. */
@SuppressLint("ViewConstructor")
public class FormattingStripView extends FrameLayout {

    public static final int HEIGHT_DP = 52;
    public static final int SPACE_DP = 45;
    private static final int SHADOW_DP = 6;

    private final Utilities.Callback0Return<EditTextCaption> field;
    private final LinearLayout row;
    private final int color;

    public FormattingStripView(Context context, BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider colors, Theme.ResourcesProvider resourcesProvider, Utilities.Callback0Return<EditTextCaption> field) {
        super(context);
        this.field = field;
        color = Theme.getColor(Theme.key_glass_defaultText, resourcesProvider);

        final BlurredBackgroundDrawable glass = factory.create(this, colors);
        glass.setPadding(dp(SHADOW_DP));
        glass.setRadius(dp((HEIGHT_DP - SHADOW_DP * 2) / 2f));
        setBackground(glass);

        final HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.setHorizontalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(16));
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        row = new LinearLayout(context);
        row.setPadding(dp(4), 0, dp(4), 0);
        scroll.addView(row, new FrameLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT));
        addView(scroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, SHADOW_DP + 4, SHADOW_DP, SHADOW_DP + 4, SHADOW_DP));

        add(R.drawable.formatting_bold, R.string.Bold, e -> e.toggleStyleForSelection(TextStyleSpan.FLAG_STYLE_BOLD));
        add(R.drawable.formatting_italic, R.string.Italic, e -> e.toggleStyleForSelection(TextStyleSpan.FLAG_STYLE_ITALIC));
        add(R.drawable.formatting_code, R.string.Mono, e -> e.toggleStyleForSelection(TextStyleSpan.FLAG_STYLE_MONO));
        add(R.drawable.brina_code_block, R.string.BrinaCodeBlock, EditTextCaption::makeSelectedCodeBlock);
        add(R.drawable.formatting_spoiler, R.string.Spoiler, e -> e.toggleStyleForSelection(TextStyleSpan.FLAG_STYLE_SPOILER));
        add(R.drawable.formatting_quote, R.string.Quote, EditTextCaption::makeSelectedQuote);
        add(R.drawable.msg_link2, R.string.CreateLink, EditTextCaption::makeSelectedUrl);
        add(R.drawable.msg_clear, R.string.Regular, EditTextCaption::makeSelectedRegular);
    }

    private void add(int icon, int title, Utilities.Callback<EditTextCaption> action) {
        final ImageView button = new ImageView(getContext());
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setImageResource(icon);
        button.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        button.setContentDescription(getString(title));
        ScaleStateListAnimator.apply(button, 0.12f, 1.5f);
        button.setOnClickListener(v -> {
            final EditTextCaption edit = field.run();
            if (edit != null && selectWord(edit)) {
                HapticEngine.play(HapticTier.MICRO_TICK);
                action.run(edit);
            }
        });
        row.addView(button, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        button.setMinimumWidth(dp(42));
    }

    private static boolean selectWord(EditTextCaption edit) {
        final Editable text = edit.getText();
        int start = edit.getSelectionStart(), end = edit.getSelectionEnd();
        if (TextUtils.isEmpty(text) || start < 0 || end < 0) {
            return false;
        }
        if (start != end) {
            return true;
        }
        while (start > 0 && !Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }
        while (end < text.length() && !Character.isWhitespace(text.charAt(end))) {
            end++;
        }
        if (start == end) {
            return false;
        }
        edit.setSelection(start, end);
        return true;
    }
}
