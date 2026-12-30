package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AboutHeroView;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.StorageShareView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class AboutActivity extends UniversalFragment {

    private static final int ID_FEATURES = 1, ID_FAQ = 2, ID_POLICY = 3, ID_SOURCE = 4, ID_LICENCES = 5, ID_COPY = 6, ID_ACCOUNT = 7;
    private static final String SOURCE = "https://github.com/ozyern/brinagram", LICENCES = SOURCE + "/blob/master/NOTICE";

    private AboutHeroView hero;
    private LinearLayout storage, details;
    private TextView storageTotal;
    private final ArrayList<TextView> labels = new ArrayList<>(), values = new ArrayList<>();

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
        labels.clear();
        values.clear();
        hero = new AboutHeroView(context, LauncherIconController.current().seen().powder, BuildVars.BUILD_VERSION_STRING, getString(R.string.BrinaAboutText));
        createStorage(context);
        createDetails(context);
        updateColors();
        super.createView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    private void createStorage(Context context) {
        storage = new LinearLayout(context);
        storage.setOrientation(LinearLayout.VERTICAL);
        storage.setPadding(dp(18), dp(14), dp(16), dp(12));
        storage.setOnClickListener(v -> presentFragment(new CacheControlActivity()));
        final LinearLayout row = new LinearLayout(context);
        final TextView title = text(context, values, 16);
        title.setTypeface(AndroidUtilities.bold());
        title.setText(getString(R.string.BrinaAboutStorage));
        storageTotal = text(context, labels, 15);
        row.addView(title, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        row.addView(storageTotal, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        storage.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        final StorageShareView share = new StorageShareView(context, resourceProvider);
        storage.addView(share, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 16, 0, 6, 0, 0));
        share.load(storageTotal::setText);
    }

    private void createDetails(Context context) {
        details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(18), dp(2), dp(16), dp(18));
        addDetail(context, R.string.BrinaAboutBuild, BuildVars.BUILD_VERSION_STRING + " \u00B7 " + Build.SUPPORTED_ABIS[0]);
        addDetail(context, R.string.BrinaAboutProtocol, formatString(R.string.BrinaAboutLayer, TLRPC.LAYER));
        addDetail(context, R.string.BrinaAboutMaterial, getString(R.string.BrinaGlassTitle));
        addDetail(context, R.string.BrinaAboutBase, getString(R.string.BrinaAboutBaseValue));
        addDetail(context, R.string.BrinaAboutDevice, Build.MODEL + " \u00B7 Android " + Build.VERSION.RELEASE);
    }

    private void addDetail(Context context, int label, CharSequence value) {
        final TextView title = text(context, labels, 14), text = text(context, values, 16);
        title.setText(getString(label));
        text.setText(value);
        details.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 14, 0, 0));
        details.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
    }

    private TextView text(Context context, ArrayList<TextView> group, int size) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        group.add(view);
        return view;
    }

    private void updateColors() {
        for (TextView label : labels) {
            label.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText2));
        }
        for (TextView value : values) {
            value.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateColors();
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaAbout);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCustomShadow(hero));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_ACCOUNT, 0, 0, 0, getString(R.string.BrinaAboutAccount), null, UserObject.getUserName(UserConfig.getInstance(currentAccount).getCurrentUser())));
        items.add(UItem.asCustom(storage));
        items.add(UItem.asShadow(null));
        items.add(UItem.asCustom(details));
        items.add(UItem.asShadow(null));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_FEATURES, 0, 0, 0, getString(R.string.BrinaFeatures)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_FAQ, 0, 0, 0, getString(R.string.BrinaFaq)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_POLICY, 0, 0, 0, getString(R.string.PrivacyPolicy)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_LICENCES, 0, 0, 0, getString(R.string.BrinaAboutLicences)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_SOURCE, 0, 0, 0, getString(R.string.BrinaAboutSource)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_COPY, 0, 0, 0, getString(R.string.BrinaAboutCopy)));
        items.add(UItem.asShadow(getString(R.string.BrinaAboutInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_ACCOUNT:
                presentFragment(new UserInfoActivity());
                break;
            case ID_FEATURES:
                Browser.openUrl(getParentActivity(), getString(R.string.TelegramFeaturesUrl));
                break;
            case ID_FAQ:
                Browser.openUrl(getParentActivity(), getString(R.string.TelegramFaqUrl));
                break;
            case ID_POLICY:
                Browser.openUrl(getParentActivity(), getString(R.string.PrivacyPolicyUrl));
                break;
            case ID_SOURCE:
                Browser.openUrl(getParentActivity(), SOURCE);
                break;
            case ID_LICENCES:
                Browser.openUrl(getParentActivity(), LICENCES);
                break;
            case ID_COPY:
                if (AndroidUtilities.addToClipboard(SettingsActivity.buildDetails())) {
                    BulletinFactory.of(this).createCopyBulletin(getString(R.string.TextCopied)).show();
                }
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
