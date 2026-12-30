package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Rows of Brinagram's own settings pages for the search field in Settings. */
final class BrinaSettingsIndex {

    private static final int FIRST_GUID = 90000;
    private static final int PAGE_SPAN = 1000;

    private static final int[][] BRINAGRAM = {
        {BrinaSettingsActivity.ID_AVATARS, R.string.BrinaAvatarCorners},
        {BrinaSettingsActivity.ID_LIQUID_GLASS, R.string.BrinaLiquidGlass},
        {BrinaSettingsActivity.ID_DOCK_FOLDS, R.string.BrinaDockFolds},
        {BrinaSettingsActivity.ID_BACKUP_SAVE, R.string.BrinaBackupSave},
        {BrinaSettingsActivity.ID_BACKUP_RESTORE, R.string.BrinaBackupRestore},
        {BrinaSettingsActivity.ID_PLAIN_CHAT_BACKGROUND, R.string.BrinaPlainChatBackground},
        {BrinaSettingsActivity.ID_SHOW_MESSAGE_TIME, R.string.BrinaShowMessageTime},
        {BrinaSettingsActivity.ID_HIDE_KEYBOARD, R.string.BrinaHideKeyboardOnScroll},
        {BrinaSettingsActivity.ID_NEXT_CHANNEL, R.string.BrinaDisableNextChannel},
        {BrinaSettingsActivity.ID_GREETING_STICKER, R.string.BrinaDisableGreetingSticker},
        {BrinaSettingsActivity.ID_CLEAN_LINKS, R.string.BrinaCleanLinks},
        {BrinaSettingsActivity.ID_INSTANT_CAMERA, R.string.BrinaDisableInstantCamera},
        {BrinaSettingsActivity.ID_VOICE_AUTOPLAY, R.string.BrinaDisableVoiceAutoplay},
        {BrinaSettingsActivity.ID_PROXIMITY, R.string.BrinaDisableProximity},
        {BrinaSettingsActivity.ID_NOISE, R.string.BrinaVoiceNoise},
        {BrinaSettingsActivity.ID_FILE_NAMES, R.string.BrinaKeepFileNames},
        {BrinaSettingsActivity.ID_ASK_BEFORE_CALL, R.string.BrinaAskBeforeCall},
        {BrinaSettingsActivity.ID_SWIPE_TO_ANSWER, R.string.BrinaSwipeToAnswer},
        {BrinaSettingsActivity.ID_PREVIEW_POPUPS, R.string.BrinaPreviewTitle},
        {BrinaSettingsActivity.ID_REPLAY_SETUP, R.string.BrinaSetupReplay},
    };

    private static final int[][] NETWORK = {
        {NetworkSettingsActivity.ID_PROFILE, R.string.BrinaDownloadSpeed},
        {NetworkSettingsActivity.ID_UPLOAD, R.string.BrinaUploadBoost},
        {NetworkSettingsActivity.ID_PRIORITIZE, R.string.BrinaPrioritizeManual},
        {NetworkSettingsActivity.ID_KEEP_ALIVE, R.string.BrinaKeepAlive},
        {NetworkSettingsActivity.ID_IPV4, R.string.BrinaFastIpv4},
        {NetworkSettingsActivity.ID_IPV6, R.string.BrinaPreferIPv6},
        {NetworkSettingsActivity.ID_FASTEST_PROXY, R.string.BrinaFastestProxy},
        {NetworkSettingsActivity.ID_DIRECT, R.string.BrinaDirectWithoutProxy},
        {NetworkSettingsActivity.ID_INFO, R.string.BrinaDiagnostics},
        {NetworkSettingsActivity.ID_RESET, R.string.BrinaDiagReset},
    };

    private static final int[][] GLASS = {
        {GlassSettingsActivity.ID_REFRACTION, R.string.BrinaGlassRefraction},
        {GlassSettingsActivity.ID_GLARE, R.string.BrinaGlassGlare},
        {GlassSettingsActivity.ID_FIRST_EMOJI, R.string.BrinaEmojiStyle},
        {GlassSettingsActivity.ID_REDUCED, R.string.BrinaGlassReduced},
        {GlassSettingsActivity.ID_CONTRAST, R.string.BrinaGlassContrast},
    };

