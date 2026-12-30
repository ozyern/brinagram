package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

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
        for (MotionSpeedPreset preset : MotionSpeedPreset.values()) {
            items.add(UItem.asRadio(ID_FIRST_SPEED + preset.ordinal(), getString(preset.title)).setChecked(MotionSpeedPreset.of(BrinaConfig.motionSpeed) == preset));
        }
        items.add(UItem.asShadow(getString(MotionTokens.reduced() ? R.string.BrinaMotionReduced : R.string.BrinaMotionInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaHapticStrength)));
        for (HapticIntensityPreset preset : HapticIntensityPreset.values()) {
            items.add(UItem.asRadio(ID_FIRST_HAPTIC + preset.ordinal(), getString(preset.title)).setChecked(preset.strength == BrinaConfig.hapticStrength));
        }
        if (BrinaConfig.hapticStrength > 0) {
            items.add(UItem.asIntSlideView(0, HapticIntensityPreset.LEAST, BrinaConfig.hapticStrength, HapticIntensityPreset.MOST, value -> value + "%", this::fineTune));
        }
        items.add(UItem.asShadow(getString(R.string.BrinaHapticInfo)));
    }

    private void fineTune(int strength) {
        final HapticIntensityPreset before = HapticIntensityPreset.of(BrinaConfig.hapticStrength);
        BrinaConfig.setHapticStrength(strength);
        HapticEngine.play(HapticTier.SOFT_TAP);
        if (before != HapticIntensityPreset.of(strength)) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final int haptic = item.id - ID_FIRST_HAPTIC;
        if (haptic >= 0 && haptic < HapticIntensityPreset.values().length) {
            BrinaConfig.setHapticStrength(HapticIntensityPreset.values()[haptic].strength);
            HapticEngine.play(HapticTier.TOGGLE_FLIP);
            listView.adapter.update(true);
            return;
        }
        final int preset = item.id - ID_FIRST_SPEED;
        if (preset < 0 || preset >= MotionSpeedPreset.values().length) {
            return;
        }
        BrinaConfig.setMotionSpeed(preset);
        HapticEngine.play(HapticTier.TOGGLE_FLIP);
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
