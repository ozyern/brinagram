package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import org.telegram.ui.Brinagram.motion.ThumbScrubber;
import org.telegram.ui.Components.glass.RefractiveThumbRenderer;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

public class BottomPagerTabs extends View {

    private final Theme.ResourcesProvider resourcesProvider;
    private final Tab[] tabs;

    protected class Tab {
        final int i;
        final RLottieDrawable drawable;
        final Drawable ripple;

        final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        final StaticLayout layout;
        final float layoutWidth, layoutLeft;

        final RectF clickRect = new RectF();

        public int customEndFrameMid;
        public int customEndFrameEnd;
        public boolean customFrameInvert;

        public Tab customFrameInvert() {
            this.customFrameInvert = true;
            return this;
        }

        public Tab(int i, int resId, int endFrameMid, int endFrameEnd, CharSequence text) {
            this.i = i;

            customEndFrameMid = endFrameMid;
            customEndFrameEnd = endFrameEnd;

            drawable = new RLottieDrawable(resId, dp(29), dp(29));
            drawable.setMasterParent(BottomPagerTabs.this);
            drawable.setAllowDecodeSingleFrame(true);
            drawable.setPlayInDirectionOfCustomEndFrame(true);
            drawable.setAutoRepeat(0);

            paint.setTypeface(AndroidUtilities.bold());
            paint.setTextSize(dp(12));
            paint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            layout = new StaticLayout(text, paint, AndroidUtilities.displaySize.x, Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
            layoutWidth = layout.getLineCount() > 0 ? layout.getLineWidth(0) : 0;
            layoutLeft = layout.getLineCount() > 0 ? layout.getLineLeft(0) : 0;

            ripple = Theme.createSelectorDrawable(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), .1f), Theme.RIPPLE_MASK_ROUNDRECT_6DP, dp(16));
        }

        private boolean active;
        public void setActive(boolean active, boolean animated) {
            if (customFrameInvert) {
                active = !active;
            }
            if (this.active == active) {
                return;
            }

            if (tabs[i].customEndFrameMid != 0) {
                if (active) {
                    drawable.setCustomEndFrame(customEndFrameMid);
                    if (drawable.getCurrentFrame() >= customEndFrameEnd - 2) {
                        drawable.setCurrentFrame(0, false);
                    }
                    if (drawable.getCurrentFrame() <= customEndFrameMid) {
                        drawable.start();
                    } else {
                        drawable.setCurrentFrame(customEndFrameMid);
                    }
                } else {
                    if (drawable.getCurrentFrame() >= customEndFrameMid - 1) {
                        drawable.setCustomEndFrame(customEndFrameEnd - 1);
                        drawable.start();
                    } else {
                        drawable.setCustomEndFrame(0);
                        drawable.setCurrentFrame(0);
                    }
                }
            } else if (active) {
                drawable.setCurrentFrame(0);
                if (animated) {
                    drawable.start();
                }
            }
            this.active = active;
        }

