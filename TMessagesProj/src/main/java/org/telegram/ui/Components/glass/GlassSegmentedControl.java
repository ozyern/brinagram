package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.motion.ThumbScrubber;
import org.telegram.ui.Components.IntSeekBarAccessibilityDelegate;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.Arrays;

/** A row of choices of which one is taken, by tapping it or by carrying the thumb over to it. */
@SuppressLint("ViewConstructor")
public class GlassSegmentedControl extends View implements ThumbScrubber.Track {

    static {
        UItem.UItemFactory.setup(new Factory());
    }

    private static final int TRACK_DP = 40, INSET_DP = 3, ROOM_DP = 10, TITLE_DP = 34, LABEL_PADDING_DP = 9;
    private static final int LABEL_DP = 14, LABEL_LEAST_DP = 11;

    private final Theme.ResourcesProvider resourcesProvider;
    private final RefractiveThumbRenderer thumb = new RefractiveThumbRenderer(this).setTrackHeight(dp(TRACK_DP));
    private final ThumbScrubber scrubber = new ThumbScrubber(this, thumb.physics, this);
    private final RefractiveThumbRenderer.Content content = this::drawLabels;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG), titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF(), segment = new RectF();
    private final int side;
    private String[] labels = {}, fitted = {};
    private float[] edges = {0f}, widths = {};
    private String title;
    private int selected = -1;
    private boolean laidOut;
    private Utilities.Callback<Integer> onSelected;

    private final IntSeekBarAccessibilityDelegate accessibility = new IntSeekBarAccessibilityDelegate() {
        @Override
        protected int getProgress() {
            return Math.max(0, selected);
        }

        @Override
        protected void setProgress(int progress) {
            choose(progress, false);
        }

        @Override
        protected int getMaxValue() {
            return labels.length - 1;
        }

        @Override
        protected CharSequence getContentDescription(View host) {
            final String label = selected >= 0 && selected < labels.length ? labels[selected] : "";
            return title == null ? label : title + ", " + label;
        }
    };

    public GlassSegmentedControl(Context context, int sideDp, @Nullable Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        side = dp(sideDp);
        labelPaint.setTypeface(AndroidUtilities.semibold());
        titlePaint.setTextSize(dp(16));
        setFocusable(true);
    }

    public GlassSegmentedControl setOnSelected(Utilities.Callback<Integer> onSelected) {
        this.onSelected = onSelected;
        return this;
    }

    public GlassSegmentedControl setTitle(@Nullable String title) {
        if (!TextUtils.equals(this.title, title)) {
            this.title = title;
            requestLayout();
        }
        return this;
    }

    public GlassSegmentedControl setLabels(String... labels) {
        if (!Arrays.equals(this.labels, labels)) {
            this.labels = labels;
            fitted = new String[labels.length];
            widths = new float[labels.length];
            edges = new float[labels.length + 1];
            laidOut = false;
            requestLayout();
            invalidate();
        }
        return this;
    }

    /** @param index -1 when none of the choices is taken */
    public GlassSegmentedControl select(int index, boolean animated) {
        final boolean shown = selected >= 0;
        selected = index;
        thumb.setVisible(index >= 0, animated);
        if (!animated && getSegment(index, segment)) {
            thumb.physics.snap(segment.centerX(), segment.width());
        } else if (animated && !shown) {
            laidOut = false;
        }
        invalidate();
        return this;
    }

    public int getSelected() {
        return selected;
    }

    private void choose(int index, boolean carried) {
        if (index < 0 || index >= labels.length || index == selected) {
            return;
        }
        select(index, true);
        if (onSelected != null) {
            onSelected.run(index);
        }
        if (!carried) {
            HapticEngine.play(HapticTier.TOGGLE_FLIP);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(TRACK_DP + ROOM_DP * 2 + (title == null ? 0 : TITLE_DP)));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final float y = getHeight() - dp(ROOM_DP);
        track.set(side, y - dp(TRACK_DP), getWidth() - side, y);
        fitLabels();
        laidOut = false;
    }

    private void fitLabels() {
        final int count = labels.length;
        if (count == 0) {
            return;
        }
        final float room = track.width() - dp(INSET_DP) * 2, padding = dp(LABEL_PADDING_DP) * 2;
        float total = 0f, widest = 0f;
        for (int size = LABEL_DP; size >= LABEL_LEAST_DP; size--) {
            labelPaint.setTextSize(dp(size));
            total = widest = 0f;
            for (int i = 0; i < count; i++) {
                widths[i] = labelPaint.measureText(labels[i]);
                total += widths[i] + padding;
                widest = Math.max(widest, widths[i] + padding);
            }
            if (total <= room) {
                break;
            }
        }
        final boolean equal = widest * count <= room;
        final float spare = (room - total) / count;
        edges[0] = track.left + dp(INSET_DP);
        for (int i = 0; i < count; i++) {
            final float width = equal ? room / count : widths[i] + padding + spare;
            edges[i + 1] = edges[i] + width;
            fitted[i] = widths[i] + padding > width + 1f ? TextUtils.ellipsize(labels[i], labelPaint, Math.max(0f, width - padding), TextUtils.TruncateAt.END).toString() : labels[i];
            widths[i] = labelPaint.measureText(fitted[i]);
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final boolean dark = AndroidUtilities.computePerceivedBrightness(color(Theme.key_windowBackgroundWhite)) < 0.5f;
        if (title != null) {
            titlePaint.setColor(color(Theme.key_windowBackgroundWhiteBlackText));
            canvas.drawText(title, side, dp(ROOM_DP + 18), titlePaint);
        }
        trackPaint.setColor(dark ? 0x14FFFFFF : 0x12000000);
        canvas.drawRoundRect(track, track.height() / 2f, track.height() / 2f, trackPaint);
        if (getSegment(selected, segment)) {
            if (!laidOut) {
                laidOut = true;
                thumb.physics.snap(segment.centerX(), segment.width());
            }
            thumb.glide(segment.left, segment.top, segment.right, segment.bottom);
        }
        thumb.step();
        thumb.drawRest(canvas, dark, 1f);
        thumb.drawRefracted(canvas, content);
        thumb.drawRim(canvas, dark);
    }

    private void drawLabels(Canvas canvas) {
        final int quiet = color(Theme.key_windowBackgroundWhiteGrayText2), strong = color(Theme.key_windowBackgroundWhiteBlackText);
        final float baseline = track.centerY() - (labelPaint.ascent() + labelPaint.descent()) / 2f;
        for (int i = 0; i < labels.length; i++) {
            final float center = (edges[i] + edges[i + 1]) / 2f;
            final float near = thumb.isVisible() ? Utilities.clamp01(1f - Math.abs(thumb.physics.x() - center) * 2f / Math.max(1f, edges[i + 1] - edges[i] + thumb.physics.width())) : 0f;
            labelPaint.setColor(ColorUtils.blendARGB(quiet, strong, near));
            canvas.drawText(fitted[i], center - widths[i] / 2f, baseline, labelPaint);
        }
    }

    private int color(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final boolean carried = scrubber.onTouch(event, 0f);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return track.contains(event.getX(), event.getY());
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP && !carried) {
            for (int i = 0; i < labels.length; i++) {
                if (event.getX() >= edges[i] && event.getX() < edges[i + 1]) {
                    choose(i, false);
                    break;
                }
            }
        }
        return true;
    }

    @Override
    public int getSegmentCount() {
        return labels.length;
    }

    @Override
    public boolean getSegment(int index, RectF out) {
        if (index < 0 || index >= labels.length || track.isEmpty()) {
            return false;
        }
        out.set(edges[index], track.top + dp(INSET_DP), edges[index + 1], track.bottom - dp(INSET_DP));
        return true;
    }

    @Override
    public int getSelectedSegment() {
        return selected;
    }

    @Override
    public boolean isOverflowing() {
        return false;
    }

    /** Lists mark rows without a click of their own as disabled, which says nothing about the control. */
    @Override
    public boolean canScrub() {
        return true;
    }

    @Override
    public void onScrubStart() {}

    @Override
    public void onScrub(float position) {}

    @Override
    public void onScrubEnd(int index, boolean changed) {
        choose(index, true);
        invalidate();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        accessibility.onInitializeAccessibilityNodeInfoInternal(this, info);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        return super.performAccessibilityAction(action, arguments) || accessibility.performAccessibilityActionInternal(this, action, arguments);
    }

    public static UItem asItem(int id, @Nullable String title, String[] labels, int selected, Utilities.Callback<Integer> onSelected) {
        final UItem item = UItem.ofFactory(Factory.class);
        item.id = id;
        item.text = title;
        item.object = labels;
        item.intValue = selected;
        item.object2 = onSelected;
        return item;
    }

    public static final class Factory extends UItem.UItemFactory<GlassSegmentedControl> {
        @Override
        public GlassSegmentedControl createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new GlassSegmentedControl(context, 18, resourcesProvider);
        }

        @SuppressWarnings("unchecked")
        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            final GlassSegmentedControl control = (GlassSegmentedControl) view;
            control.setOnSelected((Utilities.Callback<Integer>) item.object2);
            control.setTitle(item.text == null ? null : item.text.toString()).setLabels((String[]) item.object).select(item.intValue, false);
        }

        @Override
        public boolean isClickable() {
            return false;
        }

        @Override
        public boolean equals(UItem a, UItem b) {
            return a.id == b.id;
        }

        /** The control already shows its own choice; rebinding it would cut its glide short. */
        @Override
        public boolean contentsEquals(UItem a, UItem b) {
            return Arrays.equals((String[]) a.object, (String[]) b.object);
        }
    }
}
