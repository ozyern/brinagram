package org.telegram.messenger;

import android.content.Context;
import android.os.PowerManager;

/** Keeps the drawing thread off the slowest cores, where one frame takes longer than the display allows. */
public final class RenderCores {

    private static final long AFTER_FIRST_FRAME_MS = 120;

    private static Boolean fast;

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

    private static native boolean place(boolean fastOnly);
}
