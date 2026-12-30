package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.ui.Components.BulletinFactory;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.EmojiFont;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.app.Activity;
import org.telegram.ui.Components.glass.GlassSegmentedControl;
import org.telegram.messenger.HapticEngine;
import org.telegram.messenger.HapticTier;
import org.telegram.ui.Components.EmojiStylePreviewView;
import org.telegram.messenger.EmojiStylePreset;
import org.telegram.messenger.BrinaConfig;
import android.view.ViewGroup;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ColorPicker;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.glass.GlassConfig;
import org.telegram.ui.Components.glass.GlassPreviewView;

import java.util.ArrayList;
import java.util.Locale;

public class GlassSettingsActivity extends UniversalFragment {

    static final int ID_ADVANCED = 1;
    static final int ID_VIBRANCY = 2;
    static final int ID_BLUR = 3;
    static final int ID_MENU_RESOLUTION = 4;
    static final int ID_LENS_HEIGHT = 5;
    static final int ID_LENS_AMOUNT = 6;
    static final int ID_ABERRATION = 7;
    static final int ID_DEPTH = 8;
    static final int ID_SURFACE_TINT = 9;
    static final int ID_SURFACE_OPACITY = 10;
    static final int ID_STYLE_LIQUID = 11;
    static final int ID_PUCK_COLOR = 14;
    static final int ID_PUCK_OPACITY = 15;
    static final int ID_HIGHLIGHT_COLOR = 16;
    static final int ID_HIGHLIGHT_OPACITY = 17;
    static final int ID_ADAPTIVE = 18;
    static final int ID_TEXT_COLOR = 19;
    static final int ID_DOCK = 20;
    static final int ID_MENUS = 21;
    static final int ID_DIALOGS = 22;
    static final int ID_BARS = 23;
    static final int ID_REDUCED = 24;
    static final int ID_CONTRAST = 25;
    static final int ID_REFRACTION = 26;
    static final int ID_GLARE = 27;
    static final int ID_FIRST_EMOJI = 30;
    static final int ID_EMOJI_PREVIEW = 40;
    static final int ID_EMOJI_FONT = 41;
    private static final int REQUEST_EMOJI_FONT = 7311;
    private static final int PREVIEW_HEIGHT = 190;
    private static final int SLIDER_HEIGHT = 104;
    private static final float DETENT = 0.02f;

    private final boolean advanced;
    private GlassPreviewView preview;
    private View intensityView;
    private EmojiStylePreviewView emojiPreview;

    public GlassSettingsActivity() {
        this(false);
    }

