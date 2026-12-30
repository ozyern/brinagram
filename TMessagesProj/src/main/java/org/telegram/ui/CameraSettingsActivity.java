package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.VideoMode;
import org.telegram.ui.Brinagram.camera.CameraPrefs;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.glass.GlassSegmentedControl;

import java.util.ArrayList;
import java.util.List;

public class CameraSettingsActivity extends UniversalFragment {

    static final int TAB_GENERAL = 0, TAB_PHOTOS = 1, TAB_VIDEOS = 2;
    static final int ID_TABS = 1, ID_GRID = 2, ID_LEVEL = 3, ID_SOUND = 4, ID_MIRROR = 5, ID_SAVE = 6, ID_KEEP_MODE = 7, ID_HAPTICS = 8,
        ID_PHOTO_SIZE = 20, ID_RATIO = 21, ID_HDR = 22, ID_FAST = 23, ID_HD = 24, ID_WATERMARK = 25,
        ID_VIDEO_SIZE = 40, ID_FPS = 41, ID_CODEC = 42, ID_STEADY = 43, ID_AUDIO = 44, ID_NOTE_REAR = 45;
    private static final int[] AUDIO = {96, 128, 192};

    private int tab;

    public CameraSettingsActivity() {
        this(TAB_GENERAL);
    }

    public CameraSettingsActivity(int tab) {
        this.tab = tab;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaCameraSettingsTitle);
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

