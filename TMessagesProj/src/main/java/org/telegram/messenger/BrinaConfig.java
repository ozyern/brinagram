package org.telegram.messenger;

import java.util.Map;
import java.util.LinkedHashMap;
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

    public static int hapticStrength = HapticIntensityPreset.SOFT.strength;
    public static boolean cleanLinks = true;
    public static boolean keepFileNames = true;
    public static float avatarCorners = 1f;

    public static boolean keepPlaceOnReply;
    public static boolean formattingStrip;
    public static boolean deleteForEveryone;
    public static boolean unreadOnTop;
    public static boolean showJoinDate;
    public static boolean showForwardTime;
    public static boolean hideChannelBar;
    public static boolean hideGiftButton;
    public static boolean hideBotOpen;
    public static boolean closeBrowserOnDrag;
    public static boolean expandQuotes;
    public static boolean swipeToAnswer;
    public static boolean callRecording;
    public static boolean callRecordStereo;
    public static boolean callRecordHigh;
    public static boolean callRecordToDevice;
    public static int callAutoRecord, callRecordKeepDays, callRecordCapMb;
    public static String callRecordPeople = "";
    public static int motionSpeed = 1;
    public static int emojiStyle;

    public static void setEmojiStyle(EmojiStylePreset style) {
        emojiStyle = style.ordinal();
        prefs().edit().putInt("emojiStyle", emojiStyle).apply();
        Emoji.onStyleChanged();
    }

    public static void setMotionSpeed(int preset) {
        motionSpeed = preset;
        prefs().edit().putInt("motionSpeed", preset).apply();
    }

    public static void setHapticStrength(int strength) {
        hapticStrength = HapticIntensityPreset.clamp(strength);
        prefs().edit().putInt("hapticStrength", hapticStrength).apply();
    }

    public static void setCallAutoRecord(int mode) {
        callAutoRecord = mode;
        prefs().edit().putInt("callAutoRecord", mode).apply();
    }

    public static void setCallRecordLimits(int days, int megabytes) {
        callRecordKeepDays = days;
        callRecordCapMb = megabytes;
        prefs().edit().putInt("callRecordKeepDays", days).putInt("callRecordCapMb", megabytes).apply();
    }

    public static void setCallRecordPeople(String ids) {
        callRecordPeople = ids;
        prefs().edit().putString("callRecordPeople", ids).apply();
    }

    public static final int DOCK_TABS = 4;
    private static final int[] dockGestures = new int[DOCK_TABS * 2];

    private static final String[] SWITCHES = {
        "plainChatBackground", "hideKeyboardOnChatScroll", "disableJumpToNextChannel", "disableGreetingSticker", "disableInstantCamera",
        "disableVoiceMessageAutoPlay", "disableProximityEvents", "showMessageTime", "askBeforeCall", "hideStories", "dockFolds",
        "disableNumberRounding", "uploadBoost", "prioritizeManualDownloads", "keepTransfersAlive", "fastIpv4Fallback", "preferIPv6",
        "directWithoutProxy", "swipeToAnswer", "keepPlaceOnReply", "formattingStrip", "deleteForEveryone", "unreadOnTop", "showJoinDate",
        "showForwardTime", "hideChannelBar", "hideGiftButton", "hideBotOpen", "closeBrowserOnDrag", "expandQuotes", "cleanLinks", "keepFileNames",
        "callRecording", "callRecordStereo", "callRecordHigh", "callRecordToDevice"
    };

    static Map<String, Object> snapshot() {
        load();
        final Map<String, Object> values = new LinkedHashMap<>();
        for (String key : SWITCHES) {
            values.put(key, get(key));
        }
        values.put("hapticStrength", hapticStrength);
        values.put("motionSpeed", motionSpeed);
        values.put("emojiStyle", emojiStyle);
        values.put("downloadProfile", downloadProfile);
        values.put("avatarCorners", avatarCorners);
        values.put("selectionMenu", selectionMenu());
        values.put("callAutoRecord", callAutoRecord);
        values.put("callRecordKeepDays", callRecordKeepDays);
        values.put("callRecordCapMb", callRecordCapMb);
        values.put("callRecordPeople", callRecordPeople);
        for (int i = 0; i < dockGestures.length; i++) {
            values.put("dockGesture" + i, dockGestures[i]);
        }
        return values;
    }

    static void restore(Map<String, ?> source) {
        SettingsBackup.restore(source, snapshot(), prefs().edit());
        loaded = false;
        load();
    }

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
            hapticStrength = HapticIntensityPreset.clamp(p.getInt("hapticStrength", p.getBoolean("haptics", true) ? HapticIntensityPreset.SOFT.strength : 0));
            cleanLinks = p.getBoolean("cleanLinks", true);
            keepFileNames = p.getBoolean("keepFileNames", true);
            avatarCorners = Math.max(0f, Math.min(1f, p.getFloat("avatarCorners", 1f)));
            keepPlaceOnReply = p.getBoolean("keepPlaceOnReply", false);
            formattingStrip = p.getBoolean("formattingStrip", false);
            deleteForEveryone = p.getBoolean("deleteForEveryone", false);
            unreadOnTop = p.getBoolean("unreadOnTop", false);
            showJoinDate = p.getBoolean("showJoinDate", false);
            showForwardTime = p.getBoolean("showForwardTime", false);
            hideChannelBar = p.getBoolean("hideChannelBar", false);
            hideGiftButton = p.getBoolean("hideGiftButton", false);
            hideBotOpen = p.getBoolean("hideBotOpen", false);
            closeBrowserOnDrag = p.getBoolean("closeBrowserOnDrag", false);
            expandQuotes = p.getBoolean("expandQuotes", false);
            swipeToAnswer = p.getBoolean("swipeToAnswer", false);
            callRecording = p.getBoolean("callRecording", false);
            callRecordStereo = p.getBoolean("callRecordStereo", false);
            callRecordHigh = p.getBoolean("callRecordHigh", false);
            callRecordToDevice = p.getBoolean("callRecordToDevice", false);
            callAutoRecord = p.getInt("callAutoRecord", 0);
            callRecordKeepDays = Math.max(0, p.getInt("callRecordKeepDays", 0));
            callRecordCapMb = Math.max(0, p.getInt("callRecordCapMb", 0));
            callRecordPeople = p.getString("callRecordPeople", "");
            motionSpeed = p.getInt("motionSpeed", 1);
            emojiStyle = p.getInt("emojiStyle", 0);
            for (int i = 0; i < dockGestures.length; i++) {
                dockGestures[i] = p.getInt("dockGesture" + i, 0);
            }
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
            case "cleanLinks": value = cleanLinks = !cleanLinks; break;
            case "keepFileNames": value = keepFileNames = !keepFileNames; break;
            case "keepPlaceOnReply": value = keepPlaceOnReply = !keepPlaceOnReply; break;
            case "formattingStrip": value = formattingStrip = !formattingStrip; break;
            case "deleteForEveryone": value = deleteForEveryone = !deleteForEveryone; break;
            case "unreadOnTop": value = unreadOnTop = !unreadOnTop; break;
            case "showJoinDate": value = showJoinDate = !showJoinDate; break;
            case "showForwardTime": value = showForwardTime = !showForwardTime; break;
            case "hideChannelBar": value = hideChannelBar = !hideChannelBar; break;
            case "hideGiftButton": value = hideGiftButton = !hideGiftButton; break;
            case "hideBotOpen": value = hideBotOpen = !hideBotOpen; break;
            case "closeBrowserOnDrag": value = closeBrowserOnDrag = !closeBrowserOnDrag; break;
            case "expandQuotes": value = expandQuotes = !expandQuotes; break;
            case "swipeToAnswer": value = swipeToAnswer = !swipeToAnswer; break;
            case "callRecording": value = callRecording = !callRecording; break;
            case "callRecordStereo": value = callRecordStereo = !callRecordStereo; break;
            case "callRecordHigh": value = callRecordHigh = !callRecordHigh; break;
            case "callRecordToDevice": value = callRecordToDevice = !callRecordToDevice; break;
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
            case "dockFolds": return dockFolds;
            case "disableNumberRounding": return disableNumberRounding;
            case "uploadBoost": return uploadBoost;
            case "prioritizeManualDownloads": return prioritizeManualDownloads;
            case "keepTransfersAlive": return keepTransfersAlive;
            case "fastIpv4Fallback": return fastIpv4Fallback;
            case "directWithoutProxy": return directWithoutProxy;
            case "keepPlaceOnReply": return keepPlaceOnReply;
            case "formattingStrip": return formattingStrip;
            case "deleteForEveryone": return deleteForEveryone;
            case "unreadOnTop": return unreadOnTop;
            case "showJoinDate": return showJoinDate;
            case "showForwardTime": return showForwardTime;
            case "hideChannelBar": return hideChannelBar;
            case "hideGiftButton": return hideGiftButton;
            case "hideBotOpen": return hideBotOpen;
            case "closeBrowserOnDrag": return closeBrowserOnDrag;
            case "expandQuotes": return expandQuotes;
            case "swipeToAnswer": return swipeToAnswer;
            case "callRecording": return callRecording;
            case "callRecordStereo": return callRecordStereo;
            case "callRecordHigh": return callRecordHigh;
            case "callRecordToDevice": return callRecordToDevice;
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

    public static int dockGesture(int tab, boolean doubleTap) {
        load();
        return dockGestures[tab * 2 + (doubleTap ? 1 : 0)];
    }

    public static void setDockGesture(int tab, boolean doubleTap, int action) {
        final int index = tab * 2 + (doubleTap ? 1 : 0);
        dockGestures[index] = action;
        prefs().edit().putInt("dockGesture" + index, action).apply();
    }

    public static String selectionMenu() {
        return prefs().getString("selectionMenu", "");
    }

    public static void setSelectionMenu(String value) {
        prefs().edit().putString("selectionMenu", value).apply();
    }
}
