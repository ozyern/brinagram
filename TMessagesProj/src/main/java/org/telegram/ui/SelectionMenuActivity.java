package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.ui.Components.SelectionMenu;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

public class SelectionMenuActivity extends UniversalFragment {

    private static final int ID_RESET = 1;
    private static final int ID_FIRST = 100;

    private List<SelectionMenu.Action> actions = new ArrayList<>(SelectionMenu.actions());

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
        listView.listenReorder(this::onReordered);
        listView.allowReorder(true);
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaSelectionMenu);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.BrinaSelectionMenuHeader)));
        adapter.reorderSectionStart();
        for (int i = 0; i < actions.size(); i++) {
            final SelectionMenu.Action action = actions.get(i);
            final UItem item = UItem.asCheck(ID_FIRST + action.key.hashCode(), titleOf(action)).setChecked(action.shown);
            item.object2 = action;
            items.add(item);
        }
        adapter.reorderSectionEnd();
        items.add(UItem.asShadow(getString(R.string.BrinaSelectionMenuInfo)));
        items.add(UItem.asButton(ID_RESET, getString(R.string.BrinaSelectionMenuReset)));
        items.add(UItem.asShadow(null));
    }

    private CharSequence titleOf(SelectionMenu.Action action) {
        return action.title >>> 24 == 1 ? getContext().getString(action.title) : getString(action.title);
    }

    private void onReordered(int section, ArrayList<UItem> items) {
        final List<SelectionMenu.Action> order = new ArrayList<>();
        for (UItem item : items) {
            if (item.object2 instanceof SelectionMenu.Action) {
                order.add((SelectionMenu.Action) item.object2);
            }
        }
        if (order.size() == actions.size()) {
            actions = order;
            SelectionMenu.save(order);
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_RESET) {
            SelectionMenu.reset();
            actions = new ArrayList<>(SelectionMenu.actions());
        } else if (item.object2 instanceof SelectionMenu.Action) {
            final SelectionMenu.Action action = (SelectionMenu.Action) item.object2;
            action.shown = !action.shown;
            SelectionMenu.save(actions);
        }
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
