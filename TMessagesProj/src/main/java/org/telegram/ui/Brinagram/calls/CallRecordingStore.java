package org.telegram.ui.Brinagram.calls;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.AtomicFile;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The list of saved calls. Files and the index are touched on one background queue, the list itself on the main thread. */
public final class CallRecordingStore {

    private static final CallRecordingStore INSTANCE = new CallRecordingStore();
    private static final String DEVICE_FOLDER = "Brinagram Calls";

    private final DispatchQueue queue = new DispatchQueue("call-recordings");
    private final ArrayList<CallRecording> all = new ArrayList<>();
    private boolean loaded;

    public static CallRecordingStore getInstance() {
        INSTANCE.load();
        return INSTANCE;
    }

    private static File folder() {
        final File folder = new File(ApplicationLoader.applicationContext.getFilesDir(), "call_recordings");
        if (!folder.isDirectory() && folder.mkdirs()) {
            try {
                new File(folder, ".nomedia").createNewFile();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        return folder;
    }

    static File framedFile(CallRecording recording) {
        return new File(folder(), recording.id + ".aac");
    }

    static File finishedFile(CallRecording recording) {
        return new File(folder(), fileName(recording.peerName, recording));
    }

    private static AtomicFile index() {
        return new AtomicFile(new File(folder(), "index.json"));
    }

    private void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        queue.postRunnable(() -> {
            final ArrayList<CallRecording> read = new ArrayList<>();
            try {
                if (index().getBaseFile().exists()) {
                    final JSONArray saved = new JSONArray(new String(index().readFully(), StandardCharsets.UTF_8));
                    for (int i = 0; i < saved.length(); i++) {
                        final CallRecording recording = CallRecording.fromJson(saved.getJSONObject(i));
                        if (!recording.unfinished || recover(recording)) {
                            read.add(recording);
                        }
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                all.addAll(read);
                expire();
                changed();
            });
        });
    }

    /** The app was killed during the call: what had been heard by then is still in the framed file. */
    private static boolean recover(CallRecording recording) {
        final File framed = framedFile(recording), target = finishedFile(recording);
        try {
            recording.durationMs = AacContainer.toM4a(framed, target);
        } catch (Exception e) {
            FileLog.e(e);
        }
        framed.delete();
        if (recording.durationMs <= 0) {
            target.delete();
            return false;
        }
        recording.unfinished = false;
        recording.location = target.getAbsolutePath();
        recording.bytes = target.length();
        return true;
    }

    private void changed() {
        final ArrayList<CallRecording> snapshot = new ArrayList<>(all);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.callRecordingsChanged);
        final JSONArray json = new JSONArray();
        try {
            for (CallRecording recording : snapshot) {
                json.put(recording.toJson());
            }
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        final byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        queue.postRunnable(() -> {
            final AtomicFile file = index();
            FileOutputStream out = null;
            try {
                out = file.startWrite();
                out.write(bytes);
                file.finishWrite(out);
            } catch (Exception e) {
                file.failWrite(out);
                FileLog.e(e);
            }
        });
    }

    /** Newest first, for one account and, unless {@code peerId} is 0, one person. */
    public List<CallRecording> list(int account, long peerId) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        final ArrayList<CallRecording> found = new ArrayList<>();
        for (CallRecording recording : all) {
            if (!recording.unfinished && recording.account == self && (peerId == 0 || recording.peerId == peerId)) {
                found.add(recording);
            }
        }
        return found;
    }

    public @Nullable CallRecording ofCall(int account, long callId) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        for (CallRecording recording : all) {
            if (callId != 0 && recording.callId == callId && recording.account == self && !recording.unfinished) {
                return recording;
            }
        }
        return null;
    }

    void begin(CallRecording recording) {
        recording.unfinished = true;
        all.add(0, recording);
        changed();
    }

