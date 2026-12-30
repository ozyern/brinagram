package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;
import android.widget.EditText;

import org.telegram.messenger.ContactsController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.Brinagram.calls.CallRecordConfig;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/** Contacts whose calls are recorded without asking each time. */
public class CallRecordPeopleActivity extends UniversalFragment {

    private final ArrayList<TLRPC.User> contacts = new ArrayList<>();
    private ArrayList<Long> chosen = new ArrayList<>();
    private String query = "";

    @Override
    public boolean onFragmentCreate() {
        chosen = CallRecordConfig.people();
        for (TLRPC.TL_contact contact : getContactsController().contacts) {
            final TLRPC.User user = getMessagesController().getUser(contact.user_id);
            if (user != null && !user.self && !user.deleted) {
                contacts.add(user);
            }
        }
        Collections.sort(contacts, (a, b) -> {
            final int picked = Boolean.compare(chosen.contains(b.id), chosen.contains(a.id));
            return picked != 0 ? picked : name(a).compareToIgnoreCase(name(b));
        });
        return super.onFragmentCreate();
    }

    private static String name(TLRPC.User user) {
        return ContactsController.formatName(user.first_name, user.last_name);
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
        super.createView(context);
        actionBar.createMenu().addItem(1, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchCollapse() {
                filter("");
            }

            @Override
            public void onTextChanged(EditText field) {
                filter(field.getText().toString());
            }
        }).setSearchFieldHint(getString(R.string.Search));
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    private void filter(String text) {
        query = text.trim().toLowerCase(Locale.getDefault());
        listView.adapter.update(true);
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaRecordPeople);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < contacts.size(); i++) {
            final TLRPC.User user = contacts.get(i);
            if (query.isEmpty() || name(user).toLowerCase(Locale.getDefault()).contains(query)) {
                items.add(UItem.asUserCheckbox(i + 1, user).setChecked(chosen.contains(user.id)));
            }
        }
        items.add(UItem.asShadow(getString(contacts.isEmpty() ? R.string.NoContacts : R.string.BrinaRecordPeopleInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id <= 0 || item.id > contacts.size()) {
            return;
        }
        final Long id = contacts.get(item.id - 1).id;
        if (!chosen.remove(id)) {
            chosen.add(id);
        }
        CallRecordConfig.setPeople(chosen);
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
