package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import androidx.core.graphics.ColorUtils;
import android.graphics.drawable.GradientDrawable;
import org.telegram.ui.Components.glass.SmokedGlass;
import org.telegram.ui.Components.glass.GlassFieldDrawable;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.AnimatedLinearLayout;
import org.telegram.ui.Components.AvatarsImageView;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.glass.TouchGlow;

import java.util.ArrayList;

public class DialogsHintCell extends FrameLayout {

    private static final int BADGE_DP = 34;
    private static final int MIN_HEIGHT_DP = 56;

    private final LinearLayout parentView;
    public final AnimatedEmojiSpan.TextViewEmojis titleView;
    public final LinkSpanDrawable.LinksTextView messageView;
    private final ImageView chevronView;
    private final ImageView closeView;
    private final ImageView iconView;
    private final TextView actionView;
    public final BackupImageView imageView;
    private final AvatarsImageView avatarsImageView;
    private final TouchGlow glow;
    private final int touchSlop;

    private OnClickListener closeListener;
    private SpringAnimation swipeSpring;
    private VelocityTracker velocityTracker;
    private float downX, downY, dragStart;
    private boolean dragging;

    public boolean titleIsError;

    private int iconLight, iconDark;

    public DialogsHintCell(@NonNull Context context) {
        super(context);
        setWillNotDraw(false);
        setPadding(dp(11), dp(8), dp(9), dp(8));
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        glow = new TouchGlow(this, 0xFFFFFFFF, false);

        avatarsImageView = new AvatarsImageView(context, false);
        avatarsImageView.setStepFactor(46f / 81f);
        avatarsImageView.setVisibility(View.GONE);
        avatarsImageView.setCount(0);

        imageView = new BackupImageView(context);
        imageView.setVisibility(View.GONE);

        iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.CENTER);
        iconView.setVisibility(View.GONE);

        final int side = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
        final LinearLayout contentView = new LinearLayout(context);
        contentView.setOrientation(LinearLayout.VERTICAL);

