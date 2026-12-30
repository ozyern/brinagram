package org.telegram.messenger;

public enum BotWebViewVibrationEffect {
    IMPACT_LIGHT(HapticTier.SOFT_TAP),
    IMPACT_MEDIUM(HapticTier.TOGGLE_FLIP),
    IMPACT_HEAVY(HapticTier.THRESHOLD_SNAP),
    IMPACT_RIGID(HapticTier.TOGGLE_FLIP),
    IMPACT_SOFT(HapticTier.SOFT_TAP),
    NOTIFICATION_ERROR(HapticTier.SOFT_REJECT),
    NOTIFICATION_SUCCESS(HapticTier.THRESHOLD_SNAP),
    NOTIFICATION_WARNING(HapticTier.SOFT_REJECT),
    SELECTION_CHANGE(HapticTier.MICRO_TICK),
    APP_ERROR(HapticTier.SOFT_REJECT);

    private final HapticTier tier;

    BotWebViewVibrationEffect(HapticTier tier) {
        this.tier = tier;
    }

    public void vibrate() {
        HapticEngine.play(tier);
    }
}
