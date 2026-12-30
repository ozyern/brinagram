package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LookPreviewView;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.utils.recorder.audio.AudioRecordingSession;
import org.telegram.utils.settings.SharedSettings;
import android.content.Context;
import android.view.View;

import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.glass.GlassConfig;

import java.util.ArrayList;

public class BrinaSettingsActivity extends UniversalFragment {

    static final int ID_LIQUID_GLASS = 1;
    static final int ID_ASK_BEFORE_CALL = 4;
    static final int ID_HIDE_KEYBOARD = 5;
    static final int ID_NEXT_CHANNEL = 6;
    static final int ID_GREETING_STICKER = 7;
    static final int ID_INSTANT_CAMERA = 8;
    static final int ID_VOICE_AUTOPLAY = 9;
    static final int ID_PROXIMITY = 10;
    static final int ID_NETWORK = 11;
    static final int ID_PLAIN_CHAT_BACKGROUND = 12;
    static final int ID_SHOW_MESSAGE_TIME = 13;
    static final int ID_GLASS_SETTINGS = 14;
    static final int ID_REPLAY_SETUP = 15;
    static final int ID_PREVIEW_POPUPS = 16;
    static final int ID_HAPTICS = 17;
    static final int ID_CLEAN_LINKS = 18;
    static final int ID_FILE_NAMES = 19;
    static final int ID_NOISE = 20;
    static final int ID_AVATARS = 21;
    static final int ID_DOCK_FOLDS = 22;
    static final int ID_DECLUTTER = 23;
    static final int ID_SWIPE_TO_ANSWER = 24;
    static final int ID_MOTION = 25;

