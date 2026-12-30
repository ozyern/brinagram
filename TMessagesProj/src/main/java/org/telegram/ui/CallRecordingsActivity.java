package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Brinagram.calls.CallRecording;
import org.telegram.ui.Brinagram.calls.CallRecordingCell;
import org.telegram.ui.Brinagram.calls.CallRecordingPlayerView;
import org.telegram.ui.Brinagram.calls.CallRecordingStore;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CallRecordingsActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    private final long peerId;
    private String query = "";
    private @Nullable CallRecordingPlayerView player;
    private TextView emptyView;

    public CallRecordingsActivity() {
        this(0);
    }

    public CallRecordingsActivity(long peerId) {
        this.peerId = peerId;
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.callRecordingsChanged);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.callRecordingsChanged);
        if (player != null) {
            player.release();
        }
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        refresh();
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
    protected CharSequence getTitle() {
        return getString(R.string.BrinaRecordings);
    }

    @Override
    public View createView(Context context) {
        player = new CallRecordingPlayerView(this, context);
        final FrameLayout content = (FrameLayout) super.createView(context);
        final ActionBarMenu menu = actionBar.createMenu();
        final ActionBarMenuItem search = menu.addItem(1, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchCollapse() {
                filter("");
            }

            @Override
            public void onTextChanged(EditText field) {
                filter(field.getText().toString());
            }
        });
        search.setSearchFieldHint(getString(R.string.Search));
        search.setContentDescription(getString(R.string.Search));

        emptyView = new TextView(context);
        emptyView.setTextSize(16);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        content.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 40, 0, 40, 0));

        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        refresh();
        return fragmentView;
    }

    private void filter(String text) {
        query = text.trim().toLowerCase(Locale.getDefault());
        refresh();
    }

    private void refresh() {
        if (listView == null || emptyView == null) {
            return;
        }
        listView.adapter.update(true);
        final boolean none = found().isEmpty();
        emptyView.setVisibility(none ? View.VISIBLE : View.GONE);
        emptyView.setText(getString(query.isEmpty() ? R.string.BrinaRecordingsEmpty : R.string.NoResult));
    }

    private List<CallRecording> found() {
        final List<CallRecording> all = CallRecordingStore.getInstance().list(currentAccount, peerId);
        if (query.isEmpty()) {
            return all;
        }
        final ArrayList<CallRecording> matches = new ArrayList<>();
        for (CallRecording recording : all) {
            final String text = recording.name() + " " + recording.peerName + " " + day(recording) + " " + AndroidUtilities.formatLongDuration((int) (recording.durationMs / 1000));
            if (text.toLowerCase(Locale.getDefault()).contains(query)) {
                matches.add(recording);
            }
        }
        return matches;
    }

    private static String day(CallRecording recording) {
        return LocaleController.formatDateChat(recording.startedAt() / 1000);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final List<CallRecording> found = found();
        String day = null;
        long bytes = 0;
        for (CallRecording recording : found) {
            final String next = day(recording);
            if (!next.equals(day)) {
                if (day != null) {
                    items.add(UItem.asShadow(null));
                }
                day = next;
                items.add(UItem.asHeader(day));
            }
            items.add(CallRecordingCell.Factory.of(recording));
            if (player != null && player.getRecording() == recording) {
                items.add(UItem.asCustom(player, CallRecordingPlayerView.HEIGHT_DP));
            }
            bytes += recording.bytes;
        }
        if (!found.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.formatString(R.string.BrinaRecordingsStorage, found.size(), AndroidUtilities.formatFileSize(bytes))));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof CallRecording && player != null) {
            player.open(player.getRecording() == item.object ? null : (CallRecording) item.object);
            listView.adapter.update(true);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
