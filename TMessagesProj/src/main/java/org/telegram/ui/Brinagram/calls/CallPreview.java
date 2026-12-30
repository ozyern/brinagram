package org.telegram.ui.Brinagram.calls;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import androidx.annotation.Nullable;

import org.telegram.messenger.voip.VoIPService;
import org.telegram.messenger.voip.VoIPServiceState;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_phone;
import org.telegram.ui.VoIPFragment;

import java.util.ArrayList;

/** A call that exists only on screen: no connection, no microphone, nobody on the other side. */
public final class CallPreview implements VoIPServiceState {

    private static @Nullable CallPreview current;

    public boolean muted, speaker, clearVoice;
    private final TLRPC.User user;
    private final boolean outgoing;
    private long startedAt = System.currentTimeMillis();
    private int state;

    private CallPreview(TLRPC.User user, boolean incoming) {
        this.user = user;
        outgoing = !incoming;
        state = incoming ? VoIPService.STATE_WAITING_INCOMING : VoIPService.STATE_ESTABLISHED;
    }

    public static void open(Activity activity, int account, TLRPC.User user, boolean incoming) {
        if (VoIPService.getSharedState() == null) {
            current = new CallPreview(user, incoming);
            VoIPFragment.show(activity, account);
        }
    }

    public static void close() {
        if (current != null) {
            current = null;
            CallRecorder.setPreview(false);
        }
    }

    public static @Nullable CallPreview state() {
        return current;
    }

    /** Stands in for a caller's photo. It is only ever seen blurred. */
    public static Bitmap photo() {
        final int size = 160;
        final Bitmap photo = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(photo);
        canvas.drawColor(0xFF0B0707);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow(canvas, paint, 80, 30, 34, 0xFFE2B98A);
        glow(canvas, paint, 54, 58, 22, 0xFFCE9C74);
        glow(canvas, paint, 106, 54, 24, 0xFFC69368);
        paint.setShader(new LinearGradient(0, 70, 0, 160, 0xFFB3262C, 0xFF6E1218, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(60, 68, 100, 160, 16, 16, paint);
        glow(canvas, paint, 96, 140, 26, 0xFFB98A4C);
        return photo;
    }

    private static void glow(Canvas canvas, Paint paint, float x, float y, float r, int color) {
        paint.setShader(new RadialGradient(x, y, r, new int[] {color, color, color & 0xFFFFFF}, new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r, paint);
    }

    @Override
    public TLRPC.User getUser() {
        return user;
    }

    @Override
    public boolean isOutgoing() {
        return outgoing;
    }

    @Override
    public int getCallState() {
        return state;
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
    public void acceptIncomingCall() {
        startedAt = System.currentTimeMillis();
        state = VoIPService.STATE_ESTABLISHED;
        final VoIPFragment screen = VoIPFragment.getInstance();
        if (screen != null) {
            screen.onStateChanged(state);
        }
    }

    @Override
    public void declineIncomingCall() {
        final VoIPFragment screen = VoIPFragment.getInstance();
        if (screen != null) {
            screen.finish();
        }
    }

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
