package org.telegram.ui.Brinagram.motion;

import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;

/** Lets a finger pick up a selection thumb and carry it along its track. */
public final class ThumbScrubber {

    public interface Track {
        int getSegmentCount();

        /** In the coordinates of the events given to the scrubber, before any scrolling. False while the segment is not laid out. */
        boolean getSegment(int index, RectF out);

        int getSelectedSegment();

        /** An overflowing track still scrolls when it is dragged anywhere but on the thumb. */
        boolean isOverflowing();

        boolean canScrub();

        void onScrubStart();

        /** @param position 1.5 is halfway between the second and the third segment */
        void onScrub(float position);

        void onScrubEnd(int index, boolean changed);
    }

    /** Below one, so that the thumb is claimed before a pager around it claims the same drag. */
    private static final float EAGER = 0.7f;

    private final View host;
    private final Track track;
    private final ThumbDragPhysics physics;
    private final RectF a = new RectF(), b = new RectF();
    private final int slop;
    private float downX, downY, grip, offset;
    private boolean tracking, onThumb, scrubbing;
    private int crossed;

    public ThumbScrubber(@NonNull View host, @NonNull ThumbDragPhysics physics, @NonNull Track track) {
        this.host = host;
        this.physics = physics;
        this.track = track;
        slop = Math.round(ViewConfiguration.get(host.getContext()).getScaledTouchSlop() * EAGER);
    }

    /**
     * @param offset how far the content of the host is scrolled
     * @return true once the finger carries the thumb; the caller must then keep other views from handling the touch
     */
    public boolean onTouch(MotionEvent event, float offset) {
        this.offset = offset;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                scrubbing = false;
                onThumb = false;
                tracking = track.canScrub() && track.getSegmentCount() > 1 && track.getSegment(track.getSelectedSegment(), a);
                if (tracking) {
                    onThumb = downX + offset >= a.left && downX + offset <= a.right;
                    if (onThumb) {
                        physics.hold();
                        host.invalidate();
                    }
                }
                return false;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!scrubbing) {
                    letGo();
                }
                return scrubbing;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) {
                    return false;
                }
                if (!scrubbing) {
                    final float dx = Math.abs(event.getX() - downX), dy = Math.abs(event.getY() - downY);
                    if (dy > slop && dy > dx) {
                        letGo();
                        return false;
                    }
                    if (dx <= slop) {
                        return false;
                    }
                    if (!onThumb && track.isOverflowing() || !track.canScrub() || !fitRange()) {
                        letGo();
                        return false;
                    }
                    scrubbing = true;
                    crossed = track.getSelectedSegment();
                    grip = onThumb ? physics.x() - (event.getX() + offset) : 0f;
                    if (host.getParent() != null) {
                        host.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    physics.hold();
                    track.onScrubStart();
                }
                move(event.getX() + offset + grip);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                final boolean carried = scrubbing;
                letGo();
                if (carried) {
                    final int from = track.getSelectedSegment();
                    final int to = event.getActionMasked() == MotionEvent.ACTION_CANCEL ? from : crossed;
                    track.onScrubEnd(to, to != from);
                }
                return carried;
        }
        return scrubbing;
    }

    /** A list inside the host may take over the touch without the host hearing of it again, except here. */
    public void afterDispatch(MotionEvent event) {
        final int action = event.getActionMasked();
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && !scrubbing) {
            letGo();
        }
    }

    private void letGo() {
        if (physics.isHeld()) {
            physics.release();
            host.invalidate();
        }
        tracking = scrubbing = onThumb = false;
    }

    private boolean fitRange() {
        if (!track.getSegment(0, a) || !track.getSegment(track.getSegmentCount() - 1, b)) {
            return false;
        }
        physics.setRange(a.centerX(), b.centerX());
        return true;
    }

    private void move(float x) {
        final int last = track.getSegmentCount() - 1;
        if (!track.getSegment(0, a)) {
            return;
        }
        float position = 0f, width = a.width(), previous = a.centerX();
        if (x > previous) {
            position = last;
            for (int i = 1; i <= last; i++) {
                if (!track.getSegment(i, b)) {
                    position = i - 1;
                    break;
                }
                width = b.width();
                if (x < b.centerX()) {
                    final float t = (x - previous) / Math.max(1f, b.centerX() - previous);
                    position = i - 1 + t;
                    width = a.width() + (b.width() - a.width()) * t;
                    break;
                }
                previous = b.centerX();
                a.set(b);
            }
        }
        physics.drag(x, width);
        final int nearest = Math.round(position);
        if (nearest != crossed) {
            crossed = nearest;
            HapticEngine.play(HapticTier.MICRO_TICK);
        }
        track.onScrub(position);
        host.invalidate();
    }
}