    private static String[] strings(int... ids) {
        final String[] result = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            result[i] = getString(ids[i]);
        }
        return result;
    }

    private void refresh() {
        listView.adapter.update(true);
    }

    private static UItem check(int id, int title, String key) {
        return UItem.asCheck(id, getString(title)).setChecked(CameraPrefs.is(key));
    }

    private UItem choice(int id, int title, String key, String... names) {
        return GlassSegmentedControl.asItem(id, getString(title), names, Math.min(names.length - 1, CameraPrefs.get(key)), i -> CameraPrefs.set(key, i));
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(GlassSegmentedControl.asItem(ID_TABS, null, strings(R.string.BrinaCameraGeneral, R.string.BrinaCameraPhotos, R.string.BrinaCameraVideos), tab, i -> {
            tab = i;
            refresh();
        }));
        items.add(UItem.asShadow(null));
        final Lens back = CameraCapabilityProvider.lens(false) != null ? CameraCapabilityProvider.lens(false) : CameraCapabilityProvider.lens(true);
        if (tab == TAB_GENERAL) {
            items.add(choice(ID_GRID, R.string.BrinaCameraGrid, CameraPrefs.GRID, strings(R.string.BrinaCameraOff, R.string.BrinaCameraGridThirds, R.string.BrinaCameraGridGolden, R.string.BrinaCameraGridDiagonal)));
            items.add(check(ID_LEVEL, R.string.BrinaCameraLevel, CameraPrefs.LEVEL));
            items.add(UItem.asShadow(getString(R.string.BrinaCameraLevelInfo)));
            items.add(check(ID_MIRROR, R.string.BrinaCameraMirror, CameraPrefs.MIRROR));
            items.add(check(ID_KEEP_MODE, R.string.BrinaCameraKeepMode, CameraPrefs.KEEP_MODE));
            items.add(check(ID_SOUND, R.string.BrinaCameraSound, CameraPrefs.SOUND));
            items.add(check(ID_HAPTICS, R.string.BrinaCameraHaptics, CameraPrefs.HAPTICS));
            items.add(UItem.asShadow(null));
            items.add(check(ID_SAVE, R.string.BrinaCameraSave, CameraPrefs.SAVE_COPY));
            items.add(UItem.asShadow(getString(R.string.BrinaCameraSaveInfo)));
        } else if (tab == TAB_PHOTOS) {
            if (back != null) {
                final String[] sizes = new String[3];
                for (int i = 0; i < sizes.length; i++) {
                    final android.util.Size size = back.photoSize(4f / 3f, i);
                    sizes[i] = Math.round(size.getWidth() * (size.getHeight() / 1e6f)) + " MP";
                }
                items.add(choice(ID_PHOTO_SIZE, R.string.BrinaCameraPhotoSize, CameraPrefs.PHOTO_SIZE, sizes));
            }
            items.add(choice(ID_RATIO, R.string.BrinaCameraRatio, CameraPrefs.RATIO, strings(R.string.BrinaCameraRatio43, R.string.BrinaCameraRatio169, R.string.BrinaCameraRatio11, R.string.BrinaCameraRatioFull)));
            items.add(UItem.asShadow(null));
            if (back != null && back.hdrScene) {
                items.add(check(ID_HDR, R.string.BrinaCameraHdr, CameraPrefs.HDR));
            }
            if (back != null && back.manual) {
                items.add(check(ID_FAST, R.string.BrinaCameraFastShutter, CameraPrefs.FAST_SHUTTER));
            }
            items.add(UItem.asShadow(getString(R.string.BrinaCameraFastShutterInfo)));
            items.add(UItem.asCheck(ID_HD, getString(R.string.BrinaCameraHd)).setChecked(SharedConfig.photoHighQualityDefault));
            items.add(check(ID_WATERMARK, R.string.BrinaCameraWatermark, CameraPrefs.WATERMARK));
            items.add(UItem.asShadow(getString(R.string.BrinaCameraWatermarkInfo)));
        } else {
            final VideoMode now = back == null ? null : back.videoMode(CameraPrefs.get(CameraPrefs.VIDEO_HEIGHT), CameraPrefs.get(CameraPrefs.VIDEO_FPS));
            if (now != null) {
                final List<Integer> heights = new ArrayList<>(), rates = new ArrayList<>();
                for (VideoMode mode : back.videoModes) {
                    if (!heights.contains(mode.height)) {
                        heights.add(mode.height);
                    }
                    if (mode.height == now.height) {
                        rates.add(mode.fps);
                    }
                }
                final String[] sizes = new String[heights.size()], speeds = new String[rates.size()];
                for (int i = 0; i < sizes.length; i++) {
                    sizes[i] = VideoMode.sizeLabel(heights.get(i));
                }
                for (int i = 0; i < speeds.length; i++) {
                    speeds[i] = rates.get(i) + " fps";
                }
                items.add(GlassSegmentedControl.asItem(ID_VIDEO_SIZE, getString(R.string.BrinaCameraSize), sizes, heights.indexOf(now.height), i -> {
                    CameraPrefs.set(CameraPrefs.VIDEO_HEIGHT, heights.get(i));
                    refresh();
                }));
                items.add(GlassSegmentedControl.asItem(ID_FPS, getString(R.string.BrinaCameraRate), speeds, rates.indexOf(now.fps), i -> CameraPrefs.set(CameraPrefs.VIDEO_FPS, rates.get(i))));
            }
            items.add(GlassSegmentedControl.asItem(ID_CODEC, getString(R.string.BrinaCameraCodec), new String[] {"H.264", "H.265"}, CameraPrefs.is(CameraPrefs.HEVC) ? 1 : 0, i -> CameraPrefs.set(CameraPrefs.HEVC, i == 1)));
            items.add(UItem.asShadow(getString(R.string.BrinaCameraCodecInfo)));
            if (back != null && back.steady()) {
                items.add(check(ID_STEADY, R.string.BrinaCameraSteady, CameraPrefs.STEADY));
                items.add(UItem.asShadow(getString(R.string.BrinaCameraSteadyInfo)));
            }
            final String[] names = new String[AUDIO.length];
            int audio = 0;
            for (int i = 0; i < AUDIO.length; i++) {
                names[i] = AUDIO[i] + " kbps";
                audio = AUDIO[i] == CameraPrefs.get(CameraPrefs.AUDIO_KBPS) ? i : audio;
            }
            items.add(GlassSegmentedControl.asItem(ID_AUDIO, getString(R.string.BrinaCameraAudio), names, audio, i -> CameraPrefs.set(CameraPrefs.AUDIO_KBPS, AUDIO[i])));
            items.add(UItem.asShadow(null));
            items.add(check(ID_NOTE_REAR, R.string.BrinaCameraNoteRear, CameraPrefs.NOTE_REAR));
            items.add(UItem.asShadow(null));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_LEVEL: CameraPrefs.toggle(CameraPrefs.LEVEL); break;
            case ID_MIRROR: CameraPrefs.toggle(CameraPrefs.MIRROR); break;
            case ID_KEEP_MODE: CameraPrefs.toggle(CameraPrefs.KEEP_MODE); break;
            case ID_SOUND: CameraPrefs.toggle(CameraPrefs.SOUND); break;
            case ID_HAPTICS: CameraPrefs.toggle(CameraPrefs.HAPTICS); break;
            case ID_SAVE: CameraPrefs.toggle(CameraPrefs.SAVE_COPY); break;
            case ID_HDR: CameraPrefs.toggle(CameraPrefs.HDR); break;
            case ID_FAST: CameraPrefs.toggle(CameraPrefs.FAST_SHUTTER); break;
            case ID_WATERMARK: CameraPrefs.toggle(CameraPrefs.WATERMARK); break;
            case ID_STEADY: CameraPrefs.toggle(CameraPrefs.STEADY); break;
            case ID_NOTE_REAR: CameraPrefs.toggle(CameraPrefs.NOTE_REAR); break;
            case ID_HD:
                SharedConfig.photoHighQualityDefault = !SharedConfig.photoHighQualityDefault;
                ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putBoolean("photoHighQualityDefault", SharedConfig.photoHighQualityDefault).apply();
                break;
            default:
                return;
        }
        refresh();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
