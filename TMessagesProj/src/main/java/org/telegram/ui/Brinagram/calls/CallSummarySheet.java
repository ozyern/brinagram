package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Build;
import android.speech.SpeechRecognizer;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.util.List;

/** Key points and full text of one call, made on this device from its recording. */
public class CallSummarySheet extends BottomSheet implements NotificationCenter.NotificationCenterDelegate {

    private static final int POINTS = 4;

    private final TextView title, body;
    private final ButtonWithCounterView button;
    private final @Nullable Runnable record;
    private @Nullable CallRecording recording;
    private @Nullable CallTranscriber transcriber;

    /** @param record starts recording the current call; null when there is no call to record */
    public CallSummarySheet(Context context, @Nullable CallRecording recording, @Nullable Runnable record, Theme.ResourcesProvider resourcesProvider) {
        super(context, false, resourcesProvider);
        this.recording = recording;
        this.record = record;
        fixNavigationBar();

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        title = new TextView(context);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        title.setText(getString(R.string.BrinaSummaryTitle));
        content.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 22, 24, 10));

        body = new TextView(context);
        body.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        body.setLineSpacing(dp(3), 1f);
        body.setTextIsSelectable(true);
        body.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        final NestedScrollView scroll = new NestedScrollView(context);
        scroll.addView(body, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 0, 24, 8));
        content.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        button = new ButtonWithCounterView(context, resourcesProvider);
        content.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 16, 12, 16, 12));
        setCustomView(content);
        refresh();
    }

    @Override
    public void show() {
        super.show();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.callRecordingChanged);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.callRecordingSaved);
    }

    @Override
    public void dismissInternal() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.callRecordingChanged);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.callRecordingSaved);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && transcriber != null) {
            transcriber.cancel();
            transcriber = null;
        }
        super.dismissInternal();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.callRecordingSaved && args.length > 0 && recording == null) {
            recording = (CallRecording) args[0];
        }
        refresh();
    }

    private void refresh() {
        if (recording != null) {
            if (!TextUtils.isEmpty(recording.transcript)) {
                showText(recording.transcript);
            } else {
                transcribe();
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !CallTranscriber.isSupported(getContext())) {
            say(R.string.BrinaSummaryUnsupported);
        } else if (CallRecorder.isRecording()) {
            say(R.string.BrinaSummaryRecording);
        } else if (record != null) {
            body.setText(getString(R.string.BrinaSummaryNeedsRecording));
            offer(R.string.BrinaSummaryRecord, () -> {
                dismiss();
                record.run();
            });
        } else {
            say(R.string.BrinaSummaryNoRecording);
        }
    }

    private void say(int text) {
        body.setText(getString(text));
        offer(R.string.OK, this::dismiss);
    }

    private void offer(int label, Runnable action) {
        button.setLoading(false);
        button.setText(getString(label), false);
        button.setOnClickListener(v -> action.run());
    }

    private void transcribe() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !CallTranscriber.isSupported(getContext())) {
            say(R.string.BrinaSummaryUnsupported);
            return;
        }
        if (transcriber != null) {
            return;
        }
        final CallRecording target = recording;
        body.setText(getString(R.string.BrinaSummaryWorking));
        offer(R.string.Cancel, this::dismiss);
        try {
            transcriber = new CallTranscriber(getContext(), CallRecordingStore.getInstance().playable(target), new CallTranscriber.Listener() {
                @Override
                public void onTranscribed(@Nullable String text, int error) {
                    transcriber = null;
                    if (text == null) {
                        say(error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                            ? R.string.BrinaSummaryNoLanguage : R.string.BrinaSummaryFailed);
                    } else if (text.isEmpty()) {
                        say(R.string.BrinaSummarySilent);
                    } else {
                        CallRecordingStore.getInstance().setTranscript(target, text);
                        showText(text);
                    }
                }

                @Override
                public void onLanguageMissing(Runnable download) {
                    body.setText(getString(R.string.BrinaSummaryLanguage));
                    offer(R.string.BrinaSummaryDownload, () -> {
                        download.run();
                        say(R.string.BrinaSummaryDownloading);
                    });
                }
            });
        } catch (Exception e) {
            FileLog.e(e);
            say(R.string.BrinaSummaryFailed);
        }
    }

    private void showText(String text) {
        final StringBuilder shown = new StringBuilder();
        final List<String> points = CallDigest.keyPoints(text, POINTS);
        if (points.size() > 1) {
            shown.append("**").append(getString(R.string.BrinaSummaryPoints)).append("**\n");
            for (String point : points) {
                shown.append("•  ").append(point).append('\n');
            }
            shown.append('\n');
        }
        shown.append("**").append(getString(R.string.BrinaSummaryText)).append("**\n").append(text);
        body.setText(AndroidUtilities.replaceTags(shown.toString()));
        final String plain = body.getText().toString();
        offer(R.string.Copy, () -> {
            AndroidUtilities.addToClipboard(plain);
            dismiss();
        });
    }
}
