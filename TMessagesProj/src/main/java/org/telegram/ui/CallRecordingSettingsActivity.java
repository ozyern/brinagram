package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.ui.Components.glass.GlassSegmentedControl;
import org.telegram.messenger.NotificationCenter;
import android.content.Context;
import android.os.Build;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Brinagram.calls.CallRecordConfig;
import org.telegram.ui.Brinagram.calls.CallRecordingStore;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class CallRecordingSettingsActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    static final int ID_ENABLED = 1, ID_RECORDINGS = 2, ID_PEOPLE = 3, ID_STEREO = 4, ID_HIGH = 5, ID_DEVICE = 6, ID_KEEP = 7, ID_CAP = 8, ID_FIRST_AUTO = 20;

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.callRecordingsChanged);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.callRecordingsChanged);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (listView != null) {
            listView.adapter.update(false);
        }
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
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        listView.adapter.update(false);
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaRecordTitle);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCheck(ID_ENABLED, getString(R.string.BrinaRecordEnabled)).setChecked(BrinaConfig.callRecording));
        items.add(UItem.asButton(ID_RECORDINGS, getString(R.string.BrinaRecordings), AndroidUtilities.formatFileSize(CallRecordingStore.getInstance().totalBytes(currentAccount))));
        items.add(UItem.asShadow(getString(R.string.BrinaRecordConsent)));

        if (BrinaConfig.callRecording) {
            items.add(UItem.asHeader(getString(R.string.BrinaRecordAuto)));
            final String[] modes = new String[CallRecordConfig.AUTO_TITLES.length];
            for (int i = 0; i < modes.length; i++) {
                modes[i] = getString(CallRecordConfig.AUTO_TITLES[i]);
            }
            items.add(GlassSegmentedControl.asItem(ID_FIRST_AUTO, null, modes, BrinaConfig.callAutoRecord, mode -> {
                BrinaConfig.setCallAutoRecord(mode);
                listView.adapter.update(true);
                if (mode == CallRecordConfig.AUTO_SELECTED && CallRecordConfig.people().isEmpty()) {
                    presentFragment(new CallRecordPeopleActivity());
                }
            }));
            if (BrinaConfig.callAutoRecord == CallRecordConfig.AUTO_SELECTED) {
                items.add(UItem.asButton(ID_PEOPLE, getString(R.string.BrinaRecordPeople), String.valueOf(CallRecordConfig.people().size())));
            }
            items.add(UItem.asShadow(getString(R.string.BrinaRecordAutoInfo)));
        }

        items.add(UItem.asHeader(getString(R.string.BrinaRecordSound)));
        items.add(chooseBetween(ID_STEREO, R.string.BrinaRecordChannels, "callRecordStereo", BrinaConfig.callRecordStereo, R.string.BrinaRecordMono, R.string.BrinaRecordStereo));
        items.add(chooseBetween(ID_HIGH, R.string.BrinaRecordQuality, "callRecordHigh", BrinaConfig.callRecordHigh, R.string.BrinaRecordStandard, R.string.BrinaRecordHigh));
        items.add(UItem.asShadow(getString(R.string.BrinaRecordStereoInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaRecordStorage)));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            items.add(chooseBetween(ID_DEVICE, R.string.BrinaRecordPlace, "callRecordToDevice", BrinaConfig.callRecordToDevice, R.string.BrinaRecordPrivate, R.string.BrinaRecordDevice));
        }
        items.add(UItem.asButton(ID_KEEP, getString(R.string.BrinaRecordKeep), keepTitle(BrinaConfig.callRecordKeepDays)));
        items.add(UItem.asButton(ID_CAP, getString(R.string.BrinaRecordCap), capTitle(BrinaConfig.callRecordCapMb)));
        items.add(UItem.asShadow(getString(R.string.BrinaRecordStorageInfo)));
    }

    private static String keepTitle(int days) {
        return days == 0 ? getString(R.string.BrinaRecordForever) : LocaleController.formatPluralString("Days", days);
    }

    private static String capTitle(int megabytes) {
        return megabytes == 0 ? getString(R.string.BrinaRecordNoCap) : AndroidUtilities.formatFileSize(megabytes * 1024L * 1024L);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_ENABLED:
                BrinaConfig.toggle("callRecording");
                listView.adapter.update(true);
                break;
            case ID_RECORDINGS:
                presentFragment(new CallRecordingsActivity());
                break;
            case ID_PEOPLE:
                presentFragment(new CallRecordPeopleActivity());
                break;
            case ID_KEEP: {
                final CharSequence[] titles = new CharSequence[CallRecordConfig.KEEP_DAYS.length];
                for (int i = 0; i < titles.length; i++) {
                    titles[i] = keepTitle(CallRecordConfig.KEEP_DAYS[i]);
                }
                choose(R.string.BrinaRecordKeep, titles, i -> limit(CallRecordConfig.KEEP_DAYS[i], BrinaConfig.callRecordCapMb));
                break;
            }
            case ID_CAP: {
                final CharSequence[] titles = new CharSequence[CallRecordConfig.CAP_MB.length];
                for (int i = 0; i < titles.length; i++) {
                    titles[i] = capTitle(CallRecordConfig.CAP_MB[i]);
                }
                choose(R.string.BrinaRecordCap, titles, i -> limit(BrinaConfig.callRecordKeepDays, CallRecordConfig.CAP_MB[i]));
                break;
            }
        }
    }

    private void limit(int days, int megabytes) {
        final int losing = CallRecordingStore.getInstance().losing(days, megabytes);
        if (losing == 0) {
            applyLimit(days, megabytes);
            return;
        }
        showDialog(new AlertDialog.Builder(getContext(), resourceProvider)
            .setTitle(getString(R.string.BrinaRecordingDelete))
            .setMessage(LocaleController.formatString(R.string.BrinaRecordLimitDeletes, losing))
            .setPositiveButton(getString(R.string.Delete), (dialog, which) -> applyLimit(days, megabytes))
            .setNegativeButton(getString(R.string.Cancel), null)
            .create());
    }

    private void applyLimit(int days, int megabytes) {
        BrinaConfig.setCallRecordLimits(days, megabytes);
        CallRecordingStore.getInstance().applyLimits();
        listView.adapter.update(true);
    }

    private static UItem chooseBetween(int id, int title, String key, boolean value, int off, int on) {
        return GlassSegmentedControl.asItem(id, getString(title), new String[] {getString(off), getString(on)}, value ? 1 : 0, i -> {
            if (BrinaConfig.get(key) != (i == 1)) {
                BrinaConfig.toggle(key);
            }
        });
    }

    private void choose(int title, CharSequence[] titles, Utilities.Callback<Integer> chosen) {
        showDialog(new AlertDialog.Builder(getContext(), resourceProvider)
            .setTitle(getString(title))
            .setItems(titles, (dialog, which) -> {
                chosen.run(which);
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