    private static final int[][] GLASS_ADVANCED = {
        {GlassSettingsActivity.ID_VIBRANCY, R.string.BrinaGlassVibrancy},
        {GlassSettingsActivity.ID_BLUR, R.string.BrinaGlassBlur},
        {GlassSettingsActivity.ID_LENS_HEIGHT, R.string.BrinaGlassLensHeight},
        {GlassSettingsActivity.ID_LENS_AMOUNT, R.string.BrinaGlassLensAmount},
        {GlassSettingsActivity.ID_ABERRATION, R.string.BrinaGlassAberration},
        {GlassSettingsActivity.ID_DEPTH, R.string.BrinaGlassDepth},
        {GlassSettingsActivity.ID_STYLE_LIQUID, R.string.BrinaGlassStyle},
        {GlassSettingsActivity.ID_SURFACE_TINT, R.string.BrinaGlassTint},
        {GlassSettingsActivity.ID_SURFACE_OPACITY, R.string.BrinaGlassTintOpacity},
        {GlassSettingsActivity.ID_PUCK_COLOR, R.string.BrinaGlassPuck},
        {GlassSettingsActivity.ID_HIGHLIGHT_COLOR, R.string.BrinaGlassHighlight},
        {GlassSettingsActivity.ID_ADAPTIVE, R.string.BrinaGlassAdaptive},
        {GlassSettingsActivity.ID_DOCK, R.string.BrinaGlassDock},
    };

    private static final int[][] CALL_RECORDING = {
        {CallRecordingSettingsActivity.ID_ENABLED, R.string.BrinaRecordEnabled},
        {CallRecordingSettingsActivity.ID_RECORDINGS, R.string.BrinaRecordings},
        {CallRecordingSettingsActivity.ID_FIRST_AUTO, R.string.BrinaRecordAuto},
        {CallRecordingSettingsActivity.ID_PEOPLE, R.string.BrinaRecordPeople},
        {CallRecordingSettingsActivity.ID_STEREO, R.string.BrinaRecordChannels},
        {CallRecordingSettingsActivity.ID_HIGH, R.string.BrinaRecordQuality},
        {CallRecordingSettingsActivity.ID_DEVICE, R.string.BrinaRecordPlace},
        {CallRecordingSettingsActivity.ID_KEEP, R.string.BrinaRecordKeep},
        {CallRecordingSettingsActivity.ID_CAP, R.string.BrinaRecordCap},
    };

    private static final int[][] CAMERA_GENERAL = {
        {CameraSettingsActivity.ID_GRID, R.string.BrinaCameraGrid},
        {CameraSettingsActivity.ID_LEVEL, R.string.BrinaCameraLevel},
        {CameraSettingsActivity.ID_MIRROR, R.string.BrinaCameraMirror},
        {CameraSettingsActivity.ID_KEEP_MODE, R.string.BrinaCameraKeepMode},
        {CameraSettingsActivity.ID_SOUND, R.string.BrinaCameraSound},
        {CameraSettingsActivity.ID_SAVE, R.string.BrinaCameraSave},
    };

    private static final int[][] CAMERA_PHOTOS = {
        {CameraSettingsActivity.ID_PHOTO_SIZE, R.string.BrinaCameraPhotoSize},
        {CameraSettingsActivity.ID_RATIO, R.string.BrinaCameraRatio},
        {CameraSettingsActivity.ID_HDR, R.string.BrinaCameraHdr},
        {CameraSettingsActivity.ID_FAST, R.string.BrinaCameraFastShutter},
        {CameraSettingsActivity.ID_HD, R.string.BrinaCameraHd},
        {CameraSettingsActivity.ID_WATERMARK, R.string.BrinaCameraWatermark},
    };

    private static final int[][] CAMERA_VIDEOS = {
        {CameraSettingsActivity.ID_VIDEO_SIZE, R.string.BrinaCameraSize},
        {CameraSettingsActivity.ID_FPS, R.string.BrinaCameraRate},
        {CameraSettingsActivity.ID_CODEC, R.string.BrinaCameraCodec},
        {CameraSettingsActivity.ID_STEADY, R.string.BrinaCameraSteady},
        {CameraSettingsActivity.ID_AUDIO, R.string.BrinaCameraAudio},
        {CameraSettingsActivity.ID_NOTE_REAR, R.string.BrinaCameraNoteRear},
    };

