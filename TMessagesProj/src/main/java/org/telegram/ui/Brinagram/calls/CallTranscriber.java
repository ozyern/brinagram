package org.telegram.ui.Brinagram.calls;

import java.util.List;
import android.speech.RecognitionSupportCallback;
import android.speech.RecognitionSupport;
import android.content.Context;
import android.content.Intent;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.FileLog;

import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Locale;

/** Turns a saved call into text with the recognizer that runs on this device. The sound never leaves it. Main thread only. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
final class CallTranscriber implements RecognitionListener {

    interface Listener {
        /** @param text null when the recognizer failed, empty when it heard no words */
        void onTranscribed(@Nullable String text, int error);

        /** Offline speech for this language exists but is not on the device. */
        void onLanguageMissing(Runnable download);
    }

    private static final int RATE = 16_000;

    private final StringBuilder heard = new StringBuilder();
    private final SpeechRecognizer recognizer;
    private final ParcelFileDescriptor source, sink;
    private final Context context;
    private final Uri sound;
    private @Nullable Listener listener;
    private boolean listening;
    private volatile boolean cancelled;

    static boolean isSupported(Context context) {
        return SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    CallTranscriber(Context context, Uri sound, Listener listener) throws Exception {
        this.listener = listener;
        this.context = context.getApplicationContext();
        this.sound = sound;
        final ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
        source = pipe[0];
        sink = pipe[1];
        recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
        recognizer.setRecognitionListener(this);
        final Locale locale = Locale.getDefault();
        recognizer.checkRecognitionSupport(request(locale.toLanguageTag()), context.getMainExecutor(), new RecognitionSupportCallback() {
            @Override
            public void onSupportResult(@NonNull RecognitionSupport support) {
                if (cancelled) {
                    return;
                }
                final String installed = closest(support.getInstalledOnDeviceLanguages(), locale);
                final String offered = closest(support.getSupportedOnDeviceLanguages(), locale);
                if (installed == null && offered != null) {
                    CallTranscriber.this.listener.onLanguageMissing(() -> recognizer.triggerModelDownload(request(offered)));
                } else {
                    listen(installed == null ? locale.toLanguageTag() : installed);
                }
            }

            @Override
            public void onError(int error) {
                if (!cancelled) {
                    listen(locale.toLanguageTag());
                }
            }
        });
    }

    static @Nullable String closest(List<String> tags, Locale wanted) {
        String sameLanguage = null;
        for (String tag : tags) {
            final Locale locale = Locale.forLanguageTag(tag.replace('_', '-'));
            if (locale.getLanguage().equals(wanted.getLanguage())) {
                if (locale.getCountry().equals(wanted.getCountry())) {
                    return tag;
                }
                if (sameLanguage == null) {
                    sameLanguage = tag;
                }
            }
        }
        return sameLanguage;
    }

    private Intent request(String language) {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE)
            .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
            .putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY);
    }

    private void listen(String language) {
        listening = true;
        recognizer.startListening(request(language));
        new Thread(() -> {
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(sink)) {
                pour(out);
            } catch (Exception e) {
                if (!cancelled) {
                    FileLog.e(e);
                }
            }
        }, "call-transcriber").start();
    }

    private void pour(OutputStream out) throws Exception {
        final MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(context, sound, null);
            extractor.selectTrack(0);
            final MediaFormat track = extractor.getTrackFormat(0);
            codec = MediaCodec.createDecoderByType(track.getString(MediaFormat.KEY_MIME));
            codec.configure(track, null, null, 0);
            codec.start();
            final SpeechDownmix downmix = new SpeechDownmix(RATE);
            int rate = track.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels = track.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean fed = false;
            while (!cancelled) {
                if (!fed) {
                    final int in = codec.dequeueInputBuffer(10_000);
                    if (in >= 0) {
                        final int size = extractor.readSampleData(codec.getInputBuffer(in), 0);
                        fed = size < 0;
                        codec.queueInputBuffer(in, 0, Math.max(0, size), fed ? 0 : extractor.getSampleTime(), fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                        extractor.advance();
                    }
                }
                final int at = codec.dequeueOutputBuffer(info, 10_000);
                if (at == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    rate = codec.getOutputFormat().getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    channels = codec.getOutputFormat().getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else if (at >= 0) {
                    final ByteBuffer pcm = codec.getOutputBuffer(at);
                    pcm.position(info.offset).limit(info.offset + info.size);
                    final ShortBuffer samples = pcm.slice().order(ByteOrder.nativeOrder()).asShortBuffer();
                    final short[] speech = downmix.next(samples, channels, rate);
                    final ByteBuffer bytes = ByteBuffer.allocate(speech.length * 2).order(ByteOrder.LITTLE_ENDIAN);
                    bytes.asShortBuffer().put(speech);
                    out.write(bytes.array());
                    codec.releaseOutputBuffer(at, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break;
                    }
                }
            }
        } finally {
            if (codec != null) {
                codec.release();
            }
            extractor.release();
        }
    }

    void cancel() {
        listener = null;
        release();
    }

    private void release() {
        if (!cancelled) {
            cancelled = true;
            recognizer.destroy();
            try {
                source.close();
                if (!listening) {
                    sink.close();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    private void take(@Nullable Bundle results) {
        final ArrayList<String> texts = results == null ? null : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (texts != null && !texts.isEmpty() && !texts.get(0).trim().isEmpty()) {
            heard.append(heard.length() == 0 ? "" : " ").append(texts.get(0).trim());
        }
    }

    private void finish(boolean failed, int error) {
        final Listener waiting = listener;
        listener = null;
        release();
        if (waiting != null) {
            waiting.onTranscribed(failed && heard.length() == 0 ? null : heard.toString(), error);
        }
    }

    @Override
    public void onSegmentResults(@NonNull Bundle results) {
        take(results);
    }

    @Override
    public void onEndOfSegmentedSession() {
        finish(false, 0);
    }

    @Override
    public void onResults(Bundle results) {
        take(results);
        finish(false, 0);
    }

    @Override
    public void onError(int error) {
        final boolean silence = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
        finish(!silence, error);
    }

    @Override
    public void onReadyForSpeech(Bundle params) {}

    @Override
    public void onBeginningOfSpeech() {}

    @Override
    public void onRmsChanged(float rmsdB) {}

    @Override
    public void onBufferReceived(byte[] buffer) {}

    @Override
    public void onEndOfSpeech() {}

    @Override
    public void onPartialResults(Bundle partialResults) {}

    @Override
    public void onEvent(int eventType, Bundle params) {}
}