    /** Called from the recorder's own thread once the file is complete. */
    void finish(CallRecording recording, long durationMs, Runnable whenSaved) {
        queue.postRunnable(() -> {
            final File file = finishedFile(recording);
            final long bytes = file.length();
            final String moved = durationMs > 0 && BrinaConfig.callRecordToDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? moveToDevice(recording, file) : null;
            AndroidUtilities.runOnUIThread(() -> {
                if (durationMs <= 0) {
                    if (framedFile(recording).length() > 0) {
                        return;
                    }
                    all.remove(recording);
                    file.delete();
                } else {
                    recording.unfinished = false;
                    recording.durationMs = durationMs;
                    recording.bytes = bytes;
                    recording.location = moved != null ? moved : file.getAbsolutePath();
                }
                expire();
                changed();
                if (durationMs > 0) {
                    whenSaved.run();
                }
            });
        });
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private static @Nullable String moveToDevice(CallRecording recording, File file) {
        final ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
        final ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName(recording.name(), recording));
        values.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? "Recordings/" : "Music/") + DEVICE_FOLDER);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
            try (InputStream in = new FileInputStream(file); OutputStream out = resolver.openOutputStream(uri)) {
                AndroidUtilities.copyFile(in, out);
            }
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            file.delete();
            return uri.toString();
        } catch (Exception e) {
            FileLog.e(e);
            if (uri != null) {
                resolver.delete(uri, null, null);
            }
            return null;
        }
    }

    private static String fileName(String title, CallRecording recording) {
        final String name = title.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
        return (name.isEmpty() ? "Call" : name) + String.format(Locale.US, " %1$tF %1$tH-%1$tM-%1$tS", recording.startedAt()) + ".m4a";
    }

    public void rename(CallRecording recording, String title) {
        recording.title = title.trim();
        changed();
    }

    void setTranscript(CallRecording recording, String transcript) {
        recording.transcript = transcript;
        if (all.contains(recording)) {
            changed();
        }
    }

    public void delete(CallRecording recording) {
        all.remove(recording);
        erase(recording);
        changed();
    }

    private void erase(CallRecording recording) {
        queue.postRunnable(() -> {
            try {
                if (recording.isShared()) {
                    ApplicationLoader.applicationContext.getContentResolver().delete(Uri.parse(recording.location), null, null);
                } else {
                    new File(recording.location).delete();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public void expire() {
        for (CallRecording recording : expired(all, System.currentTimeMillis(), BrinaConfig.callRecordKeepDays, BrinaConfig.callRecordCapMb)) {
            all.remove(recording);
            erase(recording);
        }
    }

    /** How many recordings would go if these limits applied now. */
    public int losing(int keepDays, int capMb) {
        return expired(all, System.currentTimeMillis(), keepDays, capMb).size();
    }

    public void applyLimits() {
        expire();
        changed();
    }

    static List<CallRecording> expired(List<CallRecording> newestFirst, long now, int keepDays, int capMb) {
        final ArrayList<CallRecording> gone = new ArrayList<>();
        long kept = 0;
        for (CallRecording recording : newestFirst) {
            if (recording.unfinished) {
                continue;
            }
            final boolean old = keepDays > 0 && now - recording.startedAt() > keepDays * 86_400_000L;
            if (old || capMb > 0 && kept + recording.bytes > capMb * 1024L * 1024L) {
                gone.add(recording);
            } else {
                kept += recording.bytes;
            }
        }
        return gone;
    }

    public long totalBytes(int account) {
        long bytes = 0;
        for (CallRecording recording : list(account, 0)) {
            bytes += recording.bytes;
        }
        return bytes;
    }

    public Uri playable(CallRecording recording) {
        return recording.isShared() ? Uri.parse(recording.location) : Uri.fromFile(new File(recording.location));
    }

    public Uri shareable(CallRecording recording) {
        final Context context = ApplicationLoader.applicationContext;
        return recording.isShared() ? Uri.parse(recording.location)
            : FileProvider.getUriForFile(context, ApplicationLoader.getApplicationId() + ".provider", new File(recording.location), fileName(recording.name(), recording));
    }
}