    private LookPreviewView preview;
    private View avatarCorners;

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
        preview = new LookPreviewView(context);
        avatarCorners = createAvatarCorners(context);
        super.createView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaSettings);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        BrinaConfig.load();

        items.add(UItem.asCustom(preview));
        items.add(UItem.asCustom(ID_AVATARS, avatarCorners));
        items.add(UItem.asShadow(null));
        items.add(UItem.asHeader(getString(R.string.BrinaSettingsAppearance)));
        items.add(UItem.asCheck(ID_LIQUID_GLASS, getString(R.string.BrinaLiquidGlass)).setChecked(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)));
        items.add(UItem.asButton(ID_GLASS_SETTINGS, getString(R.string.BrinaGlassCustomize)));
        items.add(UItem.asCheck(ID_DOCK_FOLDS, getString(R.string.BrinaDockFolds)).setChecked(BrinaConfig.dockFolds));
        items.add(UItem.asCheck(ID_HAPTICS, getString(R.string.BrinaHaptics)).setChecked(BrinaConfig.haptics));
        items.add(UItem.asShadow(getString(R.string.BrinaLiquidGlassInfo)));

        items.add(UItem.asButton(ID_MOTION, getString(R.string.BrinaMotionTitle)));
        items.add(UItem.asShadow(null));
        items.add(UItem.asHeader(getString(R.string.BrinaSettingsChats)));
        items.add(UItem.asButton(ID_DECLUTTER, getString(R.string.BrinaDeclutterTitle)));
        items.add(UItem.asCheck(ID_PLAIN_CHAT_BACKGROUND, getString(R.string.BrinaPlainChatBackground)).setChecked(BrinaConfig.plainChatBackground));
        items.add(UItem.asCheck(ID_SHOW_MESSAGE_TIME, getString(R.string.BrinaShowMessageTime)).setChecked(BrinaConfig.showMessageTime));
        items.add(UItem.asCheck(ID_HIDE_KEYBOARD, getString(R.string.BrinaHideKeyboardOnScroll)).setChecked(BrinaConfig.hideKeyboardOnChatScroll));
        items.add(UItem.asCheck(ID_NEXT_CHANNEL, getString(R.string.BrinaDisableNextChannel)).setChecked(BrinaConfig.disableJumpToNextChannel));
        items.add(UItem.asCheck(ID_GREETING_STICKER, getString(R.string.BrinaDisableGreetingSticker)).setChecked(BrinaConfig.disableGreetingSticker));
        items.add(UItem.asCheck(ID_CLEAN_LINKS, getString(R.string.BrinaCleanLinks)).setChecked(BrinaConfig.cleanLinks));
        items.add(UItem.asShadow(getString(R.string.BrinaCleanLinksInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsMedia)));
        items.add(UItem.asCheck(ID_INSTANT_CAMERA, getString(R.string.BrinaDisableInstantCamera)).setChecked(BrinaConfig.disableInstantCamera));
        items.add(UItem.asCheck(ID_VOICE_AUTOPLAY, getString(R.string.BrinaDisableVoiceAutoplay)).setChecked(BrinaConfig.disableVoiceMessageAutoPlay));
        items.add(UItem.asCheck(ID_PROXIMITY, getString(R.string.BrinaDisableProximity)).setChecked(BrinaConfig.disableProximityEvents));
        items.add(UItem.asCheck(ID_NOISE, getString(R.string.BrinaVoiceNoise)).setChecked(isNoiseReduced()));
        items.add(UItem.asCheck(ID_FILE_NAMES, getString(R.string.BrinaKeepFileNames)).setChecked(BrinaConfig.keepFileNames));
        items.add(UItem.asShadow(getString(R.string.BrinaKeepFileNamesInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsCalls)));
        items.add(UItem.asCheck(ID_ASK_BEFORE_CALL, getString(R.string.BrinaAskBeforeCall)).setChecked(BrinaConfig.askBeforeCall));
        items.add(UItem.asCheck(ID_SWIPE_TO_ANSWER, getString(R.string.BrinaSwipeToAnswer)).setChecked(BrinaConfig.swipeToAnswer));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsConnection)));
        items.add(UItem.asButton(ID_NETWORK, getString(R.string.BrinaNetworkTitle)));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsLabs)));
        items.add(UItem.asButton(ID_PREVIEW_POPUPS, getString(R.string.BrinaPreviewTitle)));
        items.add(UItem.asButton(ID_REPLAY_SETUP, getString(R.string.BrinaSetupReplay)));
        items.add(UItem.asShadow(getString(R.string.BrinaSetupReplayInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_LIQUID_GLASS:
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS));
                GlassConfig.touch();
                break;
            case ID_REPLAY_SETUP:
                presentFragment(org.telegram.ui.setup.SetupWizardActivity.preview());
                return;
            case ID_PREVIEW_POPUPS:
                presentFragment(new PopupPreviewActivity());
                return;
            case ID_MOTION:
                presentFragment(new MotionSettingsActivity());
                return;
            case ID_DECLUTTER:
                presentFragment(new ChatDeclutterActivity());
                return;
            case ID_GLASS_SETTINGS:
                presentFragment(new GlassSettingsActivity());
                return;
            case ID_DOCK_FOLDS:
                BrinaConfig.toggle("dockFolds");
                break;
            case ID_HAPTICS:
                BrinaConfig.toggle("haptics");
                break;
            case ID_CLEAN_LINKS:
                BrinaConfig.toggle("cleanLinks");
                break;
            case ID_FILE_NAMES:
                BrinaConfig.toggle("keepFileNames");
                break;
            case ID_NOISE:
                setNoiseReduced(!isNoiseReduced());
                break;
            case ID_SWIPE_TO_ANSWER:
                BrinaConfig.toggle("swipeToAnswer");
                break;
            case ID_ASK_BEFORE_CALL:
                BrinaConfig.toggle("askBeforeCall");
                break;
            case ID_PLAIN_CHAT_BACKGROUND:
                BrinaConfig.toggle("plainChatBackground");
                Theme.applyChatServiceMessageColor();
                break;
            case ID_SHOW_MESSAGE_TIME:
                BrinaConfig.toggle("showMessageTime");
                break;
            case ID_HIDE_KEYBOARD:
                BrinaConfig.toggle("hideKeyboardOnChatScroll");
                break;
            case ID_NEXT_CHANNEL:
                BrinaConfig.toggle("disableJumpToNextChannel");
                break;
            case ID_GREETING_STICKER:
                BrinaConfig.toggle("disableGreetingSticker");
                break;
            case ID_INSTANT_CAMERA:
                BrinaConfig.toggle("disableInstantCamera");
                break;
            case ID_VOICE_AUTOPLAY:
                BrinaConfig.toggle("disableVoiceMessageAutoPlay");
                break;
            case ID_PROXIMITY:
                BrinaConfig.toggle("disableProximityEvents");
                break;
            case ID_NETWORK:
                presentFragment(new NetworkSettingsActivity());
                return;
            default:
                return;
        }
        if (preview != null) {
            preview.invalidate();
        }
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    private static boolean isNoiseReduced() {
        return SharedSettings.audioRecorderV2Enabled.get() && SharedSettings.audioRecorderNoiseSuppression.get() != AudioRecordingSession.NoiseSuppression.DISABLED;
    }

    private static void setNoiseReduced(boolean value) {
        if (value) {
            SharedSettings.audioRecorderV2Enabled.set(true);
        }
        SharedSettings.audioRecorderNoiseSuppression.set(value ? AudioRecordingSession.NoiseSuppression.RNNOISE : AudioRecordingSession.NoiseSuppression.DISABLED);
    }

    private View createAvatarCorners(Context context) {
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(21), dp(12), dp(21), dp(6));
        layout.setClipToPadding(false);
        layout.setClipChildren(false);
        final TextView title = new TextView(context);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        title.setText(getString(R.string.BrinaAvatarCorners));
        layout.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        final SeekBarView slider = new SeekBarView(context);
        slider.setReportChanges(true);
        slider.setPillStyle();
        slider.setProgress(BrinaConfig.avatarCorners);
        slider.setDelegate((stop, progress) -> {
            BrinaConfig.avatarCorners = progress;
            preview.invalidate();
            if (stop) {
                BrinaConfig.setAvatarCorners(progress);
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.reloadInterface);
            }
        });
        layout.addView(slider, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0f, 0, -9, 0, -9, 0));
        return layout;
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
