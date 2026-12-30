package org.telegram.ui.Brinagram.calls;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.Utilities;

import java.io.File;

/** Writes a spoken sample straight to a file, without playing it, so the summary can be tried with nobody on the line. */
public final class CallSummaryCheck {

    private static final String SAMPLE = "Hi, are we still meeting on Friday? Yes, the design review is on Friday at three. "
        + "Great. I will bring the new design and the budget. Please send the budget before the review. "
        + "Sure, I will send it tomorrow morning. Thank you, see you on Friday.";

    private CallSummaryCheck() {}

    public static void run(Context context, String name, Utilities.Callback<CallRecording> ready) {
        final File file = new File(ApplicationLoader.applicationContext.getCacheDir(), "call_summary_sample.wav");
        final TextToSpeech[] voice = new TextToSpeech[1];
        voice[0] = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status != TextToSpeech.SUCCESS) {
                ready.run(null);
                return;
            }
            voice[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String id) {}

                @Override
                public void onDone(String id) {
                    done(true);
                }

                @Override
                public void onError(String id) {
                    done(false);
                }

                private void done(boolean written) {
                    AndroidUtilities.runOnUIThread(() -> {
                        voice[0].shutdown();
                        CallRecording sample = null;
                        if (written) {
                            sample = new CallRecording(System.currentTimeMillis(), 0, 0, 0, name, true);
                            sample.location = file.getAbsolutePath();
                        }
                        ready.run(sample);
                    });
                }
            });
            voice[0].synthesizeToFile(SAMPLE, new Bundle(), file, "sample");
        });
    }
}
