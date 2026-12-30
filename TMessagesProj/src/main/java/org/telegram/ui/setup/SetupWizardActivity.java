package org.telegram.ui.setup;

import org.telegram.ui.LauncherIconController;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.BitmapFactory;
import android.content.res.Resources;
import org.telegram.ui.Components.glass.GlassSegmentedControl;
import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TelegramQRCodeWriter;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.CodeFieldContainer;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.CustomPhoneKeyboardView;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.glass.GlassPreset;
import org.telegram.ui.Components.glass.GlassPreviewView;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LanguageSelectActivity;
import org.telegram.ui.LoginActivity;
import org.telegram.ui.MainTabsActivity;

import java.util.HashMap;

/** The preview's sign-in pages are stand-ins: nothing in this class sends a request or modifies an account. */
public final class SetupWizardActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    public static final String EXTRA_PREVIEW = "brinagram_preview_setup";

    private static final String PREFS = "brina_first_run", KEY_DONE = "setup_wizard_done";
    private static final int REQUEST_PERMISSION = 4170;
    private static final String DAY_THEME = "Blue", DARK_THEME = "Dark Blue", OLED_THEME = "Night";

    private enum Step {
        WELCOME(false, false), PHONE(true, true), CODE(true, true), PASSWORD(true, false),
        STYLE(true, false), MOTION(true, false), PERMISSIONS(true, false), FINALE(false, false);

        final boolean bar, keypad;

        Step(boolean bar, boolean keypad) {
            this.bar = bar;
            this.keypad = keypad;
        }

        boolean signIn() {
            return this == PHONE || this == CODE || this == PASSWORD;
        }
    }

    private final boolean preview;
    private MainTabsActivity destination;
    private final Step[] steps;
    private int current;

    private FrameLayout root;
    private SetupAmbientDrawable backdrop;
    private SetupPager pager;
    private LinearLayout bar;
    private SetupButton secondary, primary;
    private CustomPhoneKeyboardView keypad;
    private Step keypadStep;
    private float imeLift, barOffset;
    private int imeTarget;
    private ValueAnimator imeAnimator;
    private SetupWelcomeView welcome;
    private CodeFieldContainer codeField;
    private EditTextBoldCursor phoneField, passwordField;
    private SetupCardDrawable passwordCard;
    private SetupRow notificationsRow, contactsRow, mediaRow;
    private FinaleView finale;
    private boolean finishing;

    public SetupWizardActivity() {
        this(false);
    }

    private SetupWizardActivity(boolean preview) {
        this.preview = preview;
        steps = preview ? Step.values() : new Step[] {Step.STYLE, Step.MOTION, Step.PERMISSIONS, Step.FINALE};
    }

    public SetupWizardActivity setDestination(MainTabsActivity value) {
        destination = value;
        return this;
    }

    public static SetupWizardActivity preview() {
        return new SetupWizardActivity(true);
    }

    public static boolean shouldShow() {
        return !prefs().getBoolean(KEY_DONE, false);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.didSetNewTheme);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.reloadInterface);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didSetNewTheme);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.reloadInterface);
        if (backdrop != null) {
            backdrop.stop();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if ((id == NotificationCenter.didSetNewTheme || id == NotificationCenter.reloadInterface) && root != null && !finishing) {
            build(root.getContext());
        }
    }

    @Override
    public ActionBar createActionBar(Context context) {
        return null;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public boolean drawEdgeNavigationBar() {
        return false;
    }

    @Override
    public boolean isLightStatusBar() {
        return !SetupStyle.dark();
    }

    @Override
    public int getNavigationBarColor() {
        return SetupStyle.canvas();
    }

    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return false;
    }

    @Override
    public View createView(Context context) {
        root = new FrameLayout(context);
        root.setClickable(true);
        fragmentView = root;
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            followKeyboard();
            return insets;
        });
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::followKeyboard);
        build(context);
        if (steps[current] == Step.WELCOME) {
            welcome.play(150);
            backdrop.setGlow(0f, 0);
            backdrop.setGlow(1f, 2400);
        }
        return fragmentView;
    }

    private void build(Context context) {
        root.removeAllViews();
        if (backdrop != null) {
            backdrop.stop();
        }
        backdrop = new SetupAmbientDrawable(SetupStyle.dark());
        backdrop.setGlow(steps[current].bar ? 0f : 1f, 0);
        root.setBackground(backdrop);

        pager = new SetupPager(context, this::onMoved);
        root.addView(pager, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        keypad = null;
        for (Step step : steps) {
            if (step.keypad) {
                keypad = new CustomPhoneKeyboardView(context);
                root.addView(keypad, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, keypadHeightDp(step), Gravity.BOTTOM, 0, 0, 0, SetupStyle.navigationBarDp()));
                keypadStep = null;
                break;
            }
        }

        bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        secondary = new SetupButton(context, false, false);
        secondary.setOnClickListener(v -> {
            if (steps[current].signIn()) {
                back();
            } else {
                next();
            }
        });
        primary = new SetupButton(context, true, false);
        primary.setOnClickListener(v -> next());
        bar.addView(secondary, LayoutHelper.createLinear(0, SetupStyle.BUTTON_HEIGHT, 1f, 0, 0, SetupStyle.BAR_GAP / 2, 0));
        bar.addView(primary, LayoutHelper.createLinear(0, SetupStyle.BUTTON_HEIGHT, 1f, SetupStyle.BAR_GAP / 2, 0, 0, 0));
        root.addView(bar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, SetupStyle.BUTTON_HEIGHT, Gravity.BOTTOM, SetupStyle.SIDE_MARGIN, 0, SetupStyle.SIDE_MARGIN, SetupStyle.BAR_BOTTOM + SetupStyle.navigationBarDp()));

        for (Step step : steps) {
            pager.addView(createPage(context, step), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }
        updateLabels(false);
        pager.open(current, false);
        refreshPermissions(false);
    }

    private static int keypadHeightDp(Step step) {
        return step == Step.CODE ? CustomPhoneKeyboardView.getPinHeightDp() : CustomPhoneKeyboardView.KEYBOARD_HEIGHT_DP;
    }

    private void setKeypadStep(Step step) {
        if (keypadStep != step) {
            keypadStep = step;
            keypad.setPinLayout(step == Step.CODE);
            keypad.getLayoutParams().height = AndroidUtilities.dp(keypadHeightDp(step));
            keypad.requestLayout();
        }
    }

    private View createPage(Context context, Step step) {
        switch (step) {
            case WELCOME:
                return welcome = new SetupWelcomeView(context, this::next, () -> presentFragment(new LanguageSelectActivity()));
            case PHONE:
                return createPhonePage(context);
            case CODE:
                return createCodePage(context);
            case PASSWORD:
                return createPasswordPage(context);
            case STYLE:
                return createStylePage(context);
            case MOTION:
                return createMotionPage(context);
            case PERMISSIONS:
                return createPermissionsPage(context);
            default:
                return finale = new FinaleView(context);
        }
    }

    private LinearLayout page(Context context, Step step, int icon, int title, int summary) {
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        final int bottom = SetupStyle.BAR_TOP + SetupStyle.BUTTON_HEIGHT + SetupStyle.BAR_BOTTOM + SetupStyle.navigationBarDp() + (step.keypad ? keypadHeightDp(step) - 8 : 0);
        final int top = SetupStyle.statusBarDp() + (step.keypad ? 16 : step == Step.STYLE ? 28 : SetupStyle.HEADER_TOP);
        column.setPadding(0, AndroidUtilities.dp(top), 0, 0);

        final ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setColorFilter(new PorterDuffColorFilter(SetupStyle.accent(), PorterDuff.Mode.SRC_IN));
        column.addView(image, LayoutHelper.createLinear(step.keypad ? 32 : 44, step.keypad ? 32 : 44, Gravity.CENTER_HORIZONTAL));
        final TextView titleView = new TextView(context);
        SetupStyle.applyTitle(titleView);
        titleView.setText(LocaleController.getString(title));
        column.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 32, 8, 32, 0));
        final TextView summaryView = new TextView(context);
        SetupStyle.applySummary(summaryView);
        summaryView.setText(LocaleController.getString(summary));
        column.addView(summaryView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 32, 6, 32, step.keypad ? 16 : step == Step.STYLE ? 16 : SetupStyle.CONTENT_TOP));

        final ScrollView scroll = new ScrollView(context);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.addView(column, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final FrameLayout holder = new FrameLayout(context);
        holder.addView(scroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, 0, 0, 0, bottom));
        column.setTag(holder);
        return column;
    }

    private static LinearLayout card(Context context) {
        final LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new SetupCardDrawable(SetupStyle.CARD_RADIUS));
        return card;
    }

    private static void addCard(LinearLayout column, View card) {
        column.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, SetupStyle.SIDE_MARGIN, 0, SetupStyle.SIDE_MARGIN, 12));
    }

    private View createPhonePage(Context context) {
        final LinearLayout column = page(context, Step.PHONE, R.drawable.brina_set_devices, R.string.BrinaSetupPhoneTitle, R.string.BrinaSetupPhoneText);
        final LinearLayout card = card(context);
        final SetupRow country = new SetupRow(context, 0, 0, LocaleController.getString(R.string.Country), null, false, true);
        country.value.setText("United States");
        card.addView(country, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        final LinearLayout number = new LinearLayout(context);
        number.setGravity(Gravity.CENTER_VERTICAL);
        final TextView prefix = new TextView(context);
        prefix.setText("+1");
        prefix.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        prefix.setTextColor(SetupStyle.title());
        number.addView(prefix, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 16, 0, 14, 0));
        phoneField = field(context);
        phoneField.setInputType(InputType.TYPE_CLASS_PHONE);
        phoneField.setShowSoftInputOnFocus(false);
        phoneField.setHint("000 000 0000");
        number.addView(phoneField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52, 0, 0, 16, 0));
        card.addView(number, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52));
        addCard(column, card);
        final LinearLayout other = card(context);
        final SetupRow qr = new SetupRow(context, R.drawable.msg_qrcode, SetupStyle.accent(), LocaleController.getString(R.string.BrinaSetupQr), null, false, false);
        qr.setOnClickListener(v -> showPreviewQr());
        other.addView(qr, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        addCard(column, other);
        return (View) column.getTag();
    }

    private EditTextBoldCursor field(Context context) {
        final EditTextBoldCursor field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        field.setTextColor(SetupStyle.title());
        field.setHintTextColor(SetupStyle.summary());
        field.setCursorColor(SetupStyle.accent());
        field.setCursorSize(AndroidUtilities.dp(20));
        field.setCursorWidth(1.5f);
        field.setBackground(null);
        field.setSingleLine(true);
        field.setPadding(0, 0, 0, 0);
        field.setSaveEnabled(false);
        return field;
    }

    private View createCodePage(Context context) {
        final LinearLayout column = page(context, Step.CODE, R.drawable.brina_set_chats, R.string.BrinaSetupCodeTitle, R.string.BrinaSetupCodeText);
        codeField = new CodeFieldContainer(context) {
            @Override
            protected void processNextPressed() {
                if (steps[current] == Step.CODE) {
                    next();
                }
            }
        };
        codeField.setNumbersCount(5, LoginActivity.AUTH_TYPE_MESSAGE);
        codeField.setCells(true);
        for (int i = 0; i < codeField.codeField.length; i++) {
            codeField.codeField[i].setShowSoftInputOnFocus(false);
            codeField.codeField[i].setOnFocusChangeListener((v, focused) -> {
                if (focused && keypad != null) {
                    keypad.setEditText((android.widget.EditText) v);
                }
            });
        }
        column.addView(codeField, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 42, Gravity.CENTER_HORIZONTAL, 0, 12, 0, 0));
        return (View) column.getTag();
    }

    private View createPasswordPage(Context context) {
        final LinearLayout column = page(context, Step.PASSWORD, R.drawable.brina_set_privacy, R.string.BrinaSetupPasswordTitle, R.string.BrinaSetupPasswordText);
        passwordField = field(context);
        passwordField.setHint(LocaleController.getString(R.string.BrinaSetupPasswordHint));
        passwordField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordField.setTransformationMethod(PasswordTransformationMethod.getInstance());
        passwordField.setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);
        passwordField.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        passwordField.setOnEditorActionListener((v, action, event) -> {
            next();
            return true;
        });
        passwordCard = new SetupCardDrawable(SetupStyle.CARD_RADIUS);
        passwordField.setBackground(passwordCard);
        passwordField.setOnFocusChangeListener((v, focused) -> passwordCard.setFocus(focused ? 1f : 0f));
        column.addView(passwordField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52, SetupStyle.SIDE_MARGIN, 0, SetupStyle.SIDE_MARGIN, 0));
        return (View) column.getTag();
    }

    private void showPreviewQr() {
        final Context context = getParentActivity();
        if (context == null) {
            return;
        }
        try {
            final ImageView image = new ImageView(context);
            image.setImageBitmap(encodeQr("https://telegram.org"));
            showDialog(qrSheet(context, image, LocaleController.getString(R.string.BrinaSetupQrPreview)));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** The cat of the phone's light or dark setting. Launchers show the middle two thirds of the artwork, and so does the code. */
    private static Drawable qrLogo() {
        final Resources resources = ApplicationLoader.applicationContext.getResources();
        final Bitmap layer = BitmapFactory.decodeResource(resources, LauncherIconController.LauncherIcon.DEFAULT.seen().artwork);
        final int side = Math.min(layer.getWidth(), layer.getHeight()) * 2 / 3;
        final RoundedBitmapDrawable logo = RoundedBitmapDrawableFactory.create(resources, Bitmap.createBitmap(layer, (layer.getWidth() - side) / 2, (layer.getHeight() - side) / 2, side, side));
        logo.setCornerRadius(side * 0.26f);
        logo.setAntiAlias(true);
        logo.setFilterBitmap(true);
        return logo;
    }

    static Bitmap encodeQr(String content) throws Exception {
        final HashMap<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 0);
        final TelegramQRCodeWriter writer = new TelegramQRCodeWriter();
        writer.setCenterDrawable(qrLogo());
        return writer.encode(content, 768, 768, hints, null, 1f, 0xFFFFFFFF, 0xFF000000);
    }

    static BottomSheet qrSheet(Context context, ImageView image, CharSequence note) {
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        final TextView title = new TextView(context);
        SetupStyle.applyTitle(title);
        title.setText(LocaleController.getString(R.string.BrinaSetupQr));
        column.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 20, 24, 0));
        final TextView text = new TextView(context);
        SetupStyle.applySummary(text);
        text.setText(LocaleController.getString(R.string.BrinaSetupQrText));
        column.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 32, 8, 32, 0));
        image.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(SetupStyle.CARD_RADIUS), 0xFFFFFFFF));
        image.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(18), AndroidUtilities.dp(18), AndroidUtilities.dp(18));
        image.setContentDescription(LocaleController.getString(R.string.BrinaSetupQr));
        column.addView(image, LayoutHelper.createLinear(236, 236, Gravity.CENTER_HORIZONTAL, 0, 20, 0, note == null ? 28 : 12));
        if (note != null) {
            final TextView noteView = new TextView(context);
            SetupStyle.applySummary(noteView);
            noteView.setText(note);
            column.addView(noteView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 32, 0, 32, 24));
        }
        final BottomSheet sheet = new BottomSheet(context, false);
        sheet.setCustomView(column);
        return sheet;
    }

    private View createStylePage(Context context) {
        final LinearLayout column = page(context, Step.STYLE, R.drawable.brina_set_glass, R.string.BrinaSetupStyleTitle, R.string.BrinaSetupStyleText);
        final GlassPreviewView glass = new GlassPreviewView(context).setHeightDp(164);
        addCard(column, glass);

        final GlassPreset[] values = GlassPreset.values();
        final int[] names = {R.string.BrinaGlassFrosted, R.string.BrinaGlassClear, R.string.BrinaGlassRefractive, R.string.BrinaGlassMinimal};
        final String[] labels = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            labels[i] = LocaleController.getString(names[i]);
        }
        final GlassPreset active = GlassPreset.current();
        final GlassSegmentedControl presets = new GlassSegmentedControl(context, 0, null).setLabels(labels)
            .select(active == null ? -1 : active.ordinal(), false)
            .setOnSelected(i -> {
                values[i].apply();
                glass.invalidate();
            });
        addCard(column, presets);

        final LinearLayout card = card(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(10));
        final int[] kinds = {SetupTile.LIGHT, SetupTile.DARK, SetupTile.OLED};
        final int[] looks = {R.string.BrinaSetupLight, R.string.BrinaSetupDark, R.string.BrinaSetupOled};
        final String[] themes = {DAY_THEME, DARK_THEME, OLED_THEME};
        for (int i = 0; i < kinds.length; i++) {
            final SetupTile tile = new SetupTile(context, kinds[i], 120, LocaleController.getString(looks[i]));
            tile.setChosen(themes[i].equals(currentLook()), false);
            final String theme = themes[i];
            tile.setOnClickListener(v -> applyLook(theme, tile));
            card.addView(tile, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        }
        addCard(column, card);
        return (View) column.getTag();
    }

    private static String currentLook() {
        if (!Theme.isCurrentThemeDark()) {
            return DAY_THEME;
        }
        final Theme.ThemeInfo info = Theme.getActiveTheme();
        return info != null && OLED_THEME.equals(info.name) ? OLED_THEME : DARK_THEME;
    }

    private void applyLook(String name, View from) {
        final Theme.ThemeInfo theme = Theme.getTheme(name);
        if (theme == null || name.equals(currentLook()) || DialogsActivity.switchingTheme || pager.isMoving()) {
            return;
        }
        DialogsActivity.switchingTheme = true;
        // Turns off scheduled switching, which would override the choice.
        Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE;
        Theme.saveAutoNightThemeConfig();
        Theme.cancelAutoNightThemeCallbacks();
        final int[] at = new int[2];
        from.getLocationInWindow(at);
        at[0] += from.getWidth() / 2;
        at[1] += from.getHeight() / 2;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needSetDayNightTheme, theme, false, at, -1, !DAY_THEME.equals(name), null);
    }

    private View createMotionPage(Context context) {
        final LinearLayout column = page(context, Step.MOTION, R.drawable.brina_set_power, R.string.BrinaSetupMotionTitle, R.string.BrinaSetupMotionText);
        final LinearLayout dock = card(context);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(24), AndroidUtilities.dp(24), AndroidUtilities.dp(12));
        final SetupTile folds = new SetupTile(context, SetupTile.DOCK_FOLDS, 176, LocaleController.getString(R.string.BrinaSetupDockFolds));
        final SetupTile stays = new SetupTile(context, SetupTile.DOCK_STAYS, 176, LocaleController.getString(R.string.BrinaSetupDockStays));
        folds.setChosen(BrinaConfig.dockFolds, false);
        stays.setChosen(!BrinaConfig.dockFolds, false);
        final View.OnClickListener choose = v -> {
            if (BrinaConfig.dockFolds != (v == folds)) {
                BrinaConfig.toggle("dockFolds");
            }
            folds.setChosen(BrinaConfig.dockFolds, true);
            stays.setChosen(!BrinaConfig.dockFolds, true);
        };
        folds.setOnClickListener(choose);
        stays.setOnClickListener(choose);
        dock.addView(folds, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        dock.addView(stays, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        addCard(column, dock);

        final LinearLayout motion = card(context);
        final SetupRow flow = new SetupRow(context, R.drawable.brina_set_glass, SetupStyle.accent(), LocaleController.getString(R.string.BrinaSetupFlow), LocaleController.getString(R.string.BrinaSetupFlowText), true, true);
        final SetupRow saver = new SetupRow(context, R.drawable.brina_set_power, 0xFF00BD13, LocaleController.getString(R.string.BrinaSetupSaver), LocaleController.getString(R.string.BrinaSetupSaverText), true, false);
        final boolean full = LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS);
        flow.setChecked(full, false);
        saver.setChecked(!full, false);
        final View.OnClickListener chooseMotion = v -> {
            final boolean fullMotion = v == flow;
            LiteMode.setAllFlags(fullMotion ? LiteMode.PRESET_HIGH | LiteMode.FLAG_LIQUID_GLASS : LiteMode.PRESET_LOW & ~LiteMode.FLAG_LIQUID_GLASS);
            flow.setChecked(fullMotion, true);
            saver.setChecked(!fullMotion, true);
        };
        flow.setOnClickListener(chooseMotion);
        saver.setOnClickListener(chooseMotion);
        motion.addView(flow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        motion.addView(saver, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        addCard(column, motion);
        return (View) column.getTag();
    }

    private View createPermissionsPage(Context context) {
        final LinearLayout column = page(context, Step.PERMISSIONS, R.drawable.brina_set_privacy, R.string.BrinaSetupPermissionsTitle, R.string.BrinaSetupPermissionsText);
        final LinearLayout card = card(context);
        notificationsRow = new SetupRow(context, R.drawable.brina_set_notifications, 0xFFFF7700, LocaleController.getString(R.string.Notifications), LocaleController.getString(R.string.BrinaSetupNotificationsText), true, true);
        contactsRow = new SetupRow(context, R.drawable.brina_set_account, SetupStyle.accent(), LocaleController.getString(R.string.Contacts), LocaleController.getString(R.string.BrinaSetupContactsText), true, true);
        mediaRow = new SetupRow(context, R.drawable.msg_media, 0xFF00BD13, LocaleController.getString(R.string.BrinaSetupMedia), LocaleController.getString(R.string.BrinaSetupMediaText), true, false);
        notificationsRow.setOnClickListener(v -> ask(notificationsRow, notificationPermissions()));
        contactsRow.setOnClickListener(v -> ask(contactsRow, Manifest.permission.READ_CONTACTS));
        mediaRow.setOnClickListener(v -> ask(mediaRow, mediaPermissions()));
        for (View row : new View[] {notificationsRow, contactsRow, mediaRow}) {
            card.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
        addCard(column, card);
        return (View) column.getTag();
    }

    private static String[] notificationPermissions() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? new String[] {Manifest.permission.POST_NOTIFICATIONS} : new String[0];
    }

    private static String[] mediaPermissions() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? new String[] {Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO}
            : new String[] {Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean granted(String... permissions) {
        final Activity activity = getParentActivity();
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return activity != null;
        }
        for (String permission : permissions) {
            if (activity.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void ask(SetupRow row, String... permissions) {
        final Activity activity = getParentActivity();
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        if (row.isChecked()) {
            // A granted permission can only be revoked from the system settings.
            openAppSettings(activity);
        } else {
            activity.requestPermissions(permissions, REQUEST_PERMISSION);
        }
    }

    private static void openAppSettings(Activity activity) {
        try {
            activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + activity.getPackageName())));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void refreshPermissions(boolean animated) {
        if (notificationsRow != null) {
            notificationsRow.setChecked(granted(notificationPermissions()), animated);
            contactsRow.setChecked(granted(Manifest.permission.READ_CONTACTS), animated);
            mediaRow.setChecked(granted(mediaPermissions()), animated);
        }
    }

    @Override
    public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode != REQUEST_PERMISSION) {
            return;
        }
        refreshPermissions(true);
        final Activity activity = getParentActivity();
        for (int i = 0; i < permissions.length && i < grantResults.length; i++) {
            final boolean allowed = grantResults[i] == PackageManager.PERMISSION_GRANTED;
            if (allowed && Manifest.permission.READ_CONTACTS.equals(permissions[i]) && !preview) {
                ContactsController.getInstance(currentAccount).forceImportContacts();
            }
        }
        // After two refusals Android no longer shows the dialog.
        if (activity != null && permissions.length > 0 && grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !activity.shouldShowRequestPermissionRationale(permissions[0]) && prefs().getBoolean("refused_" + permissions[0], false)) {
            openAppSettings(activity);
        } else if (permissions.length > 0 && grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            prefs().edit().putBoolean("refused_" + permissions[0], true).apply();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPermissions(true);
    }

    private void next() {
        if (current < steps.length - 1) {
            go(current + 1);
        }
    }

    private boolean back() {
        if (current == 0) {
            return false;
        }
        go(current - 1);
        return true;
    }

    private void go(int page) {
        AndroidUtilities.hideKeyboard(fragmentView);
        current = page;
        final Step step = steps[page];
        updateLabels(true);
        pager.open(page, true);
        backdrop.setGlow(step == Step.WELCOME || step == Step.FINALE ? 1f : 0f, 900);
        if (keypad != null && step.keypad) {
            keypad.setEditText(step == Step.PHONE ? phoneField : codeField.codeField[0]);
            keypad.setViewToFindFocus(pager.getChildAt(page));
            (step == Step.PHONE ? phoneField : codeField.codeField[0]).requestFocus();
        } else if (step == Step.PASSWORD) {
            passwordField.requestFocus();
        }
        if (step == Step.FINALE) {
            finale.play();
        }
    }

    private void updateLabels(boolean animated) {
        final Step step = steps[current];
        if (!step.bar) {
            return;
        }
        secondary.setLabel(LocaleController.getString(step.signIn() ? R.string.BrinaSetupBack : R.string.BrinaSetupSkip), animated);
        primary.setLabel(LocaleController.getString(R.string.Continue), animated);
    }

    private void onMoved(float position) {
        final int from = Math.max(0, Math.min(steps.length - 1, (int) Math.floor(position)));
        final int to = Math.min(steps.length - 1, from + 1);
        final float t = Math.max(0f, Math.min(1f, position - from));
        final float barShown = AndroidUtilities.lerp(steps[from].bar ? 1f : 0f, steps[to].bar ? 1f : 0f, t);
        final float keys = AndroidUtilities.lerp(steps[from].keypad ? 1f : 0f, steps[to].keypad ? 1f : 0f, t);
        bar.setAlpha(barShown);
        bar.setVisibility(barShown > 0.01f ? View.VISIBLE : View.INVISIBLE);
        float lift = 0f;
        if (keypad != null) {
            final boolean both = steps[from].keypad && steps[to].keypad;
            if (keys > 0f) {
                setKeypadStep(both ? steps[t < 0.5f ? from : to] : steps[from].keypad ? steps[from] : steps[to]);
            }
            final float height = both ? AndroidUtilities.dp(AndroidUtilities.lerp((float) keypadHeightDp(steps[from]), (float) keypadHeightDp(steps[to]), t))
                : AndroidUtilities.dp(keypadHeightDp(keypadStep == null ? steps[to] : keypadStep));
            keypad.setTranslationY((1f - keys) * (height + AndroidUtilities.navigationBarHeight));
            keypad.setAlpha(both ? Math.abs(1f - 2f * t) : keys);
            keypad.setVisibility(keys > 0.01f ? View.VISIBLE : View.INVISIBLE);
            lift = keys * (height - AndroidUtilities.dp(8));
        }
        barOffset = (1f - barShown) * AndroidUtilities.dp(40) - lift;
        bar.setTranslationY(barOffset - imeLift);
    }

    private void followKeyboard() {
        final WindowInsetsCompat insets = root == null ? null : ViewCompat.getRootWindowInsets(root);
        final int ime = insets == null ? 0 : insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        final int target = Math.max(0, ime - AndroidUtilities.navigationBarHeight - AndroidUtilities.dp(SetupStyle.BAR_BOTTOM - 12));
        if (target == imeTarget) {
            return;
        }
        imeTarget = target;
        if (imeAnimator != null) {
            imeAnimator.cancel();
        }
        imeAnimator = ValueAnimator.ofFloat(imeLift, target);
        imeAnimator.addUpdateListener(a -> {
            imeLift = (float) a.getAnimatedValue();
            bar.setTranslationY(barOffset - imeLift);
        });
        imeAnimator.setDuration(250);
        imeAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        imeAnimator.start();
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (!invoked) {
            return current == 0;
        }
        if (back()) {
            return false;
        }
        return super.onBackPressed(true);
    }

    private void finishSetup() {
        if (finishing || getParentLayout() == null) {
            return;
        }
        finishing = true;
        if (!preview) {
            prefs().edit().putBoolean(KEY_DONE, true).apply();
            if (!granted(Manifest.permission.READ_CONTACTS)) {
                MessagesController.getGlobalNotificationsSettings().edit().putBoolean("askAboutContacts", false).apply();
            }
        }
        if (getParentLayout().getFragmentStack().size() == 1) {
            getParentLayout().addFragmentToStack(destination != null ? destination : new MainTabsActivity(), 0);
        }
        finishFragment();
    }

    @Override
    public AnimatorSet onCustomTransitionAnimation(boolean isOpen, Runnable callback) {
        if (isOpen || !finishing || !SharedConfig.animationsEnabled()) {
            return null;
        }
        final BaseFragment below = getParentLayout() == null || getParentLayout().getFragmentStack().size() < 2 ? null
            : getParentLayout().getFragmentStack().get(getParentLayout().getFragmentStack().size() - 2);
        final View content = below == null ? null : below.getFragmentView();
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.addUpdateListener(a -> {
            final float t = (float) a.getAnimatedValue();
            fragmentView.setAlpha(Math.max(0f, 1f - 1.5f * t));
            fragmentView.setScaleX(1f + 0.10f * t);
            fragmentView.setScaleY(1f + 0.10f * t);
            if (content != null) {
                content.setScaleX(0.92f + 0.08f * t);
                content.setScaleY(0.92f + 0.08f * t);
            }
        });
        final AnimatorSet set = new AnimatorSet();
        set.play(animator);
        set.setDuration(600);
        set.setInterpolator(CubicBezierInterpolator.DEFAULT);
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (content != null) {
                    content.setScaleX(1f);
                    content.setScaleY(1f);
                }
                callback.run();
            }
        });
        set.start();
        return set;
    }

    private final class FinaleView extends FrameLayout {

        private final ImageView mark;
        private final TextView title, text;
        private final SetupButton start;
        private final Matrix matrix = new Matrix();
        private LinearGradient sweep;
        private ValueAnimator animator;

        FinaleView(Context context) {
            super(context);
            setClipChildren(false);
            mark = new ImageView(context);
            mark.setImageResource(R.drawable.brina_mark_mono);
            mark.setColorFilter(new PorterDuffColorFilter(SetupStyle.title(), PorterDuff.Mode.SRC_IN));
            addView(mark, LayoutHelper.createFrame(120, 120, Gravity.CENTER, 0, -128, 0, 0));
            title = new TextView(context);
            title.setText(LocaleController.getString(R.string.BrinaSetupDone));
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(SetupStyle.title());
            title.setGravity(Gravity.CENTER);
            addView(title, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 24, 0, 24, 0));
            text = new TextView(context);
            SetupStyle.applySummary(text);
            text.setText(LocaleController.getString(R.string.BrinaSetupDoneText));
            text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            addView(text, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 24, 50, 24, 0));
            start = new SetupButton(context, true, false);
            start.setLabel(LocaleController.getString(R.string.BrinaSetupGetStarted), false);
            start.setOnClickListener(v -> finishSetup());
            addView(start, LayoutHelper.createFrame(220, 56, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, 0, SetupStyle.ARROW_BOTTOM + SetupStyle.navigationBarDp()));
        }

        void play() {
            if (!SharedConfig.animationsEnabled()) {
                return;
            }
            final View[] rising = {mark, title, text, start};
            for (int i = 0; i < rising.length; i++) {
                rising[i].setAlpha(0f);
                rising[i].setTranslationY(AndroidUtilities.dp(22));
                rising[i].animate().alpha(1f).translationY(0f).setStartDelay(160 + 100L * i).setDuration(620).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            }
            if (animator != null) {
                animator.cancel();
            }
            animator = ValueAnimator.ofFloat(-1f, 2f);
            animator.setStartDelay(700);
            animator.setDuration(1500);
            animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
            animator.addUpdateListener(a -> {
                final float w = title.getWidth();
                if (sweep == null && w > 0) {
                    final int ink = SetupStyle.title();
                    sweep = new LinearGradient(0, 0, w * 0.6f, 0, new int[] {ink, 0xFF8A3FFC, 0xFF0080FF, 0xFFFF7700, ink}, null, Shader.TileMode.CLAMP);
                    title.getPaint().setShader(sweep);
                }
                if (sweep != null) {
                    matrix.setTranslate(w * (float) a.getAnimatedValue(), 0);
                    sweep.setLocalMatrix(matrix);
                    title.invalidate();
                }
            });
            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (animator != null) {
                animator.cancel();
            }
        }
    }
}
