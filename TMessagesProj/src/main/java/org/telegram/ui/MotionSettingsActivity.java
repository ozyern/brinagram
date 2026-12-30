package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.ui.Components.glass.GlassSegmentedControl;
import org.telegram.messenger.HapticIntensityPreset;
import android.content.Context;
import android.view.View;

import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.R;
import org.telegram.ui.Brinagram.motion.MotionSpeedPreset;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class MotionSettingsActivity extends UniversalFragment {

    static final int ID_FIRST_SPEED = 1;
    static final int ID_FIRST_HAPTIC = 10;

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        listView.setPadding(0, 0, 0, bottom);
        listView.setClipToPadding(false);
    }

    @Override
    public View createView(Context context) {
        super.createView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaMotionTitle);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.BrinaMotionSpeed)));
        final MotionSpeedPreset[] speeds = MotionSpeedPreset.values();
        final String[] speedNames = new String[speeds.length];
        for (int i = 0; i < speeds.length; i++) {
            speedNames[i] = getString(speeds[i].title);
        }
        items.add(GlassSegmentedControl.asItem(ID_FIRST_SPEED, null, speedNames, MotionSpeedPreset.of(BrinaConfig.motionSpeed).ordinal(), BrinaConfig::setMotionSpeed));
        items.add(UItem.asShadow(getString(MotionTokens.reduced() ? R.string.BrinaMotionReduced : R.string.BrinaMotionInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaHapticStrength)));
        final HapticIntensityPreset[] strengths = HapticIntensityPreset.values();
        final String[] strengthNames = new String[strengths.length];
        for (int i = 0; i < strengths.length; i++) {
            strengthNames[i] = getString(strengths[i].title);
        }
        items.add(GlassSegmentedControl.asItem(ID_FIRST_HAPTIC, null, strengthNames, chosenStrength(), i -> {
            BrinaConfig.setHapticStrength(strengths[i].strength);
            listView.adapter.update(true);
        }));
        if (BrinaConfig.hapticStrength > 0) {
            items.add(UItem.asIntSlideView(0, HapticIntensityPreset.LEAST, BrinaConfig.hapticStrength, HapticIntensityPreset.MOST, value -> value + "%", this::fineTune));
        }
        items.add(UItem.asShadow(getString(R.string.BrinaHapticInfo)));
    }

    private void fineTune(int strength) {
        final HapticIntensityPreset before = HapticIntensityPreset.of(BrinaConfig.hapticStrength);
        BrinaConfig.setHapticStrength(strength);
        HapticEngine.play(HapticTier.SOFT_TAP);
        final View presets = listView.findViewByItemId(ID_FIRST_HAPTIC);
        if (before != HapticIntensityPreset.of(strength) && presets instanceof GlassSegmentedControl) {
            ((GlassSegmentedControl) presets).select(chosenStrength(), true);
        }
    }

    private static int chosenStrength() {
        final HapticIntensityPreset preset = HapticIntensityPreset.of(BrinaConfig.hapticStrength);
        return preset == null ? -1 : preset.ordinal();
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {}

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
