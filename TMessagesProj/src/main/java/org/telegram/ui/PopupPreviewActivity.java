package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.ui.Brinagram.camera.CameraCheck;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider;
import org.telegram.ui.Components.ComposerPreview;
import org.telegram.ui.Brinagram.calls.CallSummarySheet;
import org.telegram.ui.Brinagram.calls.CallSummaryCheck;
import org.telegram.ui.Brinagram.calls.CallRecorderCheck;
import org.telegram.ui.Brinagram.calls.CallPreview;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogsHintCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.DialogsActivityTopPanelLayout;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.ui.Components.blur3.source.BlurredBackgroundSourceColor;

import java.util.ArrayList;

/** Shows every popup style with sample data. Nothing here changes the account. */
public class PopupPreviewActivity extends UniversalFragment {

    public static final String EXTRA_TYPE = "brinagram_preview_popup";

    private static final String[] TYPES = {"add_birthday", "friend_birthday", "birthday_picker", "bulletin", "bulletin_undo", "context_menu", "alert_dialog", "alert_destructive", "typing_bubble", "call_recording", "call_recorder_test", "call_log_recording", "call_incoming", "call_summary", "channel_composer", "camera_test"};
    private static final int[] TITLES = {
        R.string.BrinaPreviewAddBirthday, R.string.BrinaPreviewFriendBirthday, R.string.BrinaPreviewBirthdayPicker, R.string.BrinaPreviewBulletin,
        R.string.BrinaPreviewUndo, R.string.BrinaPreviewMenu, R.string.BrinaPreviewDialog, R.string.BrinaPreviewDestructive, R.string.BrinaPreviewTyping,
        R.string.BrinaPreviewCall, R.string.BrinaPreviewRecorder, R.string.BrinaPreviewCallLog, R.string.BrinaPreviewIncoming, R.string.BrinaPreviewSummary, R.string.BrinaPreviewComposer,
        R.string.BrinaPreviewCamera
    };

    private String pendingType;
    private BlurredBackgroundSourceColor bannerSource;
    private DialogsActivityTopPanelLayout bannerPanel;
    private DialogsHintCell banner;

    public PopupPreviewActivity() {
        this(null);
    }

