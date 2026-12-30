package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Components.LayoutHelper;

/** The row over the finder: close, light and exposure on the left, format and more on the right. */
@SuppressLint("ViewConstructor")
final class CameraTopBarView extends FrameLayout {

    interface Actions {
        void close();
        void flash();
        void exposure();
        void steady();
        void format();
        void sound();
        void scan();
        void more();
    }

    final CameraButton close, flash, exposure, steady, format, sound, scan, more;
    private final LinearLayout left, right;
    private boolean silent, quiet;

    CameraTopBarView(Context context, Actions actions) {
        super(context);
        setClipChildren(false);
        left = row(context);
        right = row(context);
        addView(left, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 34, Gravity.LEFT | Gravity.TOP, 14, 0, 0, 0));
        addView(right, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 34, Gravity.RIGHT | Gravity.TOP, 0, 0, 14, 0));

        close = new CameraButton(context, true, 20).icon(R.drawable.brina_cam_close, getString(R.string.Close)).onClick(actions::close);
        left.addView(close, LayoutHelper.createLinear(34, 34));

        final LinearLayout pill = row(context);
        final GradientDrawable film = new GradientDrawable();
        film.setColor(CameraStyle.FILM);
        film.setCornerRadius(dp(17));
        film.setStroke(1, CameraStyle.EDGE);
        pill.setBackground(film);
        pill.setPadding(dp(5), 0, dp(5), 0);
        left.addView(pill, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34, 8, 0, 0, 0));
        flash = new CameraButton(context, false, 21).onClick(actions::flash);
        steady = new CameraButton(context, false, 21).onClick(actions::steady);
        exposure = new CameraButton(context, false, 21).onClick(actions::exposure);
        sound = new CameraButton(context, true, 0).text(getString(R.string.BrinaCameraMicOff), getString(R.string.BrinaCameraNoSound)).onClick(actions::sound);
        sound.setVisibility(GONE);
        addView(sound, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 34, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 42, 0, 0));
        pill.addView(flash, LayoutHelper.createLinear(38, 34));
        pill.addView(steady, LayoutHelper.createLinear(38, 34));
        pill.addView(exposure, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));

        format = new CameraButton(context, true, 0).onClick(actions::format);
        scan = new CameraButton(context, true, 19).icon(R.drawable.brina_cam_scan, getString(R.string.BrinaCameraScan)).onClick(actions::scan);
        more = new CameraButton(context, true, 20).icon(R.drawable.brina_cam_dots, getString(R.string.AccDescrMoreOptions)).onClick(actions::more);
        right.addView(format, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34));
        right.addView(scan, LayoutHelper.createLinear(34, 34));
        right.addView(more, LayoutHelper.createLinear(34, 34, 8, 0, 0, 0));
    }

    private static LinearLayout row(Context context) {
        final LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        return row;
    }

    void setMode(boolean video, boolean hasFlash, boolean canSteady, boolean silent) {
        flash.setVisibility(hasFlash ? VISIBLE : GONE);
        steady.setVisibility(video && canSteady ? VISIBLE : GONE);
        exposure.setVisibility(VISIBLE);
        this.silent = video && silent;
        sound.animate().cancel();
        sound.setAlpha(1f);
        sound.setTranslationX(0f);
        sound.setVisibility(this.silent && !quiet ? VISIBLE : GONE);
        format.setVisibility(video ? VISIBLE : GONE);
        scan.setVisibility(video ? GONE : VISIBLE);
    }

    /** While a video runs only its time is worth looking at. */
    void setQuiet(boolean quiet) {
        fade(left, quiet, -dp(12));
        fade(right, quiet, dp(12));
        this.quiet = quiet;
        if (silent) {
            fade(sound, quiet, 0f);
        }
    }

    private static void fade(View view, boolean away, float shift) {
        view.animate().cancel();
        view.setVisibility(VISIBLE);
        view.animate().alpha(away ? 0f : 1f).translationX(away ? shift : 0f).setDuration(MotionTokens.MORPH.duration()).setInterpolator(MotionTokens.MORPH.interpolator())
            .withEndAction(away ? () -> view.setVisibility(INVISIBLE) : null).start();
    }

    void setTurn(int degrees) {
        for (CameraButton button : new CameraButton[] {close, flash, steady, scan, more}) {
            button.setTurn(degrees);
        }
    }
}