    GlassSettingsActivity(boolean advanced) {
        this.advanced = advanced;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(advanced ? R.string.BrinaGlassAdvancedTitle : R.string.BrinaGlassTitle);
    }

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
        emojiPreview = new EmojiStylePreviewView(context);
        intensityView = advanced ? null : createIntensityView(context);
        final FrameLayout content = (FrameLayout) super.createView(context);
        listView.setSections();
        actionBar.setCastShadows(false);
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        preview = new GlassPreviewView(context);
        content.addView(preview, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, PREVIEW_HEIGHT, Gravity.TOP, 12, 8, 12, 0));
        int top = 8 + PREVIEW_HEIGHT + 8;
        if (intensityView != null) {
            content.addView(intensityView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, SLIDER_HEIGHT, Gravity.TOP, 0, top, 0, 0));
            top += SLIDER_HEIGHT;
        }
        ((FrameLayout.LayoutParams) listView.getLayoutParams()).topMargin = dp(top);
        return content;
    }

    private void refresh(boolean store) {
        if (store) {
            GlassConfig.save();
        } else {
            GlassConfig.touch();
        }
        if (preview != null) {
            preview.invalidate();
        }
        redraw(actionBar);
    }

    private static void redraw(View view) {
        view.invalidate();
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                redraw(((ViewGroup) view).getChildAt(i));
            }
        }
    }

    private View createIntensityView(Context context) {
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(6), dp(20), dp(8));
        layout.setClipToPadding(false);
        layout.setClipChildren(false);

        final FrameLayout top = new FrameLayout(context);
        final TextView title = label(context, 16, Theme.key_windowBackgroundWhiteBlackText);
        title.setTypeface(AndroidUtilities.bold());
        title.setText(getString(R.string.BrinaGlassIntensity));
        title.setContentDescription(getString(R.string.BrinaGlassTitle));
        final TextView value = label(context, 15, Theme.key_windowBackgroundWhiteGrayText);
        value.setText(GlassConfig.intensity == GlassConfig.DEFAULT_INTENSITY ? getString(R.string.BrinaGlassBalanced) : percent(GlassConfig.clarity()));
        top.addView(title, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        top.addView(value, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        layout.addView(top, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final SeekBarView slider = new SeekBarView(context);
        slider.setReportChanges(true);
        slider.setPillStyle();
        slider.setProgress(GlassConfig.clarity());
        slider.setDelegate((stop, progress) -> {
            final boolean atDefault = Math.abs(progress - 0.5f) < DETENT;
            final float next = atDefault ? 0.5f : progress;
            if (Math.round(next * 10) != Math.round(GlassConfig.clarity() * 10)) {
                HapticEngine.play(HapticTier.MICRO_TICK);
            }
            GlassConfig.setClarity(next);
            value.setText(atDefault ? getString(R.string.BrinaGlassBalanced) : percent(next));
            refresh(stop);
        });
        layout.addView(slider, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0f, 0, -9, 0, -9, 0));

        final FrameLayout bottom = new FrameLayout(context);
        final TextView clear = label(context, 13, Theme.key_windowBackgroundWhiteGrayText);
        clear.setText(getString(R.string.BrinaGlassClear));
        final TextView tinted = label(context, 13, Theme.key_windowBackgroundWhiteGrayText);
        tinted.setText(getString(R.string.BrinaGlassTinted));
        bottom.addView(clear, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT));
        bottom.addView(tinted, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT));
        layout.addView(bottom, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return layout;
    }

    private static TextView label(Context context, int size, int colorKey) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(Theme.getColor(colorKey));
        return view;
    }

    private static String percent(float value) {
        return Math.round(value * 100f) + "%";
    }

    private static String plain(float value) {
        return String.format(Locale.US, "%.2f", value);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (!advanced) {
            items.add(UItem.asCheck(ID_REFRACTION, getString(R.string.BrinaGlassRefraction)).setChecked(GlassConfig.refraction));
            items.add(UItem.asCheck(ID_GLARE, getString(R.string.BrinaGlassGlare)).setChecked(GlassConfig.glare));
            items.add(UItem.asShadow(getString(GlassConfig.enabled() ? R.string.BrinaLiquidGlassInfo : R.string.BrinaGlassOff)));
            items.add(UItem.asHeader(getString(R.string.BrinaEmojiStyle)));
            items.add(UItem.asCustom(ID_EMOJI_PREVIEW, emojiPreview));
            final EmojiStylePreset[] styles = EmojiStylePreset.values();
            final String[] styleNames = new String[styles.length];
            for (int i = 0; i < styles.length; i++) {
                styleNames[i] = getString(styles[i].title);
            }
            items.add(GlassSegmentedControl.asItem(ID_FIRST_EMOJI, null, styleNames, EmojiStylePreset.current().ordinal(), i -> {
                if (styles[i] == EmojiStylePreset.IMPORTED && !EmojiFont.exists()) {
                    pickEmojiFont();
                } else {
                    BrinaConfig.setEmojiStyle(styles[i]);
                }
                changed();
            }));
            items.add(UItem.asButton(ID_EMOJI_FONT, getString(EmojiFont.exists() ? R.string.BrinaEmojiReplaceFont : R.string.BrinaEmojiImportFont)));
            items.add(UItem.asShadow(getString(R.string.BrinaEmojiInfo)));
            items.add(UItem.asHeader(getString(R.string.BrinaGlassAccessibility)));
            items.add(UItem.asCheck(ID_REDUCED, getString(R.string.BrinaGlassReduced)).setChecked(GlassConfig.reducedTransparency));
            items.add(UItem.asCheck(ID_CONTRAST, getString(R.string.BrinaGlassContrast)).setChecked(GlassConfig.highContrast));
            items.add(UItem.asShadow(getString(R.string.BrinaGlassAccessibilityInfo)));
            items.add(UItem.asHeader(getString(R.string.BrinaGlassMore)));
            items.add(UItem.asButton(ID_ADVANCED, getString(R.string.BrinaGlassAdvanced)));
            items.add(UItem.asShadow(getString(R.string.BrinaGlassAdvancedInfo)));
            return;
        }
        items.add(UItem.asHeader(getString(R.string.BrinaGlassEffects)));
        items.add(UItem.asButton(ID_VIBRANCY, getString(R.string.BrinaGlassVibrancy), plain(GlassConfig.vibrancy)));
        items.add(UItem.asButton(ID_BLUR, getString(R.string.BrinaGlassBlur), String.valueOf(Math.round(GlassConfig.blurRadius))));
        items.add(UItem.asButton(ID_MENU_RESOLUTION, getString(R.string.BrinaGlassMenuResolution), percent(GlassConfig.menuResolution)));
        items.add(UItem.asButton(ID_LENS_HEIGHT, getString(R.string.BrinaGlassLensHeight), plain(GlassConfig.lensHeight)));
        items.add(UItem.asButton(ID_LENS_AMOUNT, getString(R.string.BrinaGlassLensAmount), plain(GlassConfig.lensAmount)));
        items.add(UItem.asCheck(ID_ABERRATION, getString(R.string.BrinaGlassAberration)).setChecked(GlassConfig.chromaticAberration));
        items.add(UItem.asCheck(ID_DEPTH, getString(R.string.BrinaGlassDepth)).setChecked(GlassConfig.depthEffect));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.BrinaGlassStyle)));
        final int[] glassStyles = {GlassConfig.STYLE_LIQUID, GlassConfig.STYLE_BLUR, GlassConfig.STYLE_TRANSPARENT};
        int glassStyle = 0;
        while (glassStyle < glassStyles.length - 1 && glassStyles[glassStyle] != GlassConfig.style) {
            glassStyle++;
        }
        items.add(GlassSegmentedControl.asItem(ID_STYLE_LIQUID, null, new String[] {getString(R.string.BrinaGlassStyleLiquid), getString(R.string.BrinaGlassStyleBlur), getString(R.string.BrinaGlassStyleTransparent)}, glassStyle, i -> {
            GlassConfig.style = glassStyles[i];
            changed();
        }));
        items.add(UItem.asShadow(getString(
            GlassConfig.style == GlassConfig.STYLE_LIQUID ? R.string.BrinaGlassStyleLiquidInfo :
            GlassConfig.style == GlassConfig.STYLE_BLUR ? R.string.BrinaGlassStyleBlurInfo : R.string.BrinaGlassStyleTransparentInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsAppearance)));
        items.add(UItem.asButton(ID_SURFACE_TINT, getString(R.string.BrinaGlassTint), colorName(GlassConfig.surfaceTint)));
        items.add(UItem.asButton(ID_SURFACE_OPACITY, getString(R.string.BrinaGlassTintOpacity), percent(GlassConfig.surfaceOpacity)));
        items.add(UItem.asButton(ID_PUCK_COLOR, getString(R.string.BrinaGlassPuck), colorName(GlassConfig.puckColor)));
        items.add(UItem.asButton(ID_PUCK_OPACITY, getString(R.string.BrinaGlassPuckOpacity), percent(GlassConfig.puckOpacity)));
        items.add(UItem.asButton(ID_HIGHLIGHT_COLOR, getString(R.string.BrinaGlassHighlight), colorName(GlassConfig.highlightColor)));
        items.add(UItem.asButton(ID_HIGHLIGHT_OPACITY, getString(R.string.BrinaGlassHighlightOpacity), percent(GlassConfig.highlightOpacity)));
        items.add(UItem.asCheck(ID_ADAPTIVE, getString(R.string.BrinaGlassAdaptive)).setChecked(GlassConfig.adaptiveContrast));
        if (!GlassConfig.adaptiveContrast) {
            items.add(UItem.asButton(ID_TEXT_COLOR, getString(R.string.BrinaGlassText), colorName(GlassConfig.textColor)));
        }
        items.add(UItem.asShadow(getString(R.string.BrinaGlassAdaptiveInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaGlassComponents)));
        items.add(UItem.asCheck(ID_DOCK, getString(R.string.BrinaGlassDock)).setChecked(GlassConfig.dockEnabled));
        items.add(UItem.asCheck(ID_MENUS, getString(R.string.BrinaGlassMenus)).setChecked(GlassConfig.menusEnabled));
        items.add(UItem.asCheck(ID_DIALOGS, getString(R.string.BrinaGlassDialogs)).setChecked(GlassConfig.dialogsEnabled));
        items.add(UItem.asCheck(ID_BARS, getString(R.string.BrinaGlassBars)).setChecked(GlassConfig.barsEnabled));
        items.add(UItem.asShadow(null));
    }

    private static CharSequence colorName(int color) {
        return color == 0 ? getString(R.string.BrinaGlassThemeColor) : String.format(Locale.US, "#%06X", color & 0xFFFFFF);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final boolean dark = Theme.isCurrentThemeDark();
        switch (item.id) {
            case ID_EMOJI_FONT:
                pickEmojiFont();
                break;
            case ID_ADVANCED:
                presentFragment(new GlassSettingsActivity(true));
                return;
            case ID_VIBRANCY:
                slider(R.string.BrinaGlassVibrancy, R.string.BrinaGlassVibrancyInfo, 0, 2, GlassConfig.DEFAULT_VIBRANCY, () -> GlassConfig.vibrancy, v -> GlassConfig.vibrancy = v, GlassSettingsActivity::plain);
                return;
            case ID_BLUR:
                slider(R.string.BrinaGlassBlur, R.string.BrinaGlassBlurInfo, 0, 100, GlassConfig.DEFAULT_BLUR, () -> GlassConfig.blurRadius, v -> GlassConfig.blurRadius = Math.round(v), v -> String.valueOf(Math.round(v)));
                return;
            case ID_MENU_RESOLUTION:
                slider(R.string.BrinaGlassMenuResolution, R.string.BrinaGlassMenuResolutionInfo, 0.3f, 1, GlassConfig.DEFAULT_MENU_RESOLUTION, () -> GlassConfig.menuResolution, v -> GlassConfig.menuResolution = v, GlassSettingsActivity::percent);
                return;
            case ID_LENS_HEIGHT:
                slider(R.string.BrinaGlassLensHeight, R.string.BrinaGlassLensHeightInfo, 0, 2, GlassConfig.DEFAULT_LENS_HEIGHT, () -> GlassConfig.lensHeight, v -> GlassConfig.lensHeight = v, GlassSettingsActivity::plain);
                return;
            case ID_LENS_AMOUNT:
                slider(R.string.BrinaGlassLensAmount, R.string.BrinaGlassLensAmountInfo, 0, 2, GlassConfig.DEFAULT_LENS_AMOUNT, () -> GlassConfig.lensAmount, v -> GlassConfig.lensAmount = v, GlassSettingsActivity::plain);
                return;
            case ID_SURFACE_OPACITY:
                slider(R.string.BrinaGlassTintOpacity, R.string.BrinaGlassTintOpacityInfo, 0, 1, GlassConfig.DEFAULT_SURFACE_OPACITY, () -> GlassConfig.surfaceOpacity, v -> GlassConfig.surfaceOpacity = v, GlassSettingsActivity::percent);
                return;
            case ID_PUCK_OPACITY:
                slider(R.string.BrinaGlassPuckOpacity, R.string.BrinaGlassPuckOpacityInfo, 0, 1, GlassConfig.DEFAULT_PUCK_OPACITY, () -> GlassConfig.puckOpacity, v -> GlassConfig.puckOpacity = v, GlassSettingsActivity::percent);
                return;
            case ID_HIGHLIGHT_OPACITY:
                slider(R.string.BrinaGlassHighlightOpacity, R.string.BrinaGlassHighlightOpacityInfo, 0, 1, GlassConfig.DEFAULT_HIGHLIGHT_OPACITY, () -> GlassConfig.highlightOpacity, v -> GlassConfig.highlightOpacity = v, GlassSettingsActivity::percent);
                return;
            case ID_SURFACE_TINT:
                color(R.string.BrinaGlassTint, R.string.BrinaGlassTintInfo, GlassConfig.surfaceTint, GlassConfig.defaultSurfaceTint(dark), c -> GlassConfig.surfaceTint = c);
                return;
            case ID_PUCK_COLOR:
                color(R.string.BrinaGlassPuck, R.string.BrinaGlassPuckInfo, GlassConfig.puckColor, dark ? 0xFF2E2E2E : 0xFFD1D1D1, c -> GlassConfig.puckColor = c);
                return;
            case ID_HIGHLIGHT_COLOR:
                color(R.string.BrinaGlassHighlight, R.string.BrinaGlassHighlightInfo, GlassConfig.highlightColor, dark ? 0xFFE8E8E8 : 0xFFFFFFFF, c -> GlassConfig.highlightColor = c);
                return;
            case ID_TEXT_COLOR:
                color(R.string.BrinaGlassText, R.string.BrinaGlassTextInfo, GlassConfig.textColor, dark ? 0xFFFFFFFF : 0xFF1A1A1A, c -> GlassConfig.textColor = c);
                return;
            case ID_ABERRATION:
                GlassConfig.chromaticAberration = !GlassConfig.chromaticAberration;
                break;
            case ID_DEPTH:
                GlassConfig.depthEffect = !GlassConfig.depthEffect;
                break;
            case ID_ADAPTIVE:
                GlassConfig.adaptiveContrast = !GlassConfig.adaptiveContrast;
                break;
            case ID_DOCK:
                GlassConfig.dockEnabled = !GlassConfig.dockEnabled;
                break;
            case ID_MENUS:
                GlassConfig.menusEnabled = !GlassConfig.menusEnabled;
                break;
            case ID_DIALOGS:
                GlassConfig.dialogsEnabled = !GlassConfig.dialogsEnabled;
                break;
            case ID_REFRACTION:
                GlassConfig.refraction = !GlassConfig.refraction;
                break;
            case ID_GLARE:
                GlassConfig.glare = !GlassConfig.glare;
                break;
            case ID_REDUCED:
                GlassConfig.reducedTransparency = !GlassConfig.reducedTransparency;
                break;
            case ID_CONTRAST:
                GlassConfig.highContrast = !GlassConfig.highContrast;
                break;
            case ID_BARS:
                GlassConfig.barsEnabled = !GlassConfig.barsEnabled;
                break;
            default:
                return;
        }
        changed();
    }

    private void pickEmojiFont() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQUEST_EMOJI_FONT);
        } catch (ActivityNotFoundException e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_EMOJI_FONT || resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            final boolean installed = EmojiFont.install(data.getData());
            AndroidUtilities.runOnUIThread(() -> {
                if (installed) {
                    BrinaConfig.setEmojiStyle(EmojiStylePreset.IMPORTED);
                    changed();
                    final View control = listView == null ? null : listView.findViewByItemId(ID_FIRST_EMOJI);
                    if (control instanceof GlassSegmentedControl) {
                        ((GlassSegmentedControl) control).select(EmojiStylePreset.IMPORTED.ordinal(), true);
                    }
                }
                if (getContext() != null) {
                    BulletinFactory.of(this).createSimpleBulletin(installed ? R.raw.contact_check : R.raw.error,
                        getString(installed ? R.string.BrinaEmojiFontDone : R.string.BrinaEmojiFontBad)).show();
                }
            });
        });
    }

    private void changed() {
        refresh(true);
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    private interface Get { float get(); }
    private interface Set { void set(float value); }
    private interface SetColor { void set(int color); }
    private interface Format { String format(float value); }

    private void slider(int title, int info, float min, float max, float byDefault, Get get, Set set, Format format) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final float before = get.get();
        final boolean[] kept = {false};
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), 0, dp(24), dp(4));

        final TextView about = label(context, 14, Theme.key_dialogTextGray2);
        about.setText(getString(info));
        about.setGravity(Gravity.CENTER);
        layout.addView(about, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final TextView value = label(context, 22, Theme.key_dialogTextBlack);
        value.setTypeface(AndroidUtilities.bold());
        value.setGravity(Gravity.CENTER);
        value.setText(format.format(before));
        layout.addView(value, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0, 14, 0, 4));

        final SeekBarView slider = new SeekBarView(context);
        slider.setReportChanges(true);
        slider.setPillStyle();
        slider.setProgress((before - min) / (max - min));
        slider.setDelegate((stop, progress) -> {
            set.set(min + (max - min) * progress);
            value.setText(format.format(get.get()));
            refresh(false);
        });
        layout.addView(slider, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 38));

        final AlertDialog dialog = new AlertDialog.Builder(context, getResourceProvider())
            .setTitle(getString(title))
            .setView(layout)
            .setPositiveButton(getString(R.string.OK), (d, which) -> {
                kept[0] = true;
                changed();
            })
            .setNeutralButton(getString(R.string.Reset), (d, which) -> {
                kept[0] = true;
                set.set(byDefault);
                changed();
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .create();
        showDialog(dialog, false, d -> {
            if (!kept[0]) {
                set.set(before);
                refresh(false);
            }
        });
    }

    private void color(int title, int info, int current, int themed, SetColor set) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider())
            .setTitle(getString(title))
            .setMessage(getString(info))
            .setPositiveButton(getString(R.string.BrinaGlassPickColor), (d, which) -> pick(current != 0 ? current : themed, set))
            .setNegativeButton(getString(R.string.Cancel), null);
        if (current != 0) {
            builder.setNeutralButton(getString(R.string.BrinaGlassThemeColor), (d, which) -> {
                set.set(0);
                changed();
            });
        }
        showDialog(builder.create());
    }

    private void pick(int from, SetColor set) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final ColorPicker picker = new ColorPicker(context, false, (color, num, applyNow) -> {
            if (num == 0) {
                set.set(color | 0xFF000000);
                refresh(true);
            }
        }) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(300), MeasureSpec.EXACTLY));
            }
        };
        picker.setColor(from, 0);
        picker.setType(-1, true, 1, 1, false, 0, false);
        final BottomSheet sheet = new BottomSheet(context, false);
        sheet.setCustomView(picker);
        sheet.setDimBehind(false);
        showDialog(sheet, d -> changed());
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
