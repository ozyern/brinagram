package org.telegram.messenger;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

/** Every touch cue of the app. Calls return at once; the motor is driven from its own thread. */
public final class HapticEngine {

    /** One gesture can reach several callers in the same frame, so cues this close merge into the strongest. */
    private static final long MERGE_MS = 6;

    private static final long STACK_MS = 50;

    private static final HapticTier[] TIERS = HapticTier.values();
    private static final Object LOCK = new Object();
    private static final Runnable DISPATCH = HapticEngine::dispatch;

    private static @Nullable HapticTier pending;
    private static @Nullable HapticTier last;
    private static long lastAt;

    private static @Nullable Handler handler;
    private static @Nullable Vibrator vibrator;
    private static final VibrationEffect[] effects = new VibrationEffect[TIERS.length];
    private static int effectsStrength = -1;

    private HapticEngine() {}

    public static void play(HapticTier tier) {
        if (BrinaConfig.hapticStrength <= 0) {
            return;
        }
        synchronized (LOCK) {
            if (pending != null) {
                if (tier.ordinal() > pending.ordinal()) {
                    pending = tier;
                }
                return;
            }
            if (!admits(tier, last, SystemClock.uptimeMillis() - lastAt)) {
                return;
            }
            pending = tier;
            if (handler == null) {
                final HandlerThread thread = new HandlerThread("haptics");
                thread.start();
                handler = new Handler(thread.getLooper());
            }
            handler.postDelayed(DISPATCH, MERGE_MS);
        }
    }

    /** Repeats wait out their tier's pause; a stronger cue may follow a weaker one sooner, and a rejection right after its tap. */
    static boolean admits(HapticTier tier, @Nullable HapticTier previous, long elapsed) {
        if (previous == null) {
            return true;
        }
        if (previous.ordinal() >= tier.ordinal()) {
            return elapsed >= tier.cooldownMs;
        }
        return tier == HapticTier.SOFT_REJECT || elapsed >= STACK_MS;
    }

    /** Routes the cues that the platform's own widgets ask for. */
    public static boolean perform(int constant) {
        switch (constant) {
            case HapticFeedbackConstants.LONG_PRESS:
                play(HapticTier.THRESHOLD_SNAP);
                break;
            case HapticFeedbackConstants.CLOCK_TICK:
            case HapticFeedbackConstants.TEXT_HANDLE_MOVE:
                play(HapticTier.MICRO_TICK);
                break;
            default:
                play(HapticTier.SOFT_TAP);
                break;
        }
        return true;
    }

    /** The platform adds a full-strength pulse of its own to handled long presses unless the view opts out. */
    public static void setOnLongClickListener(View view, @Nullable View.OnLongClickListener listener) {
        view.setHapticFeedbackEnabled(false);
        view.setOnLongClickListener(listener == null ? null : v -> {
            final boolean handled = listener.onLongClick(v);
            if (handled) {
                play(HapticTier.THRESHOLD_SNAP);
            }
            return handled;
        });
    }

    private static void dispatch() {
        final HapticTier tier;
        synchronized (LOCK) {
            tier = pending;
            pending = null;
            if (tier == null) {
                return;
            }
            last = tier;
            lastAt = SystemClock.uptimeMillis();
        }
        try {
            drive(tier, BrinaConfig.hapticStrength);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @SuppressWarnings("deprecation")
    private static void drive(HapticTier tier, int strength) {
        final Context context = ApplicationLoader.applicationContext;
        if (strength <= 0 || context == null) {
            return;
        }
        if (vibrator == null) {
            vibrator = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? ((VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE)).getDefaultVibrator()
                : (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && Settings.System.getInt(context.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) {
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            vibrator.vibrate(tier.fallbackMs);
            return;
        }
        if (effectsStrength != strength) {
            effectsStrength = strength;
            for (HapticTier each : TIERS) {
                effects[each.ordinal()] = build(vibrator, each, strength);
            }
        }
        final VibrationEffect effect = effects[tier.ordinal()];
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH));
        } else {
            vibrator.vibrate(effect, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build());
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private static VibrationEffect build(Vibrator vibrator, HapticTier tier, int strength) {
        final int primitive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ? primitive(vibrator, tier) : 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && primitive != 0) {
            final VibrationEffect.Composition composition = VibrationEffect.startComposition().addPrimitive(primitive, tier.scaleAt(strength));
            if (tier == HapticTier.SOFT_REJECT) {
                composition.addPrimitive(primitive, tier.scaleAt(strength) * HapticTier.REJECT_ECHO, HapticTier.REJECT_GAP_MS);
            }
            return composition.compose();
        }
        final int amplitude = tier.amplitudeAt(strength);
        if (tier == HapticTier.SOFT_REJECT) {
            return VibrationEffect.createWaveform(new long[] {0, tier.fallbackMs, HapticTier.REJECT_GAP_MS, tier.fallbackMs},
                new int[] {0, amplitude, 0, Math.max(1, Math.round(amplitude * HapticTier.REJECT_ECHO))}, -1);
        }
        return VibrationEffect.createOneShot(tier.fallbackMs, amplitude);
    }

    /** One unsupported primitive silences a whole composition, so the choice is made against the actual motor. */
    @RequiresApi(Build.VERSION_CODES.R)
    private static int primitive(Vibrator vibrator, HapticTier tier) {
        if (tier == HapticTier.THRESHOLD_SNAP && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
            return VibrationEffect.Composition.PRIMITIVE_CLICK;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && tier != HapticTier.TOGGLE_FLIP && tier != HapticTier.THRESHOLD_SNAP
            && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
            return VibrationEffect.Composition.PRIMITIVE_LOW_TICK;
        }
        return vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) ? VibrationEffect.Composition.PRIMITIVE_TICK : 0;
    }
}
