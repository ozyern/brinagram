package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;
import java.util.List;

/** The drawer behind the six dots. It only holds what the current lens and mode can do. */
@SuppressLint("ViewConstructor")
final class CameraQuickPanelSheet extends FrameLayout {

    private static final int COLUMNS = 4;
    static final int[] SHAPES = {R.string.BrinaCameraRatio43, R.string.BrinaCameraRatio169, R.string.BrinaCameraRatio11, R.string.BrinaCameraRatioFull};
    static final int[] GRIDS = {R.string.BrinaCameraOff, R.string.BrinaCameraGridThirds, R.string.BrinaCameraGridGolden, R.string.BrinaCameraGridDiagonal};
    static final int[] TIMERS = {0, 3, 10};

    interface Changed {
        void run(String key);
    }

    private final class Tile extends LinearLayout {
        final CameraButton button;
        final TextView name, value;
        final Runnable update;

        Tile(int icon, int title, Runnable tap, Runnable update) {
            super(CameraQuickPanelSheet.this.getContext());
            this.update = update;
            setOrientation(VERTICAL);
            setClipChildren(false);
            button = new CameraButton(getContext(), true, 26).icon(icon, getString(title)).onClick(() -> {
                tap.run();
                refresh();
            });
            addView(button, LayoutHelper.createLinear(54, 54, Gravity.CENTER_HORIZONTAL));
            name = label(12, CameraStyle.STRONG);
            name.setText(getString(title));
            addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 2, 7, 2, 0));
            value = label(11, CameraStyle.QUIET);
            addView(value, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 2, 1, 2, 0));
        }

        private TextView label(int size, int color) {
            final TextView view = new TextView(getContext());
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            view.setTextColor(color);
            view.setGravity(Gravity.CENTER);
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
            view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            return view;
        }

        void show(boolean active, String now) {
            button.setActive(active);
            value.setText(now);
            button.setContentDescription(name.getText() + ", " + now);
        }
    }

    private final LinearLayout rows;
    private final List<Tile> tiles = new ArrayList<>();
    private final Changed changed;
    private final Runnable settings;
    private boolean open;
    private float downY;
    private VelocityTracker tracker;

    CameraQuickPanelSheet(Context context, Changed changed, Runnable settings) {
        super(context);
        this.changed = changed;
        this.settings = settings;
        final GradientDrawable film = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xFF222226, CameraStyle.PANEL});
        film.setCornerRadius(dp(28));
        film.setStroke(1, CameraStyle.EDGE);
        setBackground(film);
        rows = new LinearLayout(context);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setClipChildren(false);
        addView(rows, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 10, 20, 10, 18));
        setVisibility(INVISIBLE);
    }

    void build(Lens lens, boolean video) {
        rows.removeAllViews();
        tiles.clear();
        if (!video) {
            cycle(R.drawable.brina_cam_aspect, R.string.BrinaCameraRatio, CameraPrefs.RATIO, SHAPES.length, i -> getString(SHAPES[i]));
            cycle(R.drawable.brina_cam_timer, R.string.BrinaCameraTimer, CameraPrefs.TIMER, TIMERS.length, i -> i == 0 ? getString(R.string.BrinaCameraOff) : TIMERS[i] + " s");
            if (lens.hdrScene) {
                toggle(R.drawable.brina_cam_hdr, R.string.BrinaCameraHdr, CameraPrefs.HDR);
            }
        } else if (lens.steady()) {
            toggle(R.drawable.brina_cam_steady, R.string.BrinaCameraSteady, CameraPrefs.STEADY);
        }
        cycle(R.drawable.brina_cam_grid, R.string.BrinaCameraGrid, CameraPrefs.GRID, GRIDS.length, i -> getString(GRIDS[i]));
        toggle(R.drawable.brina_cam_level, R.string.BrinaCameraLevel, CameraPrefs.LEVEL);
        if (!video && lens.manual && lens.isoRange != null) {
            toggle(R.drawable.brina_cam_fast, R.string.BrinaCameraFastShutter, CameraPrefs.FAST_SHUTTER);
        }
        add(new Tile(R.drawable.brina_cam_gear, R.string.BrinaCameraSettings, settings, () -> {}));
        refresh();
    }

    private interface Name {
        String of(int value);
    }

    private void cycle(int icon, int title, String key, int count, Name name) {
        final Tile[] tile = new Tile[1];
        tile[0] = new Tile(icon, title, () -> {
            CameraPrefs.set(key, (CameraPrefs.get(key) + 1) % count);
            changed.run(key);
        }, () -> {
            final int now = Math.min(count - 1, CameraPrefs.get(key));
            tile[0].show(now != 0, name.of(now));
        });
        add(tile[0]);
    }

    private void toggle(int icon, int title, String key) {
        final Tile[] tile = new Tile[1];
        tile[0] = new Tile(icon, title, () -> {
            CameraPrefs.toggle(key);
            changed.run(key);
        }, () -> tile[0].show(CameraPrefs.is(key), getString(CameraPrefs.is(key) ? R.string.BrinaCameraOn : R.string.BrinaCameraOff)));
        add(tile[0]);
    }

    private void add(Tile tile) {
        LinearLayout row = (LinearLayout) rows.getChildAt(rows.getChildCount() - 1);
        if (tiles.size() % COLUMNS == 0) {
            row = new LinearLayout(getContext());
            row.setClipChildren(false);
            row.setWeightSum(COLUMNS);
            rows.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, tiles.isEmpty() ? 0 : 18, 0, 0));
        }
        tiles.add(tile);
        row.addView(tile, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
    }

    void refresh() {
        for (Tile tile : tiles) {
            tile.update.run();
        }
    }

    boolean isOpen() {
        return open;
    }

    void setTurn(int degrees) {
        for (Tile tile : tiles) {
            tile.button.setTurn(degrees);
        }
    }

    void setOpen(boolean open) {
        if (this.open == open) {
            return;
        }
        this.open = open;
        if (open) {
            if (getVisibility() != VISIBLE) {
                setTranslationY(away());
                setAlpha(0f);
            }
            setVisibility(VISIBLE);
        }
        animate().cancel();
        final MotionTokens spring = open ? MotionTokens.SHEET : MotionTokens.EXIT;
        animate().translationY(open ? 0f : away()).alpha(open ? 1f : 0f).setDuration(spring.duration()).setInterpolator(spring.interpolator()).withEndAction(open ? null : () -> setVisibility(INVISIBLE)).start();
    }

    private float away() {
        return Math.max(dp(160), getHeight() * 0.6f);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downY = event.getRawY();
        }
        return event.getActionMasked() == MotionEvent.ACTION_MOVE && event.getRawY() - downY > dp(10);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (tracker == null) {
            tracker = VelocityTracker.obtain();
        }
        event.offsetLocation(0, getTranslationY());
        tracker.addMovement(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = event.getRawY();
                break;
            case MotionEvent.ACTION_MOVE:
                animate().cancel();
                setTranslationY(Math.max(0f, event.getRawY() - downY));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                tracker.computeCurrentVelocity(1000);
                final boolean leave = getTranslationY() > dp(60) || tracker.getYVelocity() > dp(700);
                tracker.recycle();
                tracker = null;
                open = leave;
                setOpen(!leave);
                break;
        }
        return true;
    }
}
