package org.telegram.messenger;

import android.content.ComponentCallbacks2;
import android.content.res.Configuration;

import org.telegram.ui.Components.ForegroundDetector;

/** Gives memory back when nobody looks at the app, and after a screen that used a lot of it was closed. */
public final class MemoryTrimmer implements ComponentCallbacks2, ForegroundDetector.Listener {

    private static final long LEAVE_APP_MS = 5_000, LEAVE_SCREEN_MS = 2_500;

    private static final MemoryTrimmer INSTANCE = new MemoryTrimmer();
    private static final Runnable RETURN_PAGES = MemoryTrimmer::returnFreePages;

    private final Runnable trim = this::trim;

    private MemoryTrimmer() {}

    public static void start() {
        ForegroundDetector.getInstance().addListener(INSTANCE);
        ApplicationLoader.applicationContext.registerComponentCallbacks(INSTANCE);
    }

    public static void onScreenClosed() {
        Utilities.globalQueue.cancelRunnable(RETURN_PAGES);
        Utilities.globalQueue.postRunnable(RETURN_PAGES, LEAVE_SCREEN_MS);
    }

    @Override
    public void onBecameForeground() {
        AndroidUtilities.cancelRunOnUIThread(trim);
    }

    @Override
    public void onBecameBackground() {
        AndroidUtilities.cancelRunOnUIThread(trim);
        AndroidUtilities.runOnUIThread(trim, LEAVE_APP_MS);
    }

    @Override
    public void onTrimMemory(int level) {
        if (level == TRIM_MEMORY_UI_HIDDEN) {
            dropCaches();
        } else if (level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_BACKGROUND) {
            trim();
        }
    }

    @Override
    public void onLowMemory() {
        trim();
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {}

    /**
     * Images that are still on a screen stay loaded, so coming back shows no gaps. The system frees textures right after
     * the hidden callback, so anything dropped later would keep its graphics memory until the next frame.
     */
    private static void dropCaches() {
        ImageLoader.getInstance().clearMemory();
        Emoji.trimMemory();
    }

    private void trim() {
        dropCaches();
        Utilities.globalQueue.cancelRunnable(RETURN_PAGES);
        Utilities.globalQueue.postRunnable(() -> {
            Runtime.getRuntime().gc();
            Utilities.globalQueue.postRunnable(RETURN_PAGES, 500);
        });
    }

    private static native void returnFreePages();
}