    private final BaseFragment from;
    private final ArrayList<ProfileActivity.SearchAdapter.SearchResult> results = new ArrayList<>();

    private BrinaSettingsIndex(BaseFragment from) {
        this.from = from;
    }

    static ArrayList<ProfileActivity.SearchAdapter.SearchResult> of(BaseFragment from) {
        final BrinaSettingsIndex index = new BrinaSettingsIndex(from);
        index.addPage(0, R.string.BrinaSettings, R.drawable.brina_set_sliders, BRINAGRAM, BrinaSettingsActivity::new);
        index.addPage(1, R.string.BrinaNetworkTitle, R.drawable.brina_set_sliders, NETWORK, NetworkSettingsActivity::new);
        index.addPage(2, R.string.BrinaGlassTitle, R.drawable.brina_set_glass, GLASS, GlassSettingsActivity::new);
        index.addPage(3, R.string.BrinaGlassAdvancedTitle, R.drawable.brina_set_glass, GLASS_ADVANCED, () -> new GlassSettingsActivity(true));
        index.addPage(4, R.string.BrinaDeclutterTitle, R.drawable.brina_set_chats, declutterRows(), ChatDeclutterActivity::new);
        index.addPage(5, R.string.BrinaMotionTitle, R.drawable.brina_set_sliders, new int[][] {{MotionSettingsActivity.ID_FIRST_SPEED, R.string.BrinaMotionSpeed}, {MotionSettingsActivity.ID_FIRST_HAPTIC, R.string.BrinaHapticStrength}}, MotionSettingsActivity::new);
        index.addPage(6, R.string.BrinaRecordTitle, R.drawable.brina_set_sliders, CALL_RECORDING, CallRecordingSettingsActivity::new);
        index.addPage(7, R.string.BrinaAbout, R.drawable.brina_set_about, new int[0][], AboutActivity::new);
        index.addPage(8, R.string.BrinaCameraSettingsTitle, R.drawable.brina_set_sliders, CAMERA_GENERAL, CameraSettingsActivity::new);
        index.addRows(9, R.string.BrinaCameraSettingsTitle, R.drawable.brina_set_sliders, CAMERA_PHOTOS, () -> new CameraSettingsActivity(CameraSettingsActivity.TAB_PHOTOS));
        index.addRows(10, R.string.BrinaCameraSettingsTitle, R.drawable.brina_set_sliders, CAMERA_VIDEOS, () -> new CameraSettingsActivity(CameraSettingsActivity.TAB_VIDEOS));
        return index.results;
    }

    private static int[][] declutterRows() {
        final int switches = ChatDeclutterActivity.TITLES.length;
        final int[][] rows = new int[switches + 3][];
        for (int i = 0; i < switches; i++) {
            rows[i] = new int[] {ChatDeclutterActivity.ID_FIRST_SWITCH + i, ChatDeclutterActivity.TITLES[i]};
        }
        rows[switches] = new int[] {ChatDeclutterActivity.ID_SELECTION_MENU, R.string.BrinaSelectionMenu};
        rows[switches + 1] = new int[] {ChatDeclutterActivity.ID_LONG_PRESS, R.string.BrinaDockLongPress};
        rows[switches + 2] = new int[] {ChatDeclutterActivity.ID_DOUBLE_TAP, R.string.BrinaDockDoubleTap};
        return rows;
    }

    private void addPage(int page, int title, int icon, int[][] rows, Utilities.Callback0Return<UniversalFragment> create) {
        final int guid = FIRST_GUID + page * PAGE_SPAN;
        final String name = getString(title);
        results.add(new ProfileActivity.SearchAdapter.SearchResult(guid, name, icon, () -> from.presentFragment(create.run())));
        addRows(page, title, icon, rows, create);
    }

    private void addRows(int page, int title, int icon, int[][] rows, Utilities.Callback0Return<UniversalFragment> create) {
        final int guid = FIRST_GUID + page * PAGE_SPAN;
        final String name = getString(title);
        for (int[] row : rows) {
            results.add(new ProfileActivity.SearchAdapter.SearchResult(guid + row[0] + 1, getString(row[1]), name, icon,
                () -> from.presentFragment(create.run().focusOn(row[0]))));
        }
    }
}
