package org.telegram.ui.Components.glass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Before;
import org.junit.Test;
import org.telegram.messenger.FakePreferencesContext;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class GlassPresetTest {

    private Map<String, Object> stored;

    @Before
    public void setUp() {
        stored = FakePreferencesContext.install().values("brinaglass");
    }

    private static void reload() throws Exception {
        final Method load = GlassConfig.class.getDeclaredMethod("load");
        load.setAccessible(true);
        load.invoke(null);
    }

    @Test
    public void presetSurvivesSaveAndLoad() throws Exception {
        for (GlassPreset preset : GlassPreset.values()) {
            preset.apply();
            GlassConfig.style = -1;
            GlassConfig.intensity = GlassConfig.vibrancy = GlassConfig.blurRadius = -1;
            GlassConfig.lensHeight = GlassConfig.lensAmount = GlassConfig.surfaceOpacity = -1;
            GlassConfig.chromaticAberration = !preset.aberration;
            assertNull(GlassPreset.current());
            reload();
            assertSame(preset, GlassPreset.current());
        }
    }

    @Test
    public void presetLeavesOtherChoicesAlone() {
        GlassConfig.surfaceTint = 0xFF123456;
        GlassConfig.dockEnabled = false;
        GlassPreset.CLEAR.apply();
        assertEquals(0xFF123456, stored.get("surfaceTint"));
        assertEquals(false, stored.get("dockEnabled"));
    }

    @Test
    public void changedValueIsNoLongerAPreset() {
        GlassPreset.FROSTED.apply();
        GlassConfig.intensity += 0.1f;
        assertNull(GlassPreset.current());
    }

    @Test
    public void presetKeysAreUnique() {
        final Set<String> keys = new HashSet<>();
        for (GlassPreset preset : GlassPreset.values()) {
            keys.add(preset.key);
        }
        assertEquals(GlassPreset.values().length, keys.size());
    }
}
