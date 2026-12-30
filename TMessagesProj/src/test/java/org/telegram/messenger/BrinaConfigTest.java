package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Map;

public class BrinaConfigTest {

    private static final String[] KEYS = {
        "plainChatBackground", "hideKeyboardOnChatScroll", "disableJumpToNextChannel", "disableGreetingSticker", "disableInstantCamera",
        "disableVoiceMessageAutoPlay", "disableProximityEvents", "showMessageTime", "askBeforeCall", "hideStories", "dockFolds",
        "disableNumberRounding", "uploadBoost", "prioritizeManualDownloads", "keepTransfersAlive", "fastIpv4Fallback", "preferIPv6",
        "directWithoutProxy", "swipeToAnswer", "keepPlaceOnReply", "formattingStrip", "deleteForEveryone", "unreadOnTop", "showJoinDate", "showForwardTime", "hideChannelBar", "hideGiftButton", "hideBotOpen", "closeBrowserOnDrag", "expandQuotes", "cleanLinks", "keepFileNames",
        "callRecording", "callRecordStereo", "callRecordHigh", "callRecordToDevice"
    };

    private Map<String, Object> stored;

    @Before
    public void setUp() throws Exception {
        stored = FakePreferencesContext.install().values("brinaconfig");
        reload();
    }

    private static void reload() throws Exception {
        final Field loaded = BrinaConfig.class.getDeclaredField("loaded");
        loaded.setAccessible(true);
        loaded.setBoolean(null, false);
        BrinaConfig.load();
    }

    private static boolean value(String key) throws Exception {
        return BrinaConfig.class.getField(key).getBoolean(null);
    }

    @Test
    public void everyToggleIsStoredAndReloaded() throws Exception {
        for (String key : KEYS) {
            final boolean before = value(key);
            assertEquals(key, !before, BrinaConfig.toggle(key));
            assertEquals(key, !before, stored.get(key));
            reload();
            assertEquals(key, !before, value(key));
        }
    }

    @Test
    public void unknownSettingIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> BrinaConfig.toggle("missing"));
    }

    @Test
    public void downloadProfileIsStoredAndClamped() throws Exception {
        assertEquals(BrinaConfig.DOWNLOAD_FAST, BrinaConfig.downloadProfile);
        BrinaConfig.setDownloadProfile(BrinaConfig.DOWNLOAD_EXTREME);
        reload();
        assertEquals(BrinaConfig.DOWNLOAD_EXTREME, BrinaConfig.downloadProfile);
        stored.put("downloadProfile", 99);
        reload();
        assertEquals(BrinaConfig.DOWNLOAD_EXTREME, BrinaConfig.downloadProfile);
    }

    @Test
    public void standardProfileKeepsStockWindow() {
        BrinaConfig.setDownloadProfile(BrinaConfig.DOWNLOAD_STOCK);
        assertEquals(0, BrinaConfig.downloadWindowMb());
        BrinaConfig.setDownloadProfile(BrinaConfig.DOWNLOAD_FAST);
        assertNotEquals(0, BrinaConfig.downloadWindowMb());
    }
}
