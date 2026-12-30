package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.os.Bundle;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.ui.Components.glass.GlassConfig;

/** Shortcuts that can be put on a long press or a double tap of a tab. */
final class DockGestures {

    static final int STANDARD = 0;
    private static final int NOTHING = 1, SAVED = 2, ARCHIVE = 3, NEW_MESSAGE = 4, SEARCH = 5, READ_ALL = 6, THEME = 7, GLASS = 8;

    private static final int[] TITLES = {
        R.string.BrinaDockStandard, R.string.BrinaDockNothing, R.string.SavedMessages, R.string.ArchivedChats,
        R.string.NewMessageTitle, R.string.SearchChats, R.string.MarkAllAsRead, R.string.BrinaDockTheme, R.string.BrinaDockGlass
    };

    private DockGestures() {}

    static String[] titles() {
        final String[] titles = new String[TITLES.length];
        for (int i = 0; i < titles.length; i++) {
            titles[i] = getString(TITLES[i]);
        }
        return titles;
    }

    static String title(int action) {
        return getString(TITLES[action]);
    }

    static void run(int action, MainTabsActivity tabs, DialogsActivity chats) {
        final Bundle args = new Bundle();
        switch (action) {
            case SAVED:
                args.putLong("user_id", tabs.getUserConfig().getClientUserId());
                tabs.presentFragment(new ChatActivity(args));
                break;
            case ARCHIVE:
                args.putInt("folderId", 1);
                tabs.presentFragment(new DialogsActivity(args));
                break;
            case NEW_MESSAGE:
                chats.openWriteContacts();
                break;
            case SEARCH:
                tabs.showChats();
                chats.openSearch();
                break;
            case READ_ALL:
                chats.markEverythingRead();
                break;
            case THEME:
                chats.toggleNightMode();
                break;
            case GLASS:
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS));
                GlassConfig.touch();
                break;
            case NOTHING:
            default:
                break;
        }
    }
}
