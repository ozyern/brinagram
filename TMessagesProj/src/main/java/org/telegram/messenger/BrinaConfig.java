package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

public final class BrinaConfig {

    private static final String PREFS = "brinaconfig";
    private static final Object lock = new Object();
    private static volatile boolean loaded;

    public static boolean plainChatBackground = true;
    public static boolean hideKeyboardOnChatScroll;
    public static boolean disableJumpToNextChannel;
    public static boolean disableGreetingSticker;
    public static boolean disableInstantCamera;
    public static boolean disableVoiceMessageAutoPlay;
    public static boolean disableProximityEvents;
    public static boolean showMessageTime;

    public static boolean askBeforeCall = true;
    public static boolean hideStories;
    public static boolean dockFolds = true;
    public static boolean disableNumberRounding;

    public static boolean preferIPv6;

    private BrinaConfig() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void load() {
        if (loaded) {
            return;
        }
        synchronized (lock) {
            if (loaded || ApplicationLoader.applicationContext == null) {
                return;
            }
            final SharedPreferences p = prefs();
            plainChatBackground = p.getBoolean("plainChatBackground", true);
            hideKeyboardOnChatScroll = p.getBoolean("hideKeyboardOnChatScroll", false);
            disableJumpToNextChannel = p.getBoolean("disableJumpToNextChannel", false);
            disableGreetingSticker = p.getBoolean("disableGreetingSticker", false);
            disableInstantCamera = p.getBoolean("disableInstantCamera", false);
            disableVoiceMessageAutoPlay = p.getBoolean("disableVoiceMessageAutoPlay", false);
            disableProximityEvents = p.getBoolean("disableProximityEvents", false);
            showMessageTime = p.getBoolean("showMessageTime", false);
            askBeforeCall = p.getBoolean("askBeforeCall", true);
            hideStories = p.getBoolean("hideStories", false);
            dockFolds = p.getBoolean("dockFolds", true);
            disableNumberRounding = p.getBoolean("disableNumberRounding", false);
            preferIPv6 = p.getBoolean("preferIPv6", false);
            loaded = true;
        }
    }

    public static boolean toggle(String key) {
        load();
        final boolean value;
        switch (key) {
            case "plainChatBackground": value = plainChatBackground = !plainChatBackground; break;
            case "hideKeyboardOnChatScroll": value = hideKeyboardOnChatScroll = !hideKeyboardOnChatScroll; break;
            case "disableJumpToNextChannel": value = disableJumpToNextChannel = !disableJumpToNextChannel; break;
            case "disableGreetingSticker": value = disableGreetingSticker = !disableGreetingSticker; break;
            case "disableInstantCamera": value = disableInstantCamera = !disableInstantCamera; break;
            case "disableVoiceMessageAutoPlay": value = disableVoiceMessageAutoPlay = !disableVoiceMessageAutoPlay; break;
            case "dockFolds": value = dockFolds = !dockFolds; break;
            case "disableProximityEvents": value = disableProximityEvents = !disableProximityEvents; break;
            case "showMessageTime": value = showMessageTime = !showMessageTime; break;
            case "askBeforeCall": value = askBeforeCall = !askBeforeCall; break;
            case "hideStories": value = hideStories = !hideStories; break;
            case "disableNumberRounding": value = disableNumberRounding = !disableNumberRounding; break;
            case "preferIPv6": value = preferIPv6 = !preferIPv6; break;
            default: throw new IllegalArgumentException("Unknown setting " + key);
        }
        prefs().edit().putBoolean(key, value).apply();
        return value;
    }

    public static boolean get(String key) {
        load();
        switch (key) {
            case "plainChatBackground": return plainChatBackground;
            case "hideKeyboardOnChatScroll": return hideKeyboardOnChatScroll;
            case "disableJumpToNextChannel": return disableJumpToNextChannel;
            case "disableGreetingSticker": return disableGreetingSticker;
            case "disableInstantCamera": return disableInstantCamera;
            case "disableVoiceMessageAutoPlay": return disableVoiceMessageAutoPlay;
            case "disableProximityEvents": return disableProximityEvents;
            case "showMessageTime": return showMessageTime;
            case "askBeforeCall": return askBeforeCall;
            case "hideStories": return hideStories;
            case "disableNumberRounding": return disableNumberRounding;
            case "preferIPv6": return preferIPv6;
            default: throw new IllegalArgumentException("Unknown setting " + key);
        }
    }
}
