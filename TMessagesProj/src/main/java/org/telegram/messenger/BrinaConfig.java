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

    public static final int DOWNLOAD_STOCK = 0, DOWNLOAD_FAST = 1, DOWNLOAD_EXTREME = 2;
    public static int downloadProfile = DOWNLOAD_FAST;
    public static boolean uploadBoost = true;
    public static boolean prioritizeManualDownloads = true;
    public static boolean keepTransfersAlive = true;
    public static boolean fastIpv4Fallback = true;
    public static boolean directWithoutProxy;

    public static boolean haptics = true;
    public static boolean cleanLinks = true;
    public static boolean keepFileNames = true;
    public static float avatarCorners = 1f;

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
            downloadProfile = Math.max(DOWNLOAD_STOCK, Math.min(DOWNLOAD_EXTREME, p.getInt("downloadProfile", DOWNLOAD_FAST)));
            uploadBoost = p.getBoolean("uploadBoost", true);
            prioritizeManualDownloads = p.getBoolean("prioritizeManualDownloads", true);
            keepTransfersAlive = p.getBoolean("keepTransfersAlive", true);
            fastIpv4Fallback = p.getBoolean("fastIpv4Fallback", true);
            directWithoutProxy = p.getBoolean("directWithoutProxy", false);
            haptics = p.getBoolean("haptics", true);
            cleanLinks = p.getBoolean("cleanLinks", true);
            keepFileNames = p.getBoolean("keepFileNames", true);
            avatarCorners = Math.max(0f, Math.min(1f, p.getFloat("avatarCorners", 1f)));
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
            case "uploadBoost": value = uploadBoost = !uploadBoost; break;
            case "prioritizeManualDownloads": value = prioritizeManualDownloads = !prioritizeManualDownloads; break;
            case "keepTransfersAlive": value = keepTransfersAlive = !keepTransfersAlive; break;
            case "fastIpv4Fallback": value = fastIpv4Fallback = !fastIpv4Fallback; break;
            case "directWithoutProxy": value = directWithoutProxy = !directWithoutProxy; break;
            case "haptics": value = haptics = !haptics; break;
            case "cleanLinks": value = cleanLinks = !cleanLinks; break;
            case "keepFileNames": value = keepFileNames = !keepFileNames; break;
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
            case "uploadBoost": return uploadBoost;
            case "prioritizeManualDownloads": return prioritizeManualDownloads;
            case "keepTransfersAlive": return keepTransfersAlive;
            case "fastIpv4Fallback": return fastIpv4Fallback;
            case "directWithoutProxy": return directWithoutProxy;
            case "haptics": return haptics;
            case "cleanLinks": return cleanLinks;
            case "keepFileNames": return keepFileNames;
            case "preferIPv6": return preferIPv6;
            default: throw new IllegalArgumentException("Unknown setting " + key);
        }
    }

    public static void setAvatarCorners(float value) {
        load();
        avatarCorners = value;
        prefs().edit().putFloat("avatarCorners", value).apply();
    }

    /** Corner radius in px for an avatar whose full circle has this radius in dp. */
    public static int avatarRadius(float circleDp) {
        load();
        return AndroidUtilities.dp(circleDp * (0.3f + 0.7f * avatarCorners));
    }

    public static void setDownloadProfile(int value) {
        load();
        downloadProfile = value;
        prefs().edit().putInt("downloadProfile", value).apply();
    }

    /** Bytes in flight per data center, in MB. Values at or below Telegram's own window change nothing. */
    public static int downloadWindowMb() {
        load();
        return downloadProfile == DOWNLOAD_EXTREME ? 8 : downloadProfile == DOWNLOAD_FAST ? 4 : 0;
    }
}
