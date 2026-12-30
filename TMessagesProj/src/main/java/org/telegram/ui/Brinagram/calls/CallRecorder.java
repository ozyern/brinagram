package org.telegram.ui.Brinagram.calls;

import androidx.annotation.Nullable;

import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.voip.VoIPService;
import org.telegram.tgnet.TLRPC;

/** Decides when the current one-to-one call is recorded. Main thread only. */
public final class CallRecorder {

    private static @Nullable CallRecorderEngine engine;
    private static long decidedCallId;
    private static long previewSince;

    private CallRecorder() {}

    public static boolean isPossible(@Nullable VoIPService service) {
        return CallPreview.state() != null || service != null && service.privateCall != null && service.groupCall == null && service.getUser() != null;
    }

    public static boolean isAvailable(@Nullable VoIPService service) {
        return CallPreview.state() != null || BrinaConfig.callRecording && isPossible(service);
    }

    public static boolean isRecording() {
        return engine != null || previewSince != 0;
    }

    public static long elapsedMs() {
        return engine != null ? engine.elapsedMs() : previewSince != 0 ? System.currentTimeMillis() - previewSince : 0;
    }

    static void setPreview(boolean recording) {
        previewSince = recording ? System.currentTimeMillis() : 0;
        notifyChanged();
    }

    public static void onCallState(VoIPService service, int state) {
        if (state == VoIPService.STATE_ESTABLISHED && isAvailable(service)) {
            if (decidedCallId != service.getCallID()) {
                decidedCallId = service.getCallID();
                if (matchesRules(service)) {
                    start(service);
                }
            }
        } else if (state != VoIPService.STATE_RECONNECTING || service.groupCall != null) {
            stop();
        }
    }

    private static boolean matchesRules(VoIPService service) {
        final TLRPC.User user = service.getUser();
        final boolean contact = user.contact || ContactsController.getInstance(service.getAccount()).contactsDict.get(user.id) != null;
        return CallRecordConfig.shouldRecord(BrinaConfig.callAutoRecord, contact, CallRecordConfig.people().contains(user.id));
    }

    public static void toggle(@Nullable VoIPService service) {
        if (CallPreview.state() != null) {
            setPreview(previewSince == 0);
            if (previewSince == 0) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.callRecordingSaved);
            }
        } else if (isRecording()) {
            stop();
        } else if (isAvailable(service)) {
            start(service);
        }
    }

    private static void start(VoIPService service) {
        if (engine != null) {
            return;
        }
        final TLRPC.User user = service.getUser();
        final CallRecording recording = new CallRecording(System.currentTimeMillis(), UserConfig.getInstance(service.getAccount()).getClientUserId(),
            user.id, service.getCallID(), ContactsController.formatName(user.first_name, user.last_name), service.isOutgoing());
        CallRecordingStore.getInstance().begin(recording);
        engine = record(recording);
        engine.start(true);
        notifyChanged();
    }

    static CallRecorderEngine record(CallRecording recording) {
        return new CallRecorderEngine(CallRecordingStore.framedFile(recording), CallRecordingStore.finishedFile(recording), BrinaConfig.callRecordStereo, CallRecordConfig.bitrate(),
            durationMs -> CallRecordingStore.getInstance().finish(recording, durationMs, () ->
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.callRecordingSaved, recording)));
    }

    public static void stop() {
        if (engine == null) {
            return;
        }
        engine.stop();
        engine = null;
        notifyChanged();
    }

    private static void notifyChanged() {
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.callRecordingChanged);
    }
}
