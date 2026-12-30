package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;

import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.VideoMode;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.glass.GlassSegmentedControl;

import java.util.ArrayList;
import java.util.List;

/** Resolution and frame rate, as far as this lens goes. */
@SuppressLint("ViewConstructor")
final class CameraFormatPopover extends LinearLayout {

    private final GlassSegmentedControl size, rate;
    private final Runnable changed;
    private final List<Integer> heights = new ArrayList<>(), rates = new ArrayList<>();
    private Lens lens;
    private boolean open;

    CameraFormatPopover(Context context, Runnable changed) {
        super(context);
        this.changed = changed;
        setOrientation(VERTICAL);
        setPadding(0, dp(6), 0, dp(8));
        setClickable(true);
        final GradientDrawable film = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xFF222226, CameraStyle.PANEL});
        film.setCornerRadius(dp(26));
        film.setStroke(1, CameraStyle.EDGE);
        setBackground(film);
        size = new GlassSegmentedControl(context, 16, CameraStyle.DARK).setTitle(getString(R.string.BrinaCameraSize)).setOnSelected(i -> {
            CameraPrefs.set(CameraPrefs.VIDEO_HEIGHT, heights.get(i));
            fillRates(true);
            changed.run();
        });
        rate = new GlassSegmentedControl(context, 16, CameraStyle.DARK).setTitle(getString(R.string.BrinaCameraRate)).setOnSelected(i -> {
            CameraPrefs.set(CameraPrefs.VIDEO_FPS, rates.get(i));
            changed.run();
        });
        addView(size, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        addView(rate, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        setVisibility(INVISIBLE);
    }

    void setLens(Lens lens) {
        this.lens = lens;
        heights.clear();
        for (VideoMode mode : lens.videoModes) {
            if (!heights.contains(mode.height)) {
                heights.add(mode.height);
            }
        }
        final String[] names = new String[heights.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = VideoMode.sizeLabel(heights.get(i));
        }
        size.setLabels(names);
        final VideoMode now = current();
        size.select(now == null ? -1 : heights.indexOf(now.height), false);
        fillRates(false);
    }

    private VideoMode current() {
        return lens.videoMode(CameraPrefs.get(CameraPrefs.VIDEO_HEIGHT), CameraPrefs.get(CameraPrefs.VIDEO_FPS));
    }

    private void fillRates(boolean animated) {
        final VideoMode now = current();
        rates.clear();
        if (now == null) {
            return;
        }
        for (VideoMode mode : lens.videoModes) {
            if (mode.height == now.height) {
                rates.add(mode.fps);
            }
        }
        final String[] names = new String[rates.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = rates.get(i) + " fps";
        }
        rate.setLabels(names);
        rate.select(rates.indexOf(now.fps), animated);
    }

    boolean isOpen() {
        return open;
    }

    void setOpen(boolean open) {
        if (this.open == open) {
            return;
        }
        this.open = open;
        setPivotX(getWidth() - dp(80));
        setPivotY(0);
        if (open && getVisibility() != VISIBLE) {
            setScaleX(0.7f);
            setScaleY(0.7f);
            setAlpha(0f);
        }
        setVisibility(VISIBLE);
        animate().cancel();
        final MotionTokens spring = open ? MotionTokens.MORPH : MotionTokens.EXIT;
        animate().scaleX(open ? 1f : 0.8f).scaleY(open ? 1f : 0.8f).alpha(open ? 1f : 0f).setDuration(spring.duration()).setInterpolator(spring.interpolator()).withEndAction(open ? null : () -> setVisibility(INVISIBLE)).start();
    }
}
