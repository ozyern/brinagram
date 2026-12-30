package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

public class HapticEngineTest {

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

    @Test
    public void defaultStrengthsStaySoft() {
        for (HapticTier tier : HapticTier.values()) {
            final float scale = tier.scaleAt(HapticIntensityPreset.SOFT.strength);
            assertTrue(tier.name(), scale >= 0.14f && scale <= 0.42f);
            assertTrue(tier.name(), tier.fallbackMs <= 15 && tier.amplitudeAt(HapticIntensityPreset.MOST) < 128);
        }
    }

    @Test
    public void oneGestureGivesOneCue() {
        assertTrue(HapticEngine.admits(HapticTier.SOFT_TAP, null, 0));
        assertFalse(HapticEngine.admits(HapticTier.SOFT_TAP, HapticTier.SOFT_TAP, 40));
        assertFalse(HapticEngine.admits(HapticTier.TOGGLE_FLIP, HapticTier.SOFT_TAP, 20));
        assertFalse(HapticEngine.admits(HapticTier.THRESHOLD_SNAP, HapticTier.THRESHOLD_SNAP, 120));
        assertTrue(HapticEngine.admits(HapticTier.SOFT_REJECT, HapticTier.SOFT_TAP, 10));
        assertTrue(HapticEngine.admits(HapticTier.MICRO_TICK, HapticTier.MICRO_TICK, 34));
    }

    @Test
    public void offSwitchOfEarlierVersionsIsKept() throws Exception {
        assertEquals(100, BrinaConfig.hapticStrength);
        stored.put("haptics", false);
        reload();
        assertEquals(0, BrinaConfig.hapticStrength);
        BrinaConfig.setHapticStrength(400);
        reload();
        assertEquals(HapticIntensityPreset.MOST, BrinaConfig.hapticStrength);
    }

    @Test
    public void backupRestoresKnownSettingsOnly() {
        BrinaConfig.setHapticStrength(HapticIntensityPreset.FEATHER.strength);
        final Map<String, Object> saved = new HashMap<>(BrinaConfig.snapshot());
        BrinaConfig.setHapticStrength(HapticIntensityPreset.BALANCED.strength);
        saved.put("unknown", true);
        saved.put("cleanLinks", "yes");
        saved.put("avatarCorners", -4.0);
        BrinaConfig.restore(saved);
        assertEquals(HapticIntensityPreset.FEATHER.strength, BrinaConfig.hapticStrength);
        assertFalse(stored.containsKey("unknown"));
        assertTrue(BrinaConfig.cleanLinks);
        assertEquals(1f, BrinaConfig.avatarCorners, 0f);
    }
}