    public PopupPreviewActivity(String type) {
        pendingType = type;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaPreviewTitle);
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
        final FrameLayout content = (FrameLayout) super.createView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);

        bannerSource = new BlurredBackgroundSourceColor();
        bannerSource.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        final BlurredBackgroundDrawable background = bannerSource.createDrawable();
        background.setColorProvider(BlurredBackgroundProviderImpl.topPanel(resourceProvider));
        background.setPadding(dp(7));
        bannerPanel = new DialogsActivityTopPanelLayout(context);
        bannerPanel.setPadding(dp(11), dp(21), dp(11), dp(21));
        bannerPanel.setBlurredBackground(background);
        bannerPanel.updateColors();
        banner = new DialogsHintCell(context);
        bannerPanel.addView(banner);
        content.addView(bannerPanel, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 0, 0, 0, 40));
        return content;
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        super.onTransitionAnimationEnd(isOpen, backward);
        if (isOpen && !backward && pendingType != null) {
            final String type = pendingType;
            pendingType = null;
            listView.post(() -> show(type, listView.getChildCount() > 2 ? listView.getChildAt(2) : listView));
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < TYPES.length; i++) {
            items.add(UItem.asButton(i + 1, getString(TITLES[i])));
        }
        items.add(UItem.asShadow(getString(R.string.BrinaPreviewInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id > 0 && item.id <= TYPES.length) {
            show(TYPES[item.id - 1], view);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private static final String TOPICS = "topics:";

    /** Opens a public group beside the chat list without joining it, with this account's own chat marked on the rail. */
    private void showTopics(String username) {
        getMessagesController().getUserNameResolver().resolve(username, peerId -> {
            for (org.telegram.ui.ActionBar.BaseFragment fragment : getParentLayout() == null ? new ArrayList<org.telegram.ui.ActionBar.BaseFragment>() : getParentLayout().getFragmentStack()) {
                if (fragment instanceof MainTabsActivity && peerId != null && getMessagesController().isForum(peerId)) {
                    final DialogsActivity list = ((MainTabsActivity) fragment).getDialogsActivity();
                    final Bundle args = new Bundle();
                    args.putLong("chat_id", -peerId);
                    finishFragment();
                    AndroidUtilities.runOnUIThread(() -> {
                        list.openTopicsBeside(args);
                        RightSlidingDialogContainer.fragmentDialogId = getUserConfig().getClientUserId();
                    }, 700);
                    return;
                }
            }
        });
    }

    private void show(String type, View anchor) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final Runnable nothing = () -> {};
        if (type.startsWith(TOPICS)) {
            showTopics(type.substring(TOPICS.length()));
            return;
        }
        switch (type) {
            case "add_birthday":
                banner.clear();
                banner.setText(getString(R.string.BirthdaySetupTitle), getString(R.string.BirthdaySetupMessage));
                banner.setIcon(R.drawable.brina_hint_cake, 0xFFFF7700, 0xFFF5A114);
                banner.setAction(getString(R.string.Add));
                banner.setOnClickListener(v -> show("birthday_picker", v));
                showBanner();
                break;
            case "friend_birthday":
                final ArrayList<TLRPC.User> users = new ArrayList<>();
                users.add(sampleUser(1, "Maya"));
                users.add(sampleUser(2, "Leo"));
                banner.clear();
                banner.setAvatars(currentAccount, users);
                banner.setText(AndroidUtilities.replaceTags(LocaleController.formatPluralString("BirthdayTodayMultipleTitle", users.size())), getString(R.string.BirthdayTodayMultipleMessage2));
                banner.setAction(getString(R.string.BrinaHintGift));
                banner.setOnClickListener(v -> hideBanner());
                showBanner();
                break;
            case "birthday_picker":
                showDialog(AlertsCreator.createBirthdayPickerDialog(context, getString(R.string.EditProfileBirthdayTitle), getString(R.string.EditProfileBirthdayButton), null, birthday -> {}, nothing, false, false, getResourceProvider()).create());
                break;
            case "channel_composer":
                ComposerPreview.show(getParentActivity(), currentAccount, (FrameLayout) fragmentView);
                break;
            case "camera_test":
                if (CameraCapabilityProvider.isSupported()) {
                    CameraCheck.run((FrameLayout) fragmentView, result -> {
                        if (getContext() != null) {
                            showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                                .setTitle(getString(R.string.BrinaPreviewCamera)).setMessage(result).setPositiveButton(getString(R.string.OK), null).create());
                        }
                    });
                }
                break;
            case "typing_bubble":
                final Bundle chat = new Bundle();
                chat.putLong("user_id", getUserConfig().getClientUserId());
                chat.putBoolean("preview_typing", true);
                presentFragment(new ChatActivity(chat));
                break;
            case "call_recording":
            case "call_incoming":
                final TLRPC.User caller = sampleUser(1, "Maya");
                caller.last_name = "Fernandes";
                caller.username = "maya";
                CallPreview.open(getParentActivity(), currentAccount, caller, "call_incoming".equals(type));
                break;
            case "call_summary":
                CallSummaryCheck.run(context, getString(R.string.BrinaPreviewRecorderName), sample -> {
                    if (sample != null && getContext() != null) {
                        showDialog(new CallSummarySheet(getContext(), sample, null, getResourceProvider()));
                    }
                });
                break;
            case "call_log_recording":
                final Bundle log = new Bundle();
                log.putBoolean("preview_recording", true);
                presentFragment(new CallLogActivity(log));
                break;
            case "call_recorder_test":
                BulletinFactory.of(this).createSimpleBulletin(R.raw.info, getString(R.string.BrinaPreviewRecorderBusy)).show();
                final String name = getString(R.string.BrinaPreviewRecorderName);
                CallRecorderCheck.run(currentAccount, name, false, mono -> CallRecorderCheck.run(currentAccount, name, true, stereo -> {
                    if (getContext() != null) {
                        showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                            .setTitle(getString(R.string.BrinaPreviewRecorder)).setMessage(mono + "\n\n" + stereo).setPositiveButton(getString(R.string.OK), null).create());
                    }
                }));
                break;
            case "bulletin":
                BulletinFactory.of(this).createSimpleBulletin(R.raw.copy, getString(R.string.LinkCopied)).show();
                break;
            case "bulletin_undo":
                BulletinFactory.of(this).createUndoBulletin(getString(R.string.BrinaPreviewUndoText), nothing, nothing).show();
                break;
            case "context_menu":
                ItemOptions.makeOptions(this, anchor)
                    .add(R.drawable.msg_copy, getString(R.string.Copy), nothing)
                    .add(R.drawable.msg_forward, getString(R.string.Forward), nothing)
                    .add(R.drawable.msg_delete, getString(R.string.Delete), true, nothing)
                    .show();
                break;
            case "alert_dialog":
            case "alert_destructive":
                final boolean destructive = "alert_destructive".equals(type);
                final AlertDialog dialog = new AlertDialog.Builder(context, getResourceProvider())
                    .setTitle(getString(TITLES[destructive ? 7 : 6]))
                    .setMessage(getString(R.string.BrinaPreviewDialogText))
                    .setPositiveButton(getString(destructive ? R.string.Delete : R.string.OK), null)
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .create();
                showDialog(dialog);
                if (destructive && dialog.getButton(AlertDialog.BUTTON_POSITIVE) instanceof TextView) {
                    ((TextView) dialog.getButton(AlertDialog.BUTTON_POSITIVE)).setTextColor(getThemedColor(Theme.key_text_RedBold));
                }
                break;
        }
    }

    private void showBanner() {
        banner.setOnCloseListener(v -> hideBanner());
        bannerPanel.setViewVisible(banner, true);
    }

    private void hideBanner() {
        bannerPanel.setViewVisible(banner, false);
    }

    private static TLRPC.User sampleUser(long id, String name) {
        final TLRPC.TL_user user = new TLRPC.TL_user();
        user.id = id;
        user.first_name = name;
        return user;
    }
}
