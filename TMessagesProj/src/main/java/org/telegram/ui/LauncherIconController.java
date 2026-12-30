package org.telegram.ui;

import android.content.res.Resources;
import android.content.res.Configuration;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.Components.glass.LogoMotion;

public class LauncherIconController {

    public static void tryFixLauncherIconIfNeeded() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) {
                return;
            }
        }

        setIcon(LauncherIcon.DEFAULT);
    }

    public static LauncherIcon current() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) {
                return icon;
            }
        }
        return LauncherIcon.DEFAULT;
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int i = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return i == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || i == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.DEFAULT;
    }

    public static void setIcon(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        for (LauncherIcon i : LauncherIcon.values()) {
            pm.setComponentEnabledSetting(i.getComponentName(ctx), i == icon ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED :
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        }
    }

    /** The system draws the first frame of the next start by itself; it has to be in the colour the splash begins with. */
    public static void matchSplash(Activity activity, LauncherIcon icon) {
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.getSplashScreen().setSplashScreenTheme(icon == LauncherIcon.DEFAULT ? R.style.Theme_TMessages_Start : icon.powder ? R.style.Theme_TMessages_Start_Powder : R.style.Theme_TMessages_Start_Espresso);
        }
    }

    public enum LauncherIcon {
        DEFAULT("DefaultIcon", R.drawable.brina_logo_cat_glam_espresso, R.string.AppIconCatAuto, LogoMotion.Shape.CAT, false, 0xFFF8E8CF),
        CAT_POWDER("PowderCatIcon", R.drawable.brina_logo_cat_glam_powder_blue, R.string.AppIconCatBlue, LogoMotion.Shape.CAT, true, 0xFFFFFFFF),
        KISS("KissIcon", R.drawable.brina_logo_kiss_espresso, R.string.AppIconKiss, LogoMotion.Shape.KISS, false, 0xFFF8E8CF),
        KISS_POWDER("PowderKissIcon", R.drawable.brina_logo_kiss_powder_blue, R.string.AppIconKissBlue, LogoMotion.Shape.KISS, true, 0xFFD2243F),
        RIBBON("RibbonIcon", R.drawable.brina_logo_ribbon_b_espresso, R.string.AppIconRibbon, LogoMotion.Shape.RIBBON, false, 0xFFF8E8CF),
        RIBBON_POWDER("PowderRibbonIcon", R.drawable.brina_logo_ribbon_b_powder_blue, R.string.AppIconRibbonBlue, LogoMotion.Shape.RIBBON, true, 0xFFFFFBF3);

        public final String key;
        /** A whole adaptive icon layer, of which launchers show the middle two thirds. */
        public final int artwork;
        public final int title;
        public final LogoMotion.Shape shape;
        public final boolean powder;
        public final int ink;

        private ComponentName componentName;

        /** The default icon follows the light or dark setting of the phone, not the theme of the app. */
        public LauncherIcon seen() {
            final int night = Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return this == DEFAULT && night != Configuration.UI_MODE_NIGHT_YES ? CAT_POWDER : this;
        }

        public ComponentName getComponentName(Context ctx) {
            if (componentName == null) {
                componentName = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            }
            return componentName;
        }

        LauncherIcon(String key, int artwork, int title, LogoMotion.Shape shape, boolean powder, int ink) {
            this.key = key;
            this.artwork = artwork;
            this.title = title;
            this.shape = shape;
            this.powder = powder;
            this.ink = ink;
        }
    }
}
