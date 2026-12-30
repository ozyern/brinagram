package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.motion.ElasticTouchController;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;

import java.util.Locale;

/** Plays one saved call in place, below its row. */
@SuppressLint("ViewConstructor")
public class CallRecordingPlayerView extends FrameLayout implements AudioManager.OnAudioFocusChangeListener {

    public static final int HEIGHT_DP = 132;

    private static final float[] SPEEDS = {1f, 1.5f, 2f};
    private static final long PROGRESS_MS = 50;

    private final BaseFragment fragment;
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pane = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final ImageView play;
    private final SeekBarView seek;
    private final TextView passed, length, speedLabel;
    private final ImageView route;
    private final Runnable progress = this::showProgress;

    private @Nullable CallRecording recording;
    private @Nullable MediaPlayer player;
    private int speed;
    private boolean earpiece;

    public CallRecordingPlayerView(BaseFragment fragment, Context context) {
        super(context);
        this.fragment = fragment;
        setWillNotDraw(false);
        setClipChildren(false);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(dpf2(0.66f));

        play = icon(R.drawable.msg_round_play_m, R.string.AccActionPlay, v -> toggle());
        play.setColorFilter(null);
        addView(play, LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.TOP, 20, 14, 0, 0));

        passed = label(context, 12);
        length = label(context, 12);
        seek = new SeekBarView(context, fragment.getResourceProvider());
        seek.setCometStyle();
        seek.setReportChanges(true);
        seek.setDelegate((stop, value) -> {
            if (player != null) {
                player.seekTo((int) (value * player.getDuration()));
                passed.setText(clock(player.getCurrentPosition()));
            }
        });
        addView(seek, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 38, Gravity.TOP, 72, 12, 18, 0));

        addView(passed, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP, 86, 44, 0, 0));
        addView(length, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT | Gravity.TOP, 0, 44, 32, 0));

        final LinearLayout actions = new LinearLayout(context);
        speedLabel = label(context, 14);
        speedLabel.setTypeface(AndroidUtilities.semibold());
        speedLabel.setGravity(Gravity.CENTER);
        speedLabel.setTextColor(color(Theme.key_windowBackgroundWhiteBlackText));
        speedLabel.setContentDescription(getString(R.string.AccDescrPlayerSpeed));
        speedLabel.setOnClickListener(v -> nextSpeed());
        ElasticTouchController.attach(speedLabel);
        actions.addView(speedLabel, LayoutHelper.createLinear(0, 48, 1f));
        route = icon(R.drawable.msg_call_speaker, R.string.VoipSpeaker, v -> switchRoute());
        actions.addView(route, LayoutHelper.createLinear(0, 48, 1f));
        actions.addView(icon(R.drawable.brina_summary, R.string.BrinaSummaryTitle, v ->
            fragment.showDialog(new CallSummarySheet(getContext(), recording, null, fragment.getResourceProvider()))), LayoutHelper.createLinear(0, 48, 1f));
        actions.addView(icon(R.drawable.msg_edit, R.string.Rename, v -> rename()), LayoutHelper.createLinear(0, 48, 1f));
        actions.addView(icon(R.drawable.msg_share, R.string.ShareFile, v -> share()), LayoutHelper.createLinear(0, 48, 1f));
        actions.addView(icon(R.drawable.msg_delete, R.string.Delete, v -> askDelete()), LayoutHelper.createLinear(0, 48, 1f));
        addView(actions, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.BOTTOM, 16, 0, 16, 10));
        updateSpeed();
    }

    private int color(int key) {
        return Theme.getColor(key, fragment.getResourceProvider());
    }

    private TextView label(Context context, int size) {
        final TextView label = new TextView(context);
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        label.setTextColor(color(Theme.key_windowBackgroundWhiteGrayText));
        label.setFontFeatureSettings("tnum");
        return label;
    }

    private ImageView icon(int drawable, int description, OnClickListener listener) {
        final ImageView icon = new ImageView(getContext());
        icon.setImageResource(drawable);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        icon.setColorFilter(new PorterDuffColorFilter(color(Theme.key_windowBackgroundWhiteBlackText), PorterDuff.Mode.SRC_IN));
        icon.setContentDescription(getString(description));
        icon.setOnClickListener(v -> {
            HapticEngine.play(HapticTier.SOFT_TAP);
            listener.onClick(v);
        });
        ElasticTouchController.attach(icon);
        return icon;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(HEIGHT_DP), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float inset = dp(10), corner = dp(20);
        bounds.set(inset, dp(4), getWidth() - inset, getHeight() - dp(8));
        final int ink = color(Theme.key_windowBackgroundWhiteBlackText);
        pane.setColor(ColorUtils.setAlphaComponent(ink, 0x0C));
        canvas.drawRoundRect(bounds, corner, corner, pane);
        edge.setColor(ColorUtils.setAlphaComponent(ink, 0x1A));
        canvas.drawRoundRect(bounds, corner, corner, edge);
        pane.setColor(color(Theme.key_featuredStickers_addButton));
        canvas.drawCircle(play.getX() + play.getWidth() / 2f, play.getY() + play.getHeight() / 2f, dp(21) * play.getScaleX(), pane);
    }

    public @Nullable CallRecording getRecording() {
        return recording;
    }

    public void open(@Nullable CallRecording next) {
        if (next == recording) {
            return;
        }
        release();
        recording = next;
        if (next != null) {
            length.setText(clock(next.durationMs));
            passed.setText(clock(0));
            seek.setProgress(0);
            prepare(0, false);
        }
    }

    private void prepare(int position, boolean resume) {
        try {
            final MediaPlayer created = new MediaPlayer();
            player = created;
            created.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(earpiece ? AudioAttributes.USAGE_VOICE_COMMUNICATION : AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            created.setDataSource(getContext(), CallRecordingStore.getInstance().playable(recording));
            created.prepare();
            created.seekTo(position);
            created.setOnCompletionListener(p -> {
                p.seekTo(0);
                updatePlaying();
            });
            if (resume) {
                start();
            }
        } catch (Exception e) {
            FileLog.e(e);
            release();
            BulletinFactory.of(fragment).createErrorBulletin(getString(R.string.BrinaRecordingMissing)).show();
        }
        updatePlaying();
    }

    private AudioManager audio() {
        return (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
    }

    private void start() {
        if (player != null && audio().requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(SPEEDS[speed]));
            player.start();
        }
    }

    private void toggle() {
        if (player == null) {
            return;
        }
        if (player.isPlaying()) {
            pause();
        } else {
            start();
            updatePlaying();
        }
    }

    private void pause() {
        if (player != null && player.isPlaying()) {
            player.pause();
            audio().abandonAudioFocus(this);
        }
        updatePlaying();
    }

    @Override
    public void onAudioFocusChange(int change) {
        if (change < 0) {
            pause();
        }
    }

    private void updatePlaying() {
        final boolean playing = player != null && player.isPlaying();
        play.setImageResource(playing ? R.drawable.msg_round_pause_m : R.drawable.msg_round_play_m);
        play.setContentDescription(getString(playing ? R.string.AccActionPause : R.string.AccActionPlay));
        showProgress();
    }

    private void showProgress() {
        removeCallbacks(progress);
        if (player == null) {
            return;
        }
        final int at = player.getCurrentPosition(), whole = Math.max(1, player.getDuration());
        if (!seek.isDragging()) {
            seek.setProgress(Math.min(1f, (float) at / whole));
            passed.setText(clock(at));
        }
        if (player.isPlaying()) {
            postDelayed(progress, PROGRESS_MS);
        }
    }

    private void nextSpeed() {
        HapticEngine.play(HapticTier.SOFT_TAP);
        speed = (speed + 1) % SPEEDS.length;
        updateSpeed();
        if (player != null && player.isPlaying()) {
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(SPEEDS[speed]));
        }
    }

    private void updateSpeed() {
        final float value = SPEEDS[speed];
        speedLabel.setText(value == (int) value ? (int) value + "x" : String.format(Locale.US, "%.1fx", value));
    }

    private void switchRoute() {
        if (player == null) {
            return;
        }
        final int position = player.getCurrentPosition();
        final boolean playing = player.isPlaying();
        earpiece = !earpiece;
        route.setImageResource(earpiece ? R.drawable.msg_call_earpiece : R.drawable.msg_call_speaker);
        release();
        prepare(position, playing);
    }

    private void rename() {
        final CallRecording target = recording;
        final Context context = getContext();
        final EditTextBoldCursor input = new EditTextBoldCursor(context);
        input.setText(target.name());
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        input.setTextColor(color(Theme.key_dialogTextBlack));
        input.setCursorColor(color(Theme.key_featuredStickers_addButton));
        input.setLineColors(color(Theme.key_windowBackgroundWhiteInputField), color(Theme.key_windowBackgroundWhiteInputFieldActivated), color(Theme.key_text_RedRegular));
        input.setSingleLine(true);
        input.setPadding(0, dp(6), 0, dp(10));
        final FrameLayout holder = new FrameLayout(context);
        holder.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 0, 24, 0));
        final AlertDialog dialog = new AlertDialog.Builder(context, fragment.getResourceProvider())
            .setTitle(getString(R.string.Rename))
            .setView(holder)
            .setPositiveButton(getString(R.string.Save), (d, which) -> CallRecordingStore.getInstance().rename(target, input.getText().toString()))
            .setNegativeButton(getString(R.string.Cancel), null)
            .create();
        dialog.setOnShowListener(d -> {
            input.requestFocus();
            input.setSelection(input.length());
            AndroidUtilities.showKeyboard(input);
        });
        fragment.showDialog(dialog);
    }

    private void share() {
        try {
            final Intent send = new Intent(Intent.ACTION_SEND).setType("audio/mp4")
                .putExtra(Intent.EXTRA_STREAM, CallRecordingStore.getInstance().shareable(recording))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            fragment.getParentActivity().startActivity(Intent.createChooser(send, getString(R.string.ShareFile)));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void askDelete() {
        final CallRecording target = recording;
        final AlertDialog dialog = new AlertDialog.Builder(getContext(), fragment.getResourceProvider())
            .setTitle(getString(R.string.BrinaRecordingDelete))
            .setMessage(getString(R.string.BrinaRecordingDeleteInfo))
            .setPositiveButton(getString(R.string.Delete), (d, which) -> {
                release();
                recording = null;
                CallRecordingStore.getInstance().delete(target);
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .create();
        fragment.showDialog(dialog);
        final View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (button instanceof TextView) {
            ((TextView) button).setTextColor(color(Theme.key_text_RedBold));
        }
    }

    public void release() {
        removeCallbacks(progress);
        if (player != null) {
            player.release();
            player = null;
            audio().abandonAudioFocus(this);
        }
    }

    private static String clock(long ms) {
        return AndroidUtilities.formatLongDuration((int) (ms / 1000));
    }
}
