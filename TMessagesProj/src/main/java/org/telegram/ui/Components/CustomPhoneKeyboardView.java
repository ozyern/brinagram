package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextPaint;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.GestureDetectorCompat;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

public class CustomPhoneKeyboardView extends ViewGroup {
    public final static int KEYBOARD_HEIGHT_DP = 230;

    private final static int SIDE_PADDING = 10, BUTTON_PADDING = 6;

    private final ImageView backButton;
    private EditText editText;
    private final View[] views = new View[12];

    private View viewToFindFocus;

    private boolean pinLayout;

    private boolean dispatchBackWhenEmpty;
    private boolean runningLongClick;
    private final Runnable onBackButton = () -> {
        checkFindEditText();
        if (editText == null || editText.length() == 0 && !dispatchBackWhenEmpty) return;

        try {
            HapticEngine.play(HapticTier.SOFT_TAP);
            playSoundEffect(SoundEffectConstants.CLICK);
        } catch (Exception ignore) {}
        editText.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
        editText.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));

        if (runningLongClick) {
            postDelayed(this.onBackButton, 50);
        }
    };

    private boolean postedLongClick;
    private final Runnable detectLongClick = () -> {
        postedLongClick = false;
        runningLongClick = true;
        onBackButton.run();
    };

    public CustomPhoneKeyboardView(Context context) {
        super(context);
        setClipChildren(false);

        for (int i = 0; i < 11; i++) {
            if (i == 9) continue;

            String symbols;
            switch (i) {
                default:
                case 0:
                    symbols = "";
                    break;
                case 1:
                    symbols = "ABC";
                    break;
                case 2:
                    symbols = "DEF";
                    break;
                case 3:
                    symbols = "GHI";
                    break;
                case 4:
                    symbols = "JKL";
                    break;
                case 5:
                    symbols = "MNO";
                    break;
                case 6:
                    symbols = "PQRS";
                    break;
                case 7:
                    symbols = "TUV";
                    break;
                case 8:
                    symbols = "WXYZ";
                    break;
                case 10:
                    symbols = "+";
                    break;
            }
            String num = String.valueOf(i != 10 ? i + 1 : 0);
            views[i] = new NumberButtonView(context, num, symbols);
            views[i].setOnClickListener(v -> {
                checkFindEditText();
                if (editText == null) return;

                HapticEngine.play(HapticTier.SOFT_TAP);
                if (editText instanceof EditTextBoldCursor) {
                    ((EditTextBoldCursor) editText).setTextWatchersSuppressed(true, false);
                }

                Editable text = editText.getText();
                int newSelection = editText.getSelectionEnd() == editText.length() ? -1 : editText.getSelectionStart() + num.length();
                if (editText.getSelectionStart() != -1 && editText.getSelectionEnd() != -1) {
                    editText.setText(text.replace(editText.getSelectionStart(), editText.getSelectionEnd(), num));
                    editText.setSelection(newSelection == -1 ? editText.length() : newSelection);
                } else {
                    editText.setText(num);
                    editText.setSelection(editText.length());
                }

                if (editText instanceof EditTextBoldCursor) {
                    ((EditTextBoldCursor) editText).setTextWatchersSuppressed(false, true);
                }
            });
            addView(views[i]);
        }

        GestureDetectorCompat backDetector = setupBackButtonDetector(context);
        backButton = new ImageView(context) {
            @SuppressLint("ClickableViewAccessibility")
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN && !isEnabled()) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    if (postedLongClick || runningLongClick) {
                        postedLongClick = false;
                        runningLongClick = false;
                        removeCallbacks(detectLongClick);
                        removeCallbacks(onBackButton);
                    }
                }
                super.onTouchEvent(event);
                return backDetector.onTouchEvent(event);
            }
        };
        backButton.setImageResource(R.drawable.msg_clear_input);
        backButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        int pad = dp(11);
        backButton.setPadding(pad, pad, pad, pad);
        backButton.setOnClickListener(v -> {});
        addView(views[11] = backButton);

        for (int a = 0; a < views.length; a++) {
            final View v = views[a];
            if (v == null) continue;
            ScaleStateListAnimator.apply(v, -0.1f, 1.4f);
            v.setBackground(getButtonDrawable(a));
        }
    }

    public static int getPinHeightDp() {
        final int px = org.telegram.ui.Components.glass.PinLayout.keypadHeight(
            org.telegram.messenger.AndroidUtilities.displaySize.x,
            org.telegram.ui.Components.glass.PinLayout.estimatedScreenHeight());
        return (int) Math.ceil(px / org.telegram.messenger.AndroidUtilities.density);
    }

    /** Space left between the last row of keys and the bottom of the pin keypad. */
    public static int getPinFreeBottom() {
        final int width = org.telegram.messenger.AndroidUtilities.displaySize.x;
        final int screenHeight = org.telegram.ui.Components.glass.PinLayout.estimatedScreenHeight() + org.telegram.messenger.AndroidUtilities.navigationBarHeight;
        final int keys = (int) (org.telegram.ui.Components.glass.PinLayout.KEY_SIZE * width)
            + org.telegram.ui.Components.glass.PinLayout.rowStep(width, screenHeight) * 3;
        return dp(getPinHeightDp()) - dp(org.telegram.ui.Components.glass.PinLayout.KEYPAD_TOP_INSET_DP) - keys;
    }

    public void setPinLayout(boolean value) {
        if (pinLayout == value) {
            return;
        }
        pinLayout = value;
        updateColors();
        requestLayout();
    }

    private boolean backButtonShown = true;
    private final android.view.ViewTreeObserver.OnPreDrawListener backButtonUpdater = () -> {
        updateBackButton();
        return true;
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(backButtonUpdater);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getViewTreeObserver().removeOnPreDrawListener(backButtonUpdater);
    }

    private void updateBackButton() {
        final boolean show = !isPinLayoutActive() || hasSomethingToDelete();
        if (show != backButtonShown) {
            backButtonShown = show;
            backButton.setEnabled(show);
            backButton.animate().cancel();
            backButton.animate().alpha(show ? 1f : 0f).setDuration(160).start();
        }
    }

    private boolean hasSomethingToDelete() {
        if (dispatchBackWhenEmpty) {
            return true;
        }
        final View focus = viewToFindFocus != null ? viewToFindFocus.findFocus() : null;
        final EditText field = focus instanceof EditText ? (EditText) focus : editText;
        if (field == null) {
            return false;
        }
        if (field.getParent() instanceof org.telegram.ui.CodeFieldContainer) {
            return !((org.telegram.ui.CodeFieldContainer) field.getParent()).getCode().isEmpty();
        }
        return field.length() > 0;
    }

    private boolean isPinLayoutActive() {
        return pinLayout && org.telegram.ui.Components.glass.PinLayout.applies(getResources().getConfiguration());
    }

    private int pinKeySize() {
        return (int) (org.telegram.ui.Components.glass.PinLayout.KEY_SIZE * getWidth());
    }

    @Override
    public boolean canScrollHorizontally(int direction) {
        return true;
    }

    public void setDispatchBackWhenEmpty(boolean dispatchBackWhenEmpty) {
        this.dispatchBackWhenEmpty = dispatchBackWhenEmpty;
    }

    private GestureDetectorCompat setupBackButtonDetector(Context context) {
        int touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        return new GestureDetectorCompat(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                if (postedLongClick) {
                    removeCallbacks(detectLongClick);
                }
                postedLongClick = true;
                postDelayed(detectLongClick, 200);
                onBackButton.run();
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
                if ((postedLongClick || runningLongClick) && (Math.abs(distanceX) >= touchSlop || Math.abs(distanceY) >= touchSlop)) {
                    postedLongClick = false;
                    runningLongClick = false;
                    removeCallbacks(detectLongClick);
                    removeCallbacks(onBackButton);
                }
                return false;
            }
        });
    }

    public void setViewToFindFocus(View viewToFindFocus) {
        this.viewToFindFocus = viewToFindFocus;
    }

    public void checkFindEditText() {
        if (editText == null && viewToFindFocus != null) {
            View focus = viewToFindFocus.findFocus();
            if (focus instanceof EditText) {
                editText = (EditText) focus;
            }
        }
    }

    public void setEditText(EditText editText) {
        this.editText = editText;
        dispatchBackWhenEmpty = false;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (isPinLayoutActive()) {
            // The height is an estimate of the screen; measuring from the bottom can push the first row out.
            final int screenHeight = getRootView().getHeight() > 0 ? getRootView().getHeight() : org.telegram.ui.Components.glass.PinLayout.estimatedScreenHeight();
            final int keySize = pinKeySize();
            final int topInset = dp(org.telegram.ui.Components.glass.PinLayout.KEYPAD_TOP_INSET_DP);
            final int fittingStep = (getHeight() - topInset - keySize - dp(4)) / 3;
            final int rowStep = Math.min(org.telegram.ui.Components.glass.PinLayout.rowStep(getWidth(), screenHeight), fittingStep);
            final int columnStep = (int) (org.telegram.ui.Components.glass.PinLayout.COLUMN_STEP * getWidth());
            final int firstRowCenter = topInset + keySize / 2;
            for (int i = 0; i < views.length; i++) {
                if (views[i] == null) continue;
                final int cx = getWidth() / 2 + (i % 3 - 1) * columnStep;
                final int cy = firstRowCenter + i / 3 * rowStep;
                views[i].layout(cx - keySize / 2, cy - keySize / 2, cx + keySize / 2, cy + keySize / 2);
            }
            return;
        }
        int btnWidth = (getWidth() - dp(SIDE_PADDING * 2 + BUTTON_PADDING * 2)) / 3;
        int btnHeight = (getHeight() - dp(SIDE_PADDING * 3 + BUTTON_PADDING * 2)) / 4;

        for (int i = 0; i < views.length; i++) {
            int rowX = i % 3, rowY = i / 3;
            int left = rowX * (btnWidth + dp(BUTTON_PADDING)) + dp(SIDE_PADDING);
            int top = rowY * (btnHeight + dp(BUTTON_PADDING)) + dp(SIDE_PADDING);
            if (views[i] != null) {
                views[i].layout(left, top, left + btnWidth, top + btnHeight);
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));

        if (isPinLayoutActive()) {
            final int keySpec = MeasureSpec.makeMeasureSpec((int) (org.telegram.ui.Components.glass.PinLayout.KEY_SIZE * getMeasuredWidth()), MeasureSpec.EXACTLY);
            for (View v : views) {
                if (v != null) {
                    v.measure(keySpec, keySpec);
                }
            }
            return;
        }

        int btnWidth = (getWidth() - dp(SIDE_PADDING * 2 + BUTTON_PADDING * 2)) / 3;
        int btnHeight = (getHeight() - dp(SIDE_PADDING * 3 + BUTTON_PADDING * 2)) / 4;

        for (View v : views) {
            if (v != null) {
                v.measure(MeasureSpec.makeMeasureSpec(btnWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(btnHeight, MeasureSpec.EXACTLY));
            }
        }
    }

    private Drawable getButtonDrawable(int index) {
        if (index == 11) {
            return Theme.createSimpleSelectorRoundRectDrawable(dp(pinLayout ? 40 : 28), 0, ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 24));
        }
        final boolean dark = ColorUtils.calculateLuminance(Theme.getColor(Theme.key_windowBackgroundWhite)) < 0.5f;
        if (pinLayout && org.telegram.ui.Components.glass.PinLayout.applies(getResources().getConfiguration())) {
            return new org.telegram.ui.Components.glass.PinKeyDrawable(dark);
        }
        return new android.graphics.drawable.InsetDrawable(
            new org.telegram.ui.Components.glass.GlassPillDrawable().setDark(dark),
            dp(2), dp(2), dp(2), dp(2));
    }

    public void updateColors() {
        backButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        final boolean pinKeys = isPinLayoutActive();
        backButton.setImageResource(pinKeys ? R.drawable.brina_pin_delete : R.drawable.msg_clear_input);
        backButton.setScaleType(pinKeys ? ImageView.ScaleType.CENTER : ImageView.ScaleType.FIT_CENTER);
        for (int a = 0; a < views.length; a++) {
            View v = views[a];
            if (v != null) {
                v.setBackground(getButtonDrawable(a));

                if (v instanceof NumberButtonView) {
                    ((NumberButtonView) v).setPinStyle(pinLayout && org.telegram.ui.Components.glass.PinLayout.applies(getResources().getConfiguration()));
                    ((NumberButtonView) v).updateColors();
                }
            }
        }
    }

    private final static class NumberButtonView extends View {
        private final TextPaint numberTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint symbolsTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final String mNumber;
        private final String mSymbols;
        private final Rect rect = new Rect();
        private boolean pinStyle;

        private void setPinStyle(boolean value) {
            pinStyle = value;
            numberTextPaint.setTextSize(dp(value ? org.telegram.ui.Components.glass.PinLayout.DIGIT_SP : 26));
            numberTextPaint.setTypeface(value ? org.telegram.messenger.AndroidUtilities.bold() : android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
            invalidate();
        }

        public NumberButtonView(Context context, String number, String symbols) {
            super(context);
            mNumber = number;
            mSymbols = symbols;

            numberTextPaint.setTextSize(dp(26));
            numberTextPaint.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
            symbolsTextPaint.setTextSize(dp(9.5f));
            symbolsTextPaint.setTypeface(org.telegram.messenger.AndroidUtilities.bold());
            symbolsTextPaint.setLetterSpacing(0.18f);

            updateColors();
        }

        private void updateColors() {
            numberTextPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            symbolsTextPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float symbolsWidth = symbolsTextPaint.measureText(mSymbols);
            float numberWidth = numberTextPaint.measureText(mNumber);

            numberTextPaint.getTextBounds(mNumber, 0, mNumber.length(), rect);
            float textOffsetNumber = rect.height() / 2f;
            symbolsTextPaint.getTextBounds(mSymbols, 0, mSymbols.length(), rect);
            float textOffsetSymbols = rect.height() / 2f;

            final boolean hasSymbols = !pinStyle && mSymbols.length() > 0;
            final float numberY = getHeight() / 2f + textOffsetNumber - (hasSymbols ? dp(5) : 0);
            canvas.drawText(mNumber, getWidth() / 2f - numberWidth / 2f, numberY, numberTextPaint);
            if (hasSymbols) {
                canvas.drawText(mSymbols, getWidth() / 2f - symbolsWidth / 2f, numberY + dp(4) + textOffsetSymbols * 2, symbolsTextPaint);
            }
        }
    }
}
