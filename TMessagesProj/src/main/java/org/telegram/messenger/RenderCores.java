package org.telegram.messenger;

import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Moves the UI and drawing threads to the fast cores while something moves, because on the slowest cores one frame
 * takes longer than the display allows. Calm screens stay on whatever cores the system prefers.
 */
public final class RenderCores {

    private static final long AFTER_FIRST_FRAME_MS = 120, HOLD_MS = 600;
    private static final Runnable RELEASE = RenderCores::release;

    private static volatile boolean available;
    private static boolean held;
    private static long heldAt;

    private RenderCores() {}

    public static void update() {
        Utilities.globalQueue.postRunnable(() -> {
            final PowerManager power = (PowerManager) ApplicationLoader.applicationContext.getSystemService(Context.POWER_SERVICE);
            available = (power == null || !power.isPowerSaveMode()) && prepare();
        }, AFTER_FIRST_FRAME_MS);
    }

    /** Called on the UI thread while something moves. The hold runs out by itself, because threads started meanwhile inherit these cores. */
    public static void holdFast() {
        final long now = SystemClock.uptimeMillis();
        if (held && now - heldAt < HOLD_MS / 3 || !available) {
            return;
        }
        heldAt = now;
        if (!held) {
            held = true;
            place(true);
        }
        AndroidUtilities.cancelRunOnUIThread(RELEASE);
        AndroidUtilities.runOnUIThread(RELEASE, HOLD_MS);
    }

    private static void release() {
        held = false;
        place(false);
    }

    private static native void place(boolean fastOnly);

    private static native boolean prepare();
}