        titleView = new AnimatedEmojiSpan.TextViewEmojis(context);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        titleView.setTypeface(AndroidUtilities.semibold());
        titleView.setMaxLines(2);
        titleView.setGravity(side);
        contentView.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        messageView = new LinkSpanDrawable.LinksTextView(context);
        messageView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        messageView.setLetterSpacing(-0.01f);
        messageView.setEllipsize(TextUtils.TruncateAt.END);
        messageView.setMaxLines(3);
        messageView.setGravity(side);
        contentView.addView(messageView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 1, 0, 0));

        NotificationCenter.listenEmojiLoading(titleView);
        NotificationCenter.listenEmojiLoading(messageView);

        actionView = new TextView(context);
        actionView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        actionView.setTypeface(AndroidUtilities.semibold());
        actionView.setGravity(Gravity.CENTER);
        actionView.setSingleLine(true);
        actionView.setPadding(dp(12), 0, dp(12), 0);
        actionView.setVisibility(View.GONE);
        ScaleStateListAnimator.apply(actionView, 0.04f, 1.4f);

        chevronView = new ImageView(context);
        chevronView.setImageResource(R.drawable.brina_chevron);
        chevronView.setScaleType(ImageView.ScaleType.CENTER);
        chevronView.setScaleX(LocaleController.isRTL ? -1 : 1);

        closeView = new ImageView(context);
        closeView.setImageResource(R.drawable.ic_close_white);
        closeView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closeView.setPadding(dp(6), dp(6), dp(6), dp(6));
        closeView.setContentDescription(LocaleController.getString(R.string.Close));
        closeView.setVisibility(GONE);
        ScaleStateListAnimator.apply(closeView, 0.08f, 1.4f);

        parentView = new LinearLayout(context);
        parentView.setOrientation(LinearLayout.HORIZONTAL);
        parentView.setGravity(Gravity.CENTER_VERTICAL);
        parentView.setClipChildren(false);
        addItem(iconView, BADGE_DP, BADGE_DP, 0, 10);
        addItem(imageView, BADGE_DP, BADGE_DP, 0, 10);
        addItem(avatarsImageView, 0, BADGE_DP, 0, 10);
        final LinearLayout.LayoutParams contentParams = LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 0, 0, 0, 0);
        parentView.addView(contentView, LocaleController.isRTL ? 0 : -1, contentParams);
        addItem(actionView, LayoutHelper.WRAP_CONTENT, 30, 6, 0);
        addItem(chevronView, 24, 24, 6, 0);
        addItem(closeView, 26, 26, 5, 0);
        addView(parentView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));

        setClipToPadding(false);
        setClipChildren(false);
        updateColors();
    }

    private void addItem(View view, int width, int height, int start, int end) {
        final boolean rtl = LocaleController.isRTL;
        parentView.addView(view, rtl ? 0 : -1, LayoutHelper.createLinear(width, height, Gravity.CENTER_VERTICAL, rtl ? end : start, 0, rtl ? start : end, 0));
    }

    public void updateColors() {
        final int text = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), gray = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
        titleView.setTextColor(titleIsError ? Theme.getColor(Theme.key_text_RedBold) : text);
        messageView.setTextColor(gray);
        messageView.setLinkTextColor(Theme.getColor(Theme.key_chat_messageLinkIn));
        chevronView.setColorFilter(gray, PorterDuff.Mode.SRC_IN);
        final boolean dark = Theme.isCurrentThemeDark();
        closeView.setColorFilter(dark ? SmokedGlass.CLOSE_GLYPH : gray, PorterDuff.Mode.SRC_IN);
        closeView.setBackground(dark ? new GlassFieldDrawable(dp(13), SmokedGlass.CLOSE_FILL, true, 0f) : GlassFieldDrawable.field(dp(13), false));
        actionView.setTextColor(0xFFFFFFFF);
        final GlassFieldDrawable action = new GlassFieldDrawable(dp(15), Theme.getColor(Theme.key_featuredStickers_addButton), true, 1f);
        actionView.setBackground(dark ? action.setDomed() : action);
        updateIcon();
    }

    public void setIcon(int resId, int lightColor, int darkColor) {
        iconView.setImageResource(resId);
        iconLight = lightColor;
        iconDark = darkColor;
        updateIcon();
        iconView.setVisibility(View.VISIBLE);
    }

    private void updateIcon() {
        if (iconLight == 0) {
            return;
        }
        final boolean dark = Theme.isCurrentThemeDark();
        final int color = dark ? iconDark : iconLight;
        if (dark) {
            iconView.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
            final GradientDrawable medallion = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {ColorUtils.blendARGB(color, 0xFFFFFFFF, 0.24f), ColorUtils.blendARGB(color, 0xFF000000, 0.08f)});
            medallion.setShape(GradientDrawable.OVAL);
            iconView.setBackground(medallion);
        } else {
            iconView.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            iconView.setBackground(Theme.createRoundRectDrawable(dp(BADGE_DP / 2f), Theme.multAlpha(color, 0.14f)));
        }
    }

    /** The card has its own icon, so an emoji that closes the title would repeat it. */
    public static CharSequence withoutTrailingEmoji(CharSequence title) {
        int end = title.length();
        while (end > 0) {
            final int code = Character.codePointBefore(title, end);
            final boolean decoration = Character.isWhitespace(code) || code == 0xFE0F || code == 0x200D || code >= 0x1F000 || Character.getType(code) == Character.OTHER_SYMBOL;
            if (!decoration) {
                break;
            }
            end -= Character.charCount(code);
        }
        return end == 0 ? title : title.subSequence(0, end);
    }

    public void setAction(CharSequence text) {
        actionView.setText(text);
        actionView.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
        actionView.setOnClickListener(v -> performClick());
        chevronView.setVisibility(View.GONE);
    }

    public void setAvatars(int currentAccount, ArrayList<TLRPC.User> users) {
        final int count = Math.min(3, users == null ? 0 : users.size());
        final boolean updated = count != avatarsImageView.avatarsDrawable.count;
        if (count <= 1) {
            avatarsImageView.setAvatarsTextSize(dp(22));
            avatarsImageView.setSize(dp(BADGE_DP));
        } else {
            avatarsImageView.setAvatarsTextSize(dp(20));
            avatarsImageView.setSize(dp(30));
        }
        avatarsImageView.setCount(count);
        avatarsImageView.setVisibility(count <= 0 ? View.GONE : View.VISIBLE);
        avatarsImageView.getLayoutParams().width = count <= 1 ? dp(BADGE_DP) : dp(30 + 18 * (count - 1));
        if (updated) parentView.requestLayout();
        if (users != null) {
            for (int i = 0; i < 3; ++i) {
                avatarsImageView.setObject(i, currentAccount, i >= users.size() ? null : users.get(i));
            }
        }
        avatarsImageView.commitTransition(false);
    }

    public void clear() {
        setAvatars(UserConfig.selectedAccount, null);
        iconView.setVisibility(View.GONE);
        actionView.setVisibility(View.GONE);
        imageView.setVisibility(View.GONE);
        imageView.clearImage();
    }

    public void showImage() {
        imageView.setVisibility(View.VISIBLE);
    }

    public void setText(CharSequence title, CharSequence subtitle) {
        setText(title, subtitle, true, false);
    }

    public void setText(CharSequence title, CharSequence subtitle, boolean showChevron, boolean error) {
        titleIsError = error;
        titleView.setVisibility(TextUtils.isEmpty(title) ? GONE : VISIBLE);
        titleView.setText(title);
        titleView.setCompoundDrawables(null, null, null, null);
        messageView.setText(subtitle);
        chevronView.setVisibility(showChevron ? VISIBLE : GONE);
        closeView.setVisibility(GONE);
        closeListener = null;
        updateColors();
    }

    public void setOnCloseListener(OnClickListener closeListener) {
        this.closeListener = closeListener;
        chevronView.setVisibility(GONE);
        closeView.setVisibility(VISIBLE);
        closeView.setOnClickListener(closeListener);
    }

    @Override
    public void setOnClickListener(@Nullable OnClickListener l) {
        super.setOnClickListener(v -> {
            if (getAlpha() > .5f && l != null)
                l.onClick(v);
        });
    }

    private View swipeTarget() {
        final ViewParent parent = getParent();
        return parent instanceof AnimatedLinearLayout && ((AnimatedLinearLayout) parent).getEntriesCount() == 1 ? (View) parent : this;
    }

    private boolean trackDrag(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                dragging = false;
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                }
                velocityTracker = VelocityTracker.obtain();
                if (closeListener != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                final float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                if (!dragging && closeListener != null) {
                    if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                        getParent().requestDisallowInterceptTouchEvent(false);
                    } else if (Math.abs(dx) > touchSlop) {
                        dragging = true;
                        if (swipeSpring != null) {
                            swipeSpring.cancel();
                        }
                        dragStart = swipeTarget().getTranslationX() - dx;
                    }
                }
                break;
        }
        if (velocityTracker != null) {
            final MotionEvent raw = MotionEvent.obtain(event);
            raw.setLocation(event.getRawX(), event.getRawY());
            velocityTracker.addMovement(raw);
            raw.recycle();
        }
        return dragging;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return trackDrag(event) || super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (getAlpha() < .5f) {
            return false;
        }
        final boolean wasDragging = dragging;
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN || velocityTracker == null) {
            trackDrag(event);
        }
        if (!dragging) {
            glow.onTouch(event);
            return super.onTouchEvent(event);
        }
        if (!wasDragging) {
            final MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            glow.onTouch(cancel);
            super.onTouchEvent(cancel);
            cancel.recycle();
        }
        final View target = swipeTarget();
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            target.setTranslationX(dragStart + event.getRawX() - downX);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            velocityTracker.computeCurrentVelocity(1000);
            settle(target, velocityTracker.getXVelocity(), action == MotionEvent.ACTION_CANCEL);
            dragging = false;
        }
        return true;
    }

    private void settle(View target, float velocity, boolean cancelled) {
        final float x = target.getTranslationX();
        final boolean away = !cancelled && (Math.abs(x) > target.getWidth() * 0.35f || Math.abs(velocity) > dp(700) && velocity * x > 0);
        final float end = away ? Math.signum(x) * target.getWidth() : 0;
        swipeSpring = new SpringAnimation(target, DynamicAnimation.TRANSLATION_X, end);
        swipeSpring.getSpring().setStiffness(420f).setDampingRatio(away ? 1f : 0.78f);
        swipeSpring.setStartVelocity(velocity);
        final OnClickListener listener = closeListener;
        swipeSpring.addEndListener((animation, canceled, value, v) -> {
            if (away && !canceled) {
                if (listener != null) {
                    listener.onClick(closeView);
                }
                // The parent keeps drawing the row until its collapse animation ends.
                AndroidUtilities.runOnUIThread(() -> target.setTranslationX(0), 400);
            }
        });
        swipeSpring.start();
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        glow.draw(canvas, dp(22));
        super.dispatchDraw(canvas);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (swipeSpring != null) {
            swipeSpring.cancel();
        }
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        glow.release();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        if (getMeasuredHeight() < dp(MIN_HEIGHT_DP)) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(MIN_HEIGHT_DP), MeasureSpec.EXACTLY));
        }
    }
}
