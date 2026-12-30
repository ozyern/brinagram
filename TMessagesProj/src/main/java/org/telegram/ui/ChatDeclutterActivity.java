package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class ChatDeclutterActivity extends UniversalFragment {

    static final int ID_SELECTION_MENU = 100;
    static final int ID_LONG_PRESS = 110;
    static final int ID_DOUBLE_TAP = 120;

    static final int ID_FIRST_SWITCH = 1;
    static final String[] KEYS = {
        "keepPlaceOnReply", "formattingStrip", "deleteForEveryone", "expandQuotes",
        "unreadOnTop", "disableNumberRounding", "showJoinDate", "showForwardTime",
        "hideStories", "hideBotOpen", "hideChannelBar", "hideGiftButton", "closeBrowserOnDrag"
    };
    static final int[] TITLES = {
        R.string.BrinaKeepPlace, R.string.BrinaFormattingStrip, R.string.BrinaDeleteForEveryone, R.string.BrinaExpandQuotes,
        R.string.BrinaUnreadOnTop, R.string.BrinaDisableNumberRounding, R.string.BrinaShowJoinDate, R.string.BrinaShowForwardTime,
        R.string.BrinaHideStories, R.string.BrinaHideBotOpen, R.string.BrinaHideChannelBar, R.string.BrinaHideGift, R.string.BrinaCloseBrowser
    };
    private static final int[] TABS = {R.string.MainTabsChats, R.string.MainTabsContacts, R.string.Settings, R.string.MainTabsProfile};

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
        return getString(R.string.BrinaDeclutterTitle);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.BrinaSettingsChats)));
        addSwitches(items, 0, 4);
        items.add(UItem.asButton(ID_SELECTION_MENU, getString(R.string.BrinaSelectionMenu)));
        items.add(UItem.asShadow(getString(R.string.BrinaKeepPlaceInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaChatListAndDetails)));
        addSwitches(items, 4, 8);
        items.add(UItem.asShadow(getString(R.string.BrinaUnreadOnTopInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaDeclutterHide)));
        addSwitches(items, 8, KEYS.length);
        items.add(UItem.asShadow(getString(R.string.BrinaCloseBrowserInfo)));

        addGestures(items, ID_LONG_PRESS, R.string.BrinaDockLongPress, false);
        items.add(UItem.asShadow(getString(R.string.BrinaDockLongPressInfo)));
        addGestures(items, ID_DOUBLE_TAP, R.string.BrinaDockDoubleTap, true);
        items.add(UItem.asShadow(null));
    }

    private static void addSwitches(ArrayList<UItem> items, int from, int to) {
        for (int i = from; i < to; i++) {
            items.add(UItem.asCheck(ID_FIRST_SWITCH + i, getString(TITLES[i])).setChecked(BrinaConfig.get(KEYS[i])));
        }
    }

    private static void addGestures(ArrayList<UItem> items, int firstId, int title, boolean doubleTap) {
        items.add(UItem.asHeader(getString(title)));
        for (int tab = 0; tab < TABS.length; tab++) {
            items.add(UItem.asButton(firstId + tab, getString(TABS[tab]), DockGestures.title(BrinaConfig.dockGesture(tab, doubleTap))));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_SELECTION_MENU) {
            presentFragment(new SelectionMenuActivity());
        } else if (item.id >= ID_DOUBLE_TAP) {
            chooseGesture(item.id - ID_DOUBLE_TAP, true);
        } else if (item.id >= ID_LONG_PRESS) {
            chooseGesture(item.id - ID_LONG_PRESS, false);
        } else if (item.id >= ID_FIRST_SWITCH) {
            toggle(KEYS[item.id - ID_FIRST_SWITCH]);
        }
    }

    private void toggle(String key) {
        BrinaConfig.toggle(key);
        listView.adapter.update(true);
        if ("hideStories".equals(key)) {
            getNotificationCenter().postNotificationName(NotificationCenter.storiesUpdated);
            return;
        }
        if ("unreadOnTop".equals(key)) {
            getMessagesController().sortDialogs(null);
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        }
        getNotificationCenter().postNotificationName(NotificationCenter.reloadInterface);
    }

    private void chooseGesture(int tab, boolean doubleTap) {
        showDialog(new AlertDialog.Builder(getParentActivity(), resourceProvider)
            .setTitle(getString(TABS[tab]))
            .setItems(DockGestures.titles(), (dialog, which) -> {
                BrinaConfig.setDockGesture(tab, doubleTap, which);
                listView.adapter.update(true);
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .create());
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
