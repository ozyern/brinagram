package org.telegram.ui.Brinagram.calls;

import android.app.Activity;

import androidx.annotation.Nullable;

import org.telegram.messenger.voip.VoIPService;
import org.telegram.messenger.voip.VoIPServiceState;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_phone;
import org.telegram.ui.VoIPFragment;

import java.util.ArrayList;

/** An answered call that exists only on screen: no connection, no microphone, nobody on the other side. */
public final class CallPreview implements VoIPServiceState {

    private static @Nullable CallPreview current;

    private final long startedAt = System.currentTimeMillis();
    private final TLRPC.User user;

    private CallPreview(TLRPC.User user) {
        this.user = user;
    }

    public static void open(Activity activity, int account, TLRPC.User user) {
        if (VoIPService.getSharedState() == null) {
            current = new CallPreview(user);
            VoIPFragment.show(activity, account);
        }
    }

    public static void close() {
        if (current != null) {
            current = null;
            CallRecorder.setPreview(false);
        }
    }

    public static @Nullable VoIPServiceState state() {
        return current;
    }

    @Override
    public TLRPC.User getUser() {
        return user;
    }

    @Override
    public boolean isOutgoing() {
        return true;
    }

    @Override
    public int getCallState() {
        return VoIPService.STATE_ESTABLISHED;
    }

    @Override
    public TL_phone.PhoneCall getPrivateCall() {
        return null;
    }

    @Override
    public boolean isCallingVideo() {
        return false;
    }

    @Override
    public long getCallDuration() {
        return System.currentTimeMillis() - startedAt;
    }

    @Override
    public void acceptIncomingCall() {}

    @Override
    public void declineIncomingCall() {}

    @Override
    public void stopRinging() {}

    @Override
    public boolean isConference() {
        return false;
    }

    @Override
    public TLRPC.GroupCall getGroupCall() {
        return null;
    }

    @Override
    public ArrayList<TLRPC.GroupCallParticipant> getGroupParticipants() {
        return null;
    }
}
