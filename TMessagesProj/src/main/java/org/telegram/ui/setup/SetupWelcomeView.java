package org.telegram.ui.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;

@SuppressLint("ViewConstructor")
public final class SetupWelcomeView extends FrameLayout {

    public final SetupButton next;
    public final TextView language;
    private final Greeting hello;
    private final TextView line;
    private final SetupLinesView drawing;

    public SetupWelcomeView(@NonNull Context context, @NonNull Runnable onNext, @NonNull Runnable onLanguage) {
        super(context);
        setClipChildren(false);
        final int top = SetupStyle.statusBarDp(), bottom = SetupStyle.navigationBarDp();

        drawing = new SetupLinesView(context);
        addView(drawing, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 220, Gravity.CENTER_VERTICAL));

        hello = new Greeting(context);
        addView(hello, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 56, Gravity.TOP, SetupStyle.GREETING_SIDE, Math.max(SetupStyle.GREETING_TOP, top + 56), SetupStyle.GREETING_SIDE, 0));

        line = new TextView(context);
        line.setText(LocaleController.getString(R.string.BrinaWelcomeQuote));
        line.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        line.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        line.setTextColor(SetupStyle.summary());
        addView(line, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, SetupStyle.GREETING_SIDE, Math.max(SetupStyle.GREETING_TOP, top + 56) + 60, SetupStyle.GREETING_SIDE, 0));

        next = new SetupButton(context, true, true);
        next.setContentDescription(LocaleController.getString(R.string.Next));
        next.setOnClickListener(v -> onNext.run());
        addView(next, LayoutHelper.createFrame(SetupStyle.ARROW_WIDTH, SetupStyle.ARROW_HEIGHT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, 0, SetupStyle.ARROW_BOTTOM + bottom));

        language = new TextView(context);
        language.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        language.setTypeface(AndroidUtilities.bold());
        language.setTextColor(SetupStyle.title());
        language.setGravity(Gravity.CENTER);
        language.setSingleLine(true);
        language.setPadding(AndroidUtilities.dp(18), 0, AndroidUtilities.dp(18), 0);
        language.setBackground(new SetupCardDrawable(18));
        final LocaleController.LocaleInfo info = LocaleController.getInstance().getCurrentLocaleInfo();
        language.setText(info != null && info.name != null ? info.name : LocaleController.getString(R.string.Language));
        language.setContentDescription(LocaleController.getString(R.string.Language) + ", " + language.getText());
        ScaleStateListAnimator.apply(language, .04f, 1.4f);
        language.setOnClickListener(v -> onLanguage.run());
        addView(language, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, 0, 32 + bottom));
    }

    public void play(long delay) {
        hello.write(delay);
        drawing.play(delay + 350);
        final View[] rising = {line, next, language};
        for (int i = 0; i < rising.length; i++) {
            final View view = rising[i];
            view.animate().cancel();
            if (!SharedConfig.animationsEnabled()) {
                view.setAlpha(1f);
                view.setTranslationY(0);
                continue;
            }
            view.setAlpha(0f);
            view.setTranslationY(AndroidUtilities.dp(18));
            view.animate().alpha(1f).translationY(0f).setStartDelay(delay + 420 + 90L * i).setDuration(560).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        }
    }

    public void stop() {
        drawing.stop();
        hello.animate().cancel();
    }

    private static final class Greeting extends View {
        private static final float LETTER_FADE = 2.2f;
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final String text = LocaleController.getString(R.string.BrinaSetupHello);
        private final float[] widths = new float[text.length()];
        private final float width;
        private float written = text.length() + LETTER_FADE;
        private android.animation.ValueAnimator animator;

        Greeting(Context context) {
            super(context);
            paint.setTextSize(AndroidUtilities.dp(40));
            paint.setTypeface(AndroidUtilities.bold());
            paint.setLetterSpacing(-0.01f);
            paint.setColor(SetupStyle.title());
            paint.getTextWidths(text, widths);
            float sum = 0;
            for (float w : widths) {
                sum += w;
            }
            width = sum;
            setContentDescription(text);
        }

        void write(long delay) {
            if (animator != null) {
                animator.cancel();
            }
            if (!SharedConfig.animationsEnabled()) {
                return;
            }
            written = 0f;
            invalidate();
            animator = android.animation.ValueAnimator.ofFloat(0f, text.length() + LETTER_FADE);
            animator.setStartDelay(delay);
            animator.setDuration(90L * text.length() + 220);
            animator.setInterpolator(null);
            animator.addUpdateListener(a -> {
                written = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            final float baseline = getHeight() / 2f - (paint.ascent() + paint.descent()) / 2f;
            float x = LocaleController.isRTL ? getWidth() - width : 0f;
            final int alpha = paint.getAlpha();
            if (written >= text.length() + LETTER_FADE || LocaleController.isRTL) {
                // Joined scripts must be drawn as a single run.
                paint.setAlpha((int) (alpha * Math.min(1f, written / text.length())));
                canvas.drawText(text, x, baseline, paint);
            } else {
                for (int i = 0; i < widths.length; i++) {
                    final float shown = Math.max(0f, Math.min(1f, (written - i) / LETTER_FADE));
                    paint.setAlpha((int) (alpha * shown));
                    canvas.drawText(text, i, i + 1, x, baseline + AndroidUtilities.dp(6) * (1f - shown), paint);
                    x += widths[i];
                }
            }
            paint.setAlpha(alpha);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (animator != null) {
                animator.cancel();
            }
        }
    }
}