        private int drawableColor = -1;
        public void setColor(int color) {
            paint.setColor(color);
            if (drawableColor != color) {
                drawable.setColorFilter(new PorterDuffColorFilter(drawableColor = color, PorterDuff.Mode.SRC_IN));
            }
        }
    }

    private final RefractiveThumbRenderer thumb = new RefractiveThumbRenderer(this).setTrackHeight(dp(36));
    private final RefractiveThumbRenderer.Content content = this::drawTabs;
    private final RectF segment = new RectF(), nextSegment = new RectF();
    private final ThumbScrubber scrubber = new ThumbScrubber(this, thumb.physics, new ThumbScrubber.Track() {
        @Override
        public int getSegmentCount() {
            return tabs.length;
        }

        @Override
        public boolean getSegment(int index, RectF out) {
            return segmentOf(index, out);
        }

        @Override
        public int getSelectedSegment() {
            return value;
        }

        @Override
        public boolean isOverflowing() {
            return false;
        }

        @Override
        public boolean canScrub() {
            return isEnabled() && !scrolling;
        }

        @Override
        public void onScrubStart() {}

        @Override
        public void onScrub(float position) {}

        @Override
        public void onScrubEnd(int index, boolean changed) {
            if (changed && onTabClick != null) {
                onTabClick.run(index);
            }
        }
    });

    private boolean segmentOf(int index, RectF out) {
        final float full = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) tabs.length, half = Math.min(dp(64), full) / 2f;
        final float center = getPaddingLeft() + full * (index + 0.5f);
        out.set(center - half, dp(9), center + half, dp(9 + 32));
        return full > 0f;
    }

    private float progress;
    private int value;

    private boolean scrolling;

    public BottomPagerTabs(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;

        tabs = createTabs();

        setPadding(dp(12), 0, dp(12), 0);

        setProgress(0, false);
    }

    public Tab[] createTabs() {
        return new Tab[0];
    }

    public void setScrolling(boolean scrolling) {
        if (this.scrolling == scrolling) {
            return;
        }
        this.scrolling = scrolling;
        invalidate();
    }

    public void setProgress(float progress) {
        setProgress(progress, true);
    }

    private void setProgress(float progress, boolean animated) {
        this.value = Math.round(this.progress = Utilities.clamp(progress, tabs.length, 0));
        for (int i = 0; i < tabs.length; ++i) {
            tabs[i].setActive(Math.abs(value - i) < (tabs[i].active ? .25f : .35f), animated);
        }
        invalidate();
    }

    private Utilities.Callback<Integer> onTabClick;

    public void setOnTabClick(Utilities.Callback<Integer> listener) {
        onTabClick = listener;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        canvas.drawColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));

        canvas.drawRect(0, 0, getWidth(), AndroidUtilities.getShadowHeight(), Theme.dividerPaint);

        final int from = Math.min(tabs.length - 1, (int) progress);
        segmentOf(from, segment);
        if (scrolling && progress > from && segmentOf(Math.min(tabs.length - 1, from + 1), nextSegment)) {
            AndroidUtilities.lerp(segment, nextSegment, progress - from, segment);
            thumb.follow(segment.left, segment.top, segment.right, segment.bottom);
        } else {
            segmentOf(Math.min(tabs.length - 1, value), segment);
            thumb.glide(segment.left, segment.top, segment.right, segment.bottom);
        }
        thumb.draw(canvas, AndroidUtilities.computePerceivedBrightness(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider)) < 0.5f, 1f, content);
    }

    private void drawTabs(Canvas canvas) {
        final int tabFullWidth = (getWidth() - getPaddingLeft() - getPaddingRight()) / tabs.length;
        final int tabWidth = Math.min(dp(64), tabFullWidth);
        for (int i = 0; i < tabs.length; ++i) {
            Tab tab = tabs[i];
            final int x = getPaddingLeft() + i * tabFullWidth;
            tab.clickRect.set(x, 0, x + tabFullWidth, getHeight());

            float t = 1f - Math.min(1, Math.abs(progress - i));
            tab.setColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText6, resourcesProvider), Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), t));

            AndroidUtilities.rectTmp2.set(
                    (int) (tab.clickRect.centerX() - tabWidth / 2f),
                    dp(9),
                    (int) (tab.clickRect.centerX() + tabWidth / 2f),
                    dp(9 + 32)
            );
            tab.ripple.setBounds(AndroidUtilities.rectTmp2);
            tab.ripple.draw(canvas);

            final int drawableSize = dp(29);
            AndroidUtilities.rectTmp2.set(
                    (int) (tab.clickRect.centerX() - drawableSize / 2f),
                    (int) (dpf2(24.66f) - drawableSize / 2f),
                    (int) (tab.clickRect.centerX() + drawableSize / 2f),
                    (int) (dpf2(24.66f) + drawableSize / 2f)
            );

            tab.drawable.setBounds(AndroidUtilities.rectTmp2);
            tab.drawable.draw(canvas);

            canvas.save();
            canvas.translate(tab.clickRect.centerX() - tab.layoutWidth / 2f - tab.layoutLeft, dp(50) - tab.layout.getHeight() / 2f);
            tab.layout.draw(canvas);
            canvas.restore();
        }
    }

    private boolean touchDown;
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (scrubber.onTouch(event, 0f)) {
            for (Tab tab : tabs) {
                tab.ripple.setState(new int[] {});
            }
            touchDown = false;
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            touchDown = true;
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_MOVE) {
            int index = -1;
            final float x = event.getX();
            for (int i = 0; i < tabs.length; ++i) {
                if (tabs[i].clickRect.left < x && tabs[i].clickRect.right > x) {
                    if (event.getAction() != MotionEvent.ACTION_UP) {
                        if (touchDown) {
                            tabs[i].ripple.setState(new int[]{});
                        }
                        tabs[i].ripple.setState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled});
                    }
                    index = i;
                    break;
                }
            }
            for (int i = 0; i < tabs.length; ++i) {
                if (i != index || event.getAction() == MotionEvent.ACTION_UP) {
                    tabs[i].ripple.setState(new int[] {});
                }
            }
            if (index >= 0 && value != index && onTabClick != null) {
                onTabClick.run(index);
            }
            touchDown = false;
        } else if (event.getAction() == MotionEvent.ACTION_CANCEL) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                for (int i = 0; i < tabs.length; ++i) {
                    tabs[i].ripple.setState(new int[] {});
                }
            }
            touchDown = false;
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(
                MeasureSpec.getSize(widthMeasureSpec),
                dp(64) + AndroidUtilities.getShadowHeight()
        );
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        for (int i = 0; i < tabs.length; ++i) {
            if (tabs[i].ripple == who) {
                return true;
            }
        }
        return super.verifyDrawable(who);
    }
}