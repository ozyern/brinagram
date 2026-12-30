package org.telegram.messenger;

import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;

/** Keeps the drawing thread off the slowest cores, where one frame takes longer than the display allows. */
public final class RenderCores {

    private static final long AFTER_FIRST_FRAME_MS = 120;

    private static final long HOLD_MS = 600;

    private static volatile Boolean fast;
    private static final Runnable RELEASE = RenderCores::release;
    private static boolean held;
    private static long heldAt;

    private RenderCores() {}

    public static void update() {
        Utilities.globalQueue.postRunnable(() -> {
            final PowerManager power = (PowerManager) ApplicationLoader.applicationContext.getSystemService(Context.POWER_SERVICE);
            final boolean wanted = power == null || !power.isPowerSaveMode();
            if ((fast == null || fast != wanted) && place(wanted)) {
                fast = wanted;
            }
        }, AFTER_FIRST_FRAME_MS);
    }

    /** Called on the UI thread while something moves. The hold runs out by itself, because threads started meanwhile inherit these cores. */
    public static void holdFast() {
        final long now = SystemClock.uptimeMillis();
        if (held && now - heldAt < HOLD_MS / 3 || !Boolean.TRUE.equals(fast)) {
            return;
        }
        heldAt = now;
        if (!held) {
            held = true;
            placeCaller(true);
        }
        AndroidUtilities.cancelRunOnUIThread(RELEASE);
        AndroidUtilities.runOnUIThread(RELEASE, HOLD_MS);
    }

    private static void release() {
        held = false;
        placeCaller(false);
    }

    private static native void placeCaller(boolean fastOnly);

    private static native boolean place(boolean fastOnly);
}
