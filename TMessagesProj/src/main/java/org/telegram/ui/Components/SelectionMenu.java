package org.telegram.ui.Components;

import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;

import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.R;

import java.util.ArrayList;
import java.util.List;

/** The user's order and choice of actions shown for selected text. */
public final class SelectionMenu {

    public static final int TRANSLATE = 3;

    public static final class Action {
        public final String key;
        public final int id;
        public final int title;
        public boolean shown = true;

        private Action(String key, int id, int title) {
            this.key = key;
            this.id = id;
            this.title = title;
        }
    }

    private static List<Action> actions;

    private SelectionMenu() {}

    private static List<Action> stock() {
        final List<Action> list = new ArrayList<>();
        list.add(new Action("cut", android.R.id.cut, android.R.string.cut));
        list.add(new Action("copy", android.R.id.copy, android.R.string.copy));
        list.add(new Action("paste", android.R.id.paste, android.R.string.paste));
        list.add(new Action("quote", R.id.menu_quote, R.string.Quote));
        list.add(new Action("translate", TRANSLATE, R.string.TranslateMessage));
        list.add(new Action("selectAll", android.R.id.selectAll, android.R.string.selectAll));
        list.add(new Action("spoiler", R.id.menu_spoiler, R.string.Spoiler));
        list.add(new Action("bold", R.id.menu_bold, R.string.Bold));
        list.add(new Action("italic", R.id.menu_italic, R.string.Italic));
        list.add(new Action("mono", R.id.menu_mono, R.string.Mono));
        list.add(new Action("strike", R.id.menu_strike, R.string.Strike));
        list.add(new Action("underline", R.id.menu_underline, R.string.Underline));
        list.add(new Action("link", R.id.menu_link, R.string.CreateLink));
        list.add(new Action("date", R.id.menu_date, R.string.FormattedDate));
        list.add(new Action("regular", R.id.menu_regular, R.string.Regular));
        return list;
    }

    public static List<Action> actions() {
        if (actions == null) {
            actions = parse(BrinaConfig.selectionMenu());
        }
        return actions;
    }

    static List<Action> parse(String saved) {
        final List<Action> rest = stock();
        final List<Action> result = new ArrayList<>();
        for (String entry : saved.split(",")) {
            final boolean shown = !entry.startsWith("-");
            final String key = shown ? entry : entry.substring(1);
            for (Action action : rest) {
                if (action.key.equals(key)) {
                    action.shown = shown;
                    result.add(action);
                    rest.remove(action);
                    break;
                }
            }
        }
        result.addAll(rest);
        return result;
    }

    public static String format(List<Action> list) {
        final List<String> keys = new ArrayList<>();
        for (Action action : list) {
            keys.add(action.shown ? action.key : "-" + action.key);
        }
        return TextUtils.join(",", keys);
    }

    public static void save(List<Action> list) {
        actions = new ArrayList<>(list);
        BrinaConfig.setSelectionMenu(format(list));
    }

    public static void reset() {
        actions = null;
        BrinaConfig.setSelectionMenu("");
    }

    private static boolean isCustom() {
        return !TextUtils.isEmpty(BrinaConfig.selectionMenu());
    }

    public static boolean isShown(int id) {
        for (Action action : actions()) {
            if (action.id == id) {
                return action.shown;
            }
        }
        return true;
    }

    /** An item's order is fixed when it is added, so arranging adds the known items again. */
    public static void arrange(Menu menu) {
        if (!isCustom()) {
            return;
        }
        final List<Action> list = actions();
        for (int i = 0; i < list.size(); i++) {
            final Action action = list.get(i);
            final MenuItem item = menu.findItem(action.id);
            if (item == null) {
                continue;
            }
            final CharSequence title = item.getTitle();
            final int group = item.getGroupId();
            final boolean visible = item.isVisible();
            menu.removeItem(action.id);
            menu.add(group, action.id, i, title).setVisible(visible && action.shown);
        }
    }

    public static void hideUnwanted(Menu menu) {
        if (!isCustom()) {
            return;
        }
        for (Action action : actions()) {
            final MenuItem item = action.shown ? null : menu.findItem(action.id);
            if (item != null) {
                item.setVisible(false);
            }
        }
    }
}
