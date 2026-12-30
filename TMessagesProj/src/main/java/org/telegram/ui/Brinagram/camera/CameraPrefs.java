package org.telegram.ui.Brinagram.camera;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

public final class CameraPrefs {

    public static final String RATIO = "ratio", TIMER = "timer", GRID = "grid", LEVEL = "level", HDR = "hdr", FAST_SHUTTER = "fastShutter",
        FLASH = "flash", STEADY = "steady", VIDEO_HEIGHT = "videoHeight", VIDEO_FPS = "videoFps", HEVC = "hevc", AUDIO_KBPS = "audioKbps",
        PHOTO_SIZE = "photoSize", SOUND = "sound", MIRROR = "mirror", SAVE_COPY = "saveCopy", KEEP_MODE = "keepMode", LAST_VIDEO = "lastVideo",
        HAPTICS = "haptics", WATERMARK = "watermark", MOTION = "motion", NOTE_REAR = "noteRear", MIC_ASKED = "micAsked";

    private static SharedPreferences prefs;

    private CameraPrefs() {}

    private static SharedPreferences prefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences("brinacamera", Context.MODE_PRIVATE);
        }
        return prefs;
    }

    public static boolean is(String key) {
        return prefs().getBoolean(key, on(key));
    }

    private static boolean on(String key) {
        switch (key) {
            case HDR:
            case STEADY:
            case MIRROR:
            case SAVE_COPY:
            case HAPTICS:
                return true;
            default:
                return false;
        }
    }

    public static boolean toggle(String key) {
        final boolean value = !is(key);
        prefs().edit().putBoolean(key, value).apply();
        return value;
    }

    public static void set(String key, boolean value) {
        prefs().edit().putBoolean(key, value).apply();
    }

    public static int get(String key) {
        return prefs().getInt(key, VIDEO_HEIGHT.equals(key) ? 1080 : VIDEO_FPS.equals(key) ? 30 : AUDIO_KBPS.equals(key) ? 128 : 0);
    }

    public static void set(String key, int value) {
        prefs().edit().putInt(key, value).apply();
    }
}
