package org.telegram.ui.Brinagram.camera;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.media.MediaActionSound;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.OrientationEventListener;
import android.view.TextureView;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.HapticTier;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.motion.ElasticTouchController;
import org.telegram.ui.Brinagram.motion.MotionTokens;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;

import java.io.File;
import java.util.Locale;

/** The camera of the attachment sheet: one full screen for photos and videos, laid out the same way in both. */
@RequiresApi(28)
@SuppressLint("ViewConstructor")
public final class CameraShellView extends FrameLayout implements CameraEngine.Listener, TextureView.SurfaceTextureListener, CameraTopBarView.Actions, CameraShutterView.Actions {

    public interface Host {
        Window window();
        boolean canRecord();
        boolean canPhotograph();
        File newFile(boolean video);
        void onPhoto(File file);
        void onVideo(File file, long durationMs, boolean front);
        void onClose();
        void onOpenTaken();
        void onScan();
        void onSettings();
        void onAskForSound();
        void onFailed();
    }

    private static final float EV_REACH = 2f;
    private static final int STEP_TICK = 5;

    private final Host host;
    private final CameraEngine engine = new CameraEngine(this);
    private final FrameLayout finder;
    private final TextureView texture;
    private final CameraFinderOverlay overlay;
    private final CameraTopBarView topBar;
    private final CameraTimerView timer;
    private final CameraFormatPopover popover;
    private final CameraQuickPanelSheet quick;
    private final CameraZoomBarView zoomBar;
    private final CameraShutterView shutter;
    private final CameraModeStripView strip;
    private final CameraButton flip, pause, snapshot;
    private final BackupImageView taken;
    private final TextView takenCount;
    private final OrientationEventListener orientation;
    private final RectF target = new RectF(), openFrom = new RectF(), clip = new RectF();
    private final Rect finderClip = new Rect(), outline = new Rect();
    private MediaActionSound sounds;

    private Lens lens;
    private CameraEngine.Setup setup;
    private boolean front, video, running, recording, paused, takingPhoto, heldVideo, released;
    private int session, rotation, framesToWait, countdown;
    private int flash, evSteps;
    private float slideZoom;
    private float openness = 1f, clipRadius;
    private Bitmap frost;
    private final Runnable countDown = this::countDown;

    public CameraShellView(Context context, boolean front, Host host) {
        super(context);
        this.host = host;
        this.front = front && CameraCapabilityProvider.lens(true) != null || CameraCapabilityProvider.lens(false) == null;
        lens = CameraCapabilityProvider.lens(this.front);
        video = host.canRecord() && (!host.canPhotograph() || CameraPrefs.is(CameraPrefs.KEEP_MODE) && CameraPrefs.is(CameraPrefs.LAST_VIDEO));
        flash = Math.min(CameraEngine.FLASH_ON, CameraPrefs.get(CameraPrefs.FLASH));
        setBackgroundColor(Color.BLACK);
        setClickable(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline o) {
                clip.round(outline);
                o.setRoundRect(outline, clipRadius);
            }
        });

        finder = new FrameLayout(context);
        addView(finder, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        texture = new TextureView(context);
        texture.setSurfaceTextureListener(this);
        finder.addView(texture, new LayoutParams(0, 0));
        overlay = new CameraFinderOverlay(context, rect -> {
            rect.round(finderClip);
            finder.setClipBounds(finderClip);
        });
        addView(overlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        zoomBar = new CameraZoomBarView(context, engine::setZoom);
        addView(zoomBar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(104)));
        shutter = new CameraShutterView(context, this);
        addView(shutter, new LayoutParams(dp(CameraShutterView.SIZE_DP), dp(CameraShutterView.SIZE_DP)));

        taken = new BackupImageView(context);
        taken.setRoundRadius(dp(21));
        final android.graphics.drawable.GradientDrawable plate = new android.graphics.drawable.GradientDrawable();
        plate.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        plate.setColor(CameraStyle.FILM);
        plate.setStroke(1, CameraStyle.EDGE);
        taken.setBackground(plate);
        taken.getImageReceiver().setCrossfadeWithOldImage(true);
        taken.setContentDescription(getString(R.string.BrinaCameraGallery));
        taken.setOnClickListener(v -> {
            if (!recording) {
                host.onOpenTaken();
            }
        });
        ElasticTouchController.attach(taken);
        addView(taken, new LayoutParams(dp(42), dp(42)));
        takenCount = new TextView(context);
        takenCount.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        takenCount.setTypeface(AndroidUtilities.semibold());
        takenCount.setTextColor(CameraStyle.INK);
        takenCount.setGravity(Gravity.CENTER);
        takenCount.setMinWidth(dp(18));
        takenCount.setPadding(dp(5), 0, dp(5), 0);
        final android.graphics.drawable.GradientDrawable badge = new android.graphics.drawable.GradientDrawable();
        badge.setColor(CameraStyle.STRONG);
        badge.setCornerRadius(dp(9));
        takenCount.setBackground(badge);
        takenCount.setVisibility(GONE);
        addView(takenCount, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(18)));

        flip = new CameraButton(context, true, 23).icon(R.drawable.brina_call_flip, getString(R.string.AccDescrSwitchCamera)).onClick(this::flip);
        flip.setVisibility(CameraCapabilityProvider.lens(true) != null && CameraCapabilityProvider.lens(false) != null ? VISIBLE : INVISIBLE);
        addView(flip, new LayoutParams(dp(42), dp(42)));
        pause = new CameraButton(context, true, 24).icon(R.drawable.brina_cam_pause, getString(R.string.BrinaCameraPause)).onClick(this::pauseVideo);
        addView(pause, new LayoutParams(dp(42), dp(42)));
        snapshot = new CameraButton(context, true, 24).icon(R.drawable.brina_cam_snap, getString(R.string.BrinaCameraSnapshot)).onClick(this::snapshot);
        addView(snapshot, new LayoutParams(dp(42), dp(42)));
        pause.setAlpha(0f);
        pause.setVisibility(INVISIBLE);
        snapshot.setAlpha(0f);
        snapshot.setVisibility(INVISIBLE);

        strip = new CameraModeStripView(context, mode -> setVideo(mode == CameraModeStripView.MODE_VIDEO));
        strip.setMode(video ? CameraModeStripView.MODE_VIDEO : CameraModeStripView.MODE_PHOTO, false);
        strip.setVisibility(host.canRecord() && host.canPhotograph() ? VISIBLE : INVISIBLE);
        addView(strip, new LayoutParams(LayoutParams.MATCH_PARENT, dp(32)));

        topBar = new CameraTopBarView(context, this);
        addView(topBar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(76)));
        timer = new CameraTimerView(context);
        addView(timer, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(32), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        popover = new CameraFormatPopover(context, this::rebuildVideo);
        addView(popover, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP));
        quick = new CameraQuickPanelSheet(context, this::onPref, () -> {
            closeDrawers();
            host.onSettings();
        });
        addView(quick, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        orientation = new OrientationEventListener(context) {
            @Override
            public void onOrientationChanged(int degrees) {
                if (degrees == ORIENTATION_UNKNOWN || recording) {
                    return;
                }
                final int off = Math.abs(((degrees - rotation) % 360 + 540) % 360 - 180);
                if (off > 55) {
                    rotation = (degrees + 45) / 90 * 90 % 360;
                    turnIcons();
                }
            }
        };
        shutter.setVideo(video, false);
        overlay.setGrid(CameraPrefs.get(CameraPrefs.GRID));
        overlay.setLevel(CameraPrefs.is(CameraPrefs.LEVEL));
        overlay.setCover(lastSeen());
        refreshChrome();
    }

    private static Bitmap lastSeen() {
        final File file = new File(ApplicationLoader.getFilesDirFixed(), "cthumb.jpg");
        return file.exists() ? BitmapFactory.decodeFile(file.getAbsolutePath()) : null;
    }

    private void turnIcons() {
        final int turn = (360 - rotation) % 360;
        topBar.setTurn(turn);
        flip.setTurn(turn);
        quick.setTurn(turn);
        taken.animate().rotation(turn > 180 ? turn - 360 : turn).setDuration(MotionTokens.MORPH.duration()).setInterpolator(MotionTokens.MORPH.interpolator()).start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (orientation.canDetectOrientation()) {
            orientation.enable();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        orientation.disable();
        removeCallbacks(countDown);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        final int w = right - left, h = bottom - top;
        final int barTop = topEdge() + dp(4), stripY = h - Math.max(AndroidUtilities.navigationBarHeight, dp(14)) - dp(40), shutterY = stripY - dp(81);
        placeCentred(strip, w / 2, stripY);
        placeCentred(shutter, w / 2, shutterY);
        final int side = Math.round(w / 6f);
        placeCentred(taken, side, shutterY);
        takenCount.layout(taken.getRight() - dp(11), taken.getTop() - dp(7), taken.getRight() - dp(11) + takenCount.getMeasuredWidth(), taken.getTop() - dp(7) + takenCount.getMeasuredHeight());
        placeCentred(flip, w - side, shutterY);
        placeCentred(pause, side, shutterY);
        placeCentred(snapshot, w - side, shutterY);
        topBar.layout(0, barTop, w, barTop + topBar.getMeasuredHeight());
        placeCentred(timer, w / 2, barTop + dp(17));
        popover.layout(dp(12), barTop, dp(12) + popover.getMeasuredWidth(), barTop + popover.getMeasuredHeight());
        final int panelBottom = h - Math.max(AndroidUtilities.navigationBarHeight, dp(14)) - dp(14);
        quick.layout(dp(12), panelBottom - quick.getMeasuredHeight(), dp(12) + quick.getMeasuredWidth(), panelBottom);
        measureTarget(w, h);
        final int zoomY = Math.round(Math.min(ratio() == CameraCapabilityProvider.RATIO_1_1 ? topOfPhoto() + w * 4f / 3f : target.bottom, shutterY - dp(48))) - dp(28);
        zoomBar.layout(0, zoomY + dp(22) - zoomBar.getMeasuredHeight(), w, zoomY + dp(22));
        if (changed || !overlay.getViewport().equals(target)) {
            overlay.setViewport(target, !changed);
        }
        layoutTexture();
        if (openness >= 1f) {
            clip.set(0, 0, w, h);
        }
    }

    private static int topEdge() {
        return Math.max(AndroidUtilities.statusBarHeight, dp(24));
    }

    private float topOfPhoto() {
        return topEdge() + dp(60);
    }

    private static void placeCentred(View view, int x, int y) {
        final int l = x - view.getMeasuredWidth() / 2, t = y - view.getMeasuredHeight() / 2;
        view.layout(l, t, l + view.getMeasuredWidth(), t + view.getMeasuredHeight());
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        final int panel = MeasureSpec.makeMeasureSpec(getMeasuredWidth() - dp(24), MeasureSpec.EXACTLY), any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        popover.measure(panel, any);
        quick.measure(panel, any);
    }

    private int ratio() {
        return video ? CameraCapabilityProvider.RATIO_16_9 : Math.min(CameraCapabilityProvider.RATIO_FULL, CameraPrefs.get(CameraPrefs.RATIO));
    }

    /** Long side over short side of what is kept. */
    private float aspect() {
        switch (ratio()) {
            case CameraCapabilityProvider.RATIO_16_9: return 16f / 9f;
            case CameraCapabilityProvider.RATIO_1_1: return 1f;
            case CameraCapabilityProvider.RATIO_FULL: return Math.max(getWidth(), getHeight()) / (float) Math.max(1, Math.min(getWidth(), getHeight()));
            default: return 4f / 3f;
        }
    }

    private void measureTarget(int w, int h) {
        switch (ratio()) {
            case CameraCapabilityProvider.RATIO_16_9:
                target.set(0, topEdge(), w, Math.min(h, topEdge() + w * 16f / 9f));
                break;
            case CameraCapabilityProvider.RATIO_1_1:
                target.set(0, topOfPhoto() + w / 6f, w, topOfPhoto() + w / 6f + w);
                break;
            case CameraCapabilityProvider.RATIO_FULL:
                target.set(0, 0, w, h);
                break;
            default:
                target.set(0, topOfPhoto(), w, topOfPhoto() + w * 4f / 3f);
        }
    }

    private void layoutTexture() {
        if (setup == null || target.isEmpty()) {
            return;
        }
        final float stream = setup.preview.getWidth() / (float) setup.preview.getHeight();
        float w = target.width(), h = w * stream;
        if (h < target.height()) {
            h = target.height();
            w = h / stream;
        }
        final int iw = Math.round(w), ih = Math.round(h);
        if (texture.getMeasuredWidth() != iw || texture.getMeasuredHeight() != ih) {
            texture.measure(MeasureSpec.makeMeasureSpec(iw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ih, MeasureSpec.EXACTLY));
        }
        final int x = Math.round(target.centerX() - w / 2f), y = Math.round(target.centerY() - h / 2f);
        texture.layout(x, y, x + iw, y + ih);
    }

    public void start() {
        running = true;
        refreshChrome();
        rebuild();
    }

    public void stop(Runnable then) {
        running = false;
        cancelCountdown();
        if (recording) {
            stopVideo();
        }
        frost();
        engine.stop(then);
    }

    public boolean isRecording() {
        return recording;
    }

    public boolean isFront() {
        return front;
    }

    public void release(Runnable then) {
        if (released) {
            return;
        }
        released = true;
        keepLastSeen();
        running = false;
        cancelCountdown();
        soften(false);
        engine.release(then);
        if (sounds != null) {
            sounds.release();
            sounds = null;
        }
    }

    private void keepLastSeen() {
        if (overlay.isCovered() || !texture.isAvailable()) {
            return;
        }
        frost();
        final Bitmap last = frost;
        if (last != null) {
            Utilities.globalQueue.postRunnable(() -> {
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(ApplicationLoader.getFilesDirFixed(), "cthumb.jpg"))) {
                    last.compress(Bitmap.CompressFormat.JPEG, 87, out);
                } catch (Exception e) {
                    FileLog.e(e);
                }
            });
        }
    }

    /** After a visit to the settings page. */
    public void onSettingsChanged() {
        overlay.setGrid(CameraPrefs.get(CameraPrefs.GRID));
        overlay.setLevel(CameraPrefs.is(CameraPrefs.LEVEL));
        refreshChrome();
        if (running) {
            rebuild();
        }
    }

    /** Leaves a blurred still in the finder until the next session delivers. */
    private void frost() {
        if (texture.isAvailable() && !overlay.isCovered() && texture.getWidth() > 0) {
            try {
                final int w = 96, h = Math.round(96f * texture.getHeight() / texture.getWidth());
                frost = texture.getBitmap(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888));
                Utilities.stackBlurBitmap(frost, 5);
                overlay.setCover(frost);
                return;
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        overlay.setCover(overlay.getCover());
    }

    private void rebuild() {
        if (!running || released || getWidth() == 0) {
            if (running && !released) {
                post(this::rebuild);
            }
            return;
        }
        frost();
        overlay.hideFocus();
        evSteps = 0;
        showExposure();
        zoomBar.setRange(lens.minZoom, lens.maxZoom);
        final CameraEngine.Setup next = new CameraEngine.Setup();
        next.lens = lens;
        next.video = video;
        if (video) {
            next.mode = lens.videoMode(CameraPrefs.get(CameraPrefs.VIDEO_HEIGHT), CameraPrefs.get(CameraPrefs.VIDEO_FPS));
            next.hevc = CameraPrefs.is(CameraPrefs.HEVC);
            next.audioBitrate = CameraPrefs.get(CameraPrefs.AUDIO_KBPS) * 1000;
            next.preview = next.mode.fast ? new Size(next.mode.width, next.mode.height) : lens.previewSize(16f / 9f);
            next.photo = CameraCapabilityProvider.closest(lens.jpeg, 16f / 9f, Math.max(2_100_000, next.mode.width * next.mode.height), Integer.MAX_VALUE);
            topBar.format.text(next.mode.label(), getString(R.string.BrinaCameraSize) + ", " + next.mode.label());
        } else {
            next.preview = lens.previewSize(aspect());
            next.photo = lens.photoSize(aspect(), CameraPrefs.get(CameraPrefs.PHOTO_SIZE));
        }
        setup = next;
        requestLayout();
        sendOptions();
        engine.setExposure(0);
        engine.setZoom(zoomBar.getZoom());
        final SurfaceTexture surface = texture.getSurfaceTexture();
        if (surface != null) {
            session = engine.start(next, surface);
        }
    }

    private void rebuildVideo() {
        if (video) {
            rebuild();
        }
    }

    private void sendOptions() {
        engine.setOptions(flash, CameraPrefs.is(CameraPrefs.STEADY), CameraPrefs.is(CameraPrefs.HDR), CameraPrefs.is(CameraPrefs.FAST_SHUTTER));
    }

    private void refreshChrome() {
        final boolean silent = getContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED;
        topBar.setMode(video, true, lens.steady(), silent);
        showFlash();
        showSteady();
        showExposure();
        quick.build(lens, video);
        popover.setLens(lens);
    }

    private void showFlash() {
        final int[] icons = {R.drawable.brina_cam_flash_off, R.drawable.brina_cam_flash_auto, R.drawable.brina_cam_flash_on, R.drawable.brina_cam_torch};
        final int[] names = {R.string.AccDescrCameraFlashOff, R.string.AccDescrCameraFlashAuto, R.string.AccDescrCameraFlashOn, R.string.BrinaCameraTorch};
        if (!lens.flash && flash != CameraEngine.FLASH_OFF) {
            topBar.flash.icon(R.drawable.brina_cam_soft, getString(R.string.BrinaCameraSoftLight));
        } else {
            topBar.flash.icon(icons[flash], getString(names[flash]));
        }
    }

    private void showSteady() {
        final boolean on = CameraPrefs.is(CameraPrefs.STEADY);
        topBar.steady.icon(on ? R.drawable.brina_cam_steady : R.drawable.brina_cam_steady_off, getString(R.string.BrinaCameraSteady));
    }

    private void showExposure() {
        final float ev = Math.round(evSteps * lens.evStep * 10f) / 10f;
        topBar.exposure.text("EV " + (ev > 0 ? "+" : "") + String.format(Locale.US, "%.1f", ev == 0f ? 0f : ev), getString(R.string.BrinaCameraExposure));
    }

    private void setVideo(boolean next) {
        if (video == next || recording) {
            return;
        }
        video = next;
        CameraPrefs.set(CameraPrefs.LAST_VIDEO, next);
        closeDrawers();
        cancelCountdown();
        if (flash != CameraEngine.FLASH_OFF) {
            flash = next ? CameraEngine.FLASH_OFF : Math.min(CameraEngine.FLASH_ON, CameraPrefs.get(CameraPrefs.FLASH));
        } else if (!next) {
            flash = CameraPrefs.get(CameraPrefs.FLASH);
        }
        soften(false);
        shutter.setVideo(next, true);
        refreshChrome();
        rebuild();
    }

    private void onPref(String key) {
        switch (key) {
            case CameraPrefs.RATIO:
                rebuild();
                break;
            case CameraPrefs.GRID:
                overlay.setGrid(CameraPrefs.get(key));
                break;
            case CameraPrefs.LEVEL:
                overlay.setLevel(CameraPrefs.is(key));
                break;
            default:
                showSteady();
                sendOptions();
        }
    }

    private void flip() {
        if (recording || takingPhoto || !running) {
            return;
        }
        flip.animate().cancel();
        flip.setRotation(0);
        flip.animate().rotation(180f).setDuration(MotionTokens.MORPH.duration()).setInterpolator(MotionTokens.MORPH.interpolator()).withEndAction(() -> flip.setRotation(0f)).start();
        front = !front;
        lens = CameraCapabilityProvider.lens(front);
        zoomBar.setZoom(1f);
        soften(false);
        if (flash == CameraEngine.FLASH_TORCH) {
            flash = CameraEngine.FLASH_OFF;
        }
        refreshChrome();
        rebuild();
    }

    @Override
    public void close() {
        if (countdown > 0) {
            cancelCountdown();
        } else {
            host.onClose();
        }
    }

    /** @return whether something in front of the finder was closed instead */
    public boolean onBack() {
        if (countdown > 0) {
            cancelCountdown();
            return true;
        }
        return closeDrawers();
    }

    private boolean closeDrawers() {
        final boolean any = quick.isOpen() || popover.isOpen();
        openQuick(false);
        openPopover(false);
        return any;
    }

    private void openQuick(boolean open) {
        if (open) {
            openPopover(false);
            quick.refresh();
        }
        quick.setOpen(open);
        topBar.more.setActive(open);
    }

    private void openPopover(boolean open) {
        if (popover.isOpen() == open) {
            return;
        }
        popover.setOpen(open);
        topBar.setQuiet(open);
    }

    @Override
    public void flash() {
        closeDrawers();
        if (!lens.flash) {
            flash = flash == CameraEngine.FLASH_OFF ? CameraEngine.FLASH_ON : CameraEngine.FLASH_OFF;
            if (video) {
                soften(flash != CameraEngine.FLASH_OFF);
            }
        } else if (video) {
            flash = flash == CameraEngine.FLASH_TORCH ? CameraEngine.FLASH_OFF : CameraEngine.FLASH_TORCH;
        } else {
            flash = (flash + 1) % 4;
        }
        if (!video && flash != CameraEngine.FLASH_TORCH) {
            CameraPrefs.set(CameraPrefs.FLASH, flash);
        }
        showFlash();
        sendOptions();
    }

    private void soften(boolean on) {
        overlay.setSoftLight(on);
        final Window window = host.window();
        if (window != null) {
            final WindowManager.LayoutParams params = window.getAttributes();
            final float wanted = on ? 1f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
            if (params.screenBrightness != wanted) {
                params.screenBrightness = wanted;
                window.setAttributes(params);
            }
        }
    }

    @Override
    public void exposure() {
        closeDrawers();
        if (overlay.isFocusShown()) {
            overlay.hideFocus();
        } else {
            overlay.showFocus(target.centerX(), target.centerY(), false);
            overlay.setFocusState(CameraEngine.FOCUS_IDLE);
            overlay.setExposure(evSteps * lens.evStep / EV_REACH);
        }
    }

    @Override
    public void steady() {
        CameraPrefs.toggle(CameraPrefs.STEADY);
        showSteady();
        quick.refresh();
        sendOptions();
    }

    @Override
    public void format() {
        openQuick(false);
        openPopover(true);
    }

    @Override
    public void sound() {
        host.onAskForSound();
    }

    @Override
    public void scan() {
        closeDrawers();
        host.onScan();
    }

    @Override
    public void more() {
        openQuick(!quick.isOpen());
    }

    @Override
    public void tap() {
        if (closeDrawers() && !recording) {
            return;
        }
        if (video) {
            toggleVideo();
        } else if (countdown > 0) {
            cancelCountdown();
        } else if (CameraPrefs.get(CameraPrefs.TIMER) > 0) {
            countdown = CameraQuickPanelSheet.TIMERS[Math.min(2, CameraPrefs.get(CameraPrefs.TIMER))] + 1;
            countDown();
        } else {
            takePhoto();
        }
    }

    private void countDown() {
        countdown--;
        overlay.setCount(countdown);
        if (countdown == 0) {
            takePhoto();
        } else {
            CameraStyle.feel(HapticTier.MICRO_TICK);
            postDelayed(countDown, 1000);
        }
    }

    private void cancelCountdown() {
        removeCallbacks(countDown);
        countdown = 0;
        overlay.setCount(0);
    }

    @Override
    public boolean hold() {
        if (video || recording || countdown > 0 || !host.canRecord() || !running) {
            return false;
        }
        if (!soundAsked()) {
            return false;
        }
        heldVideo = true;
        slideZoom = zoomBar.getZoom();
        strip.setMode(CameraModeStripView.MODE_VIDEO, true);
        return true;
    }

    @Override
    public void slide(float up) {
        if (up > dp(24)) {
            final float next = zoomBar.clamp(slideZoom * (float) Math.pow(2, (up - dp(24)) / dp(90)));
            zoomBar.setZoom(next);
            engine.setZoom(next);
        }
    }

    @Override
    public void holdEnd() {
        if (!heldVideo) {
            return;
        }
        if (recording) {
            stopVideo();
        }
        heldVideo = false;
    }

    private void takePhoto() {
        if (takingPhoto || !running || overlay.isCovered()) {
            return;
        }
        if (!host.canPhotograph()) {
            host.onFailed();
            return;
        }
        takingPhoto = true;
        if (!lens.flash && flash != CameraEngine.FLASH_OFF) {
            soften(true);
            postDelayed(this::shoot, 420);
        } else {
            shoot();
        }
    }

    private void shoot() {
        if (!running) {
            takingPhoto = false;
            return;
        }
        CameraStyle.feel(HapticTier.THRESHOLD_SNAP);
        play(MediaActionSound.SHUTTER_CLICK);
        overlay.blink();
        engine.takePhoto(rotation);
    }

    private void play(int sound) {
        if (CameraPrefs.is(CameraPrefs.SOUND)) {
            if (sounds == null) {
                sounds = new MediaActionSound();
            }
            sounds.play(sound);
        }
    }

    @Override
    public void onPhoto(int id, byte[] jpeg) {
        final boolean wasTaking = takingPhoto;
        takingPhoto = false;
        if (!video) {
            soften(false);
        }
        if (jpeg == null || !wasTaking || released) {
            return;
        }
        final File file = host.newFile(false);
        final float keep = recording || ratio() == CameraCapabilityProvider.RATIO_4_3 ? 0f : aspect();
        final boolean mirror = front && CameraPrefs.is(CameraPrefs.MIRROR), mark = CameraPrefs.is(CameraPrefs.WATERMARK);
        final boolean quiet = recording;
        Utilities.globalQueue.postRunnable(() -> {
            boolean written = false;
            try {
                CameraPhotoWriter.write(jpeg, file, keep, mirror, mark);
                written = true;
            } catch (Throwable e) {
                FileLog.e(e);
            }
            final boolean ok = written;
            AndroidUtilities.runOnUIThread(() -> {
                if (ok && !released) {
                    if (quiet) {
                        AndroidUtilities.addMediaToGallery(file);
                    } else {
                        host.onPhoto(file);
                    }
                }
            });
        });
    }

    private boolean soundAsked() {
        if (getContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED || CameraPrefs.is(CameraPrefs.MIC_ASKED)) {
            return true;
        }
        CameraPrefs.set(CameraPrefs.MIC_ASKED, true);
        host.onAskForSound();
        return false;
    }

    private void toggleVideo() {
        if (recording) {
            stopVideo();
        } else if (running && !overlay.isCovered() && soundAsked()) {
            startVideo();
        }
    }

    private void startVideo() {
        final boolean sound = getContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        recording = true;
        paused = false;
        play(MediaActionSound.START_VIDEO_RECORDING);
        engine.startVideo(host.newFile(true), rotation, sound);
        CameraStyle.feel(HapticTier.THRESHOLD_SNAP);
        overlay.hideFocus();
        timer.start();
        shutter.setRecording(true);
        showRecording(true);
    }

    private void stopVideo() {
        if (!recording) {
            return;
        }
        recording = false;
        CameraStyle.feel(HapticTier.TOGGLE_FLIP);
        play(MediaActionSound.STOP_VIDEO_RECORDING);
        engine.stopVideo();
        timer.stop();
        shutter.setRecording(false);
        showRecording(false);
    }

    private void showRecording(boolean on) {
        topBar.setQuiet(on);
        fade(strip, !on && host.canPhotograph());
        fade(taken, !on);
        fade(takenCount, !on);
        fade(flip, !on);
        fade(pause, on);
        fade(snapshot, on && host.canPhotograph() && !setup.mode.fast);
        pause.icon(R.drawable.brina_cam_pause, getString(R.string.BrinaCameraPause));
    }

    private static void fade(View view, boolean in) {
        if (view.getVisibility() == GONE) {
            return;
        }
        view.animate().cancel();
        if (in) {
            view.setVisibility(VISIBLE);
        }
        view.animate().alpha(in ? 1f : 0f).setDuration(MotionTokens.MICRO.duration()).setInterpolator(MotionTokens.MICRO.interpolator()).withEndAction(in ? null : () -> view.setVisibility(INVISIBLE)).start();
    }

    private void pauseVideo() {
        if (recording) {
            paused = !paused;
            engine.pauseVideo(paused);
            timer.setPaused(paused);
            pause.icon(paused ? R.drawable.brina_cam_record : R.drawable.brina_cam_pause, getString(paused ? R.string.BrinaCameraResume : R.string.BrinaCameraPause));
        }
    }

    private void snapshot() {
        if (recording && !takingPhoto) {
            takingPhoto = true;
            overlay.blink();
            engine.takePhoto(rotation);
        }
    }

    @Override
    public void onVideo(File file, long durationMs) {
        if (recording) {
            recording = false;
            timer.stop();
            shutter.setRecording(false);
            showRecording(false);
        }
        if (file != null && !released) {
            host.onVideo(file, durationMs, front);
        } else if (running && !released) {
            rebuild();
        }
    }

    @Override
    public void onPreview(int id) {
        if (id == session) {
            framesToWait = 2;
        }
    }

    private void onFinderReady() {
        overlay.hideCover();
        if (heldVideo && video && !recording) {
            startVideo();
        }
    }

    @Override
    public void onFocus(int state) {
        overlay.setFocusState(state);
        if (state == CameraEngine.FOCUS_DONE && overlay.isFocusLocked()) {
            CameraStyle.feel(HapticTier.THRESHOLD_SNAP);
        }
    }

    @Override
    public void onFailed(int id) {
        if (id == session && running) {
            running = false;
            host.onFailed();
        }
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int width, int height) {
        if (running) {
            rebuild();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
        engine.keepFinderSize(surface);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
        engine.stop(surface::release);
        return false;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
        if (framesToWait > 0 && --framesToWait == 0) {
            onFinderReady();
        }
    }

    public void setTaken(int count, String image) {
        if (image != null) {
            taken.setImage(image, "80_80", null);
        } else {
            taken.setImageDrawable(getContext().getResources().getDrawable(R.drawable.brina_cam_gallery));
        }
        takenCount.setVisibility(count > 0 ? VISIBLE : GONE);
        takenCount.setText(String.valueOf(count));
    }

    /** Grows out of the small finder in the sheet, or shrinks back into it. */
    public void setOpenFrom(RectF from) {
        openFrom.set(from);
    }

    public void setOpenness(float value) {
        openness = value;
        final boolean whole = value >= 1f;
        setClipToOutline(!whole);
        if (!whole) {
            clip.set(AndroidUtilities.lerp(openFrom.left, 0, value), AndroidUtilities.lerp(openFrom.top, 0, value), AndroidUtilities.lerp(openFrom.right, getWidth(), value), AndroidUtilities.lerp(openFrom.bottom, getHeight(), value));
            clipRadius = AndroidUtilities.lerp(dp(12), dp(32), Math.min(1f, value));
        }
        final float chrome = Math.max(0f, (value - 0.4f) / 0.6f);
        for (View view : new View[] {topBar, zoomBar, shutter, strip}) {
            view.setAlpha(chrome);
        }
        invalidateOutline();
    }

    private static final int NOTHING = 0, PENDING = 1, PINCH = 2, EXPOSURE = 3, MODE = 4, PANEL = 5, PULL = 6, DONE = 7;
    private int gesture;
    private float downX, downY, pinch, evFrom;
    private VelocityTracker tracker;
    private final Runnable lockFocus = () -> {
        if (gesture == PENDING) {
            gesture = DONE;
            focusAt(downX, downY, true);
        }
    };

    private void focusAt(float x, float y, boolean lock) {
        if (!target.contains(x, y) || overlay.isCovered()) {
            return;
        }
        evSteps = 0;
        showExposure();
        overlay.setExposure(0f);
        engine.setExposure(0);
        overlay.showFocus(x, y, lock);
        engine.focus((x - texture.getLeft()) / texture.getWidth(), (y - texture.getTop()) / texture.getHeight(), lock);
        removeCallbacks(unlockFocus);
        if (!lock) {
            postDelayed(unlockFocus, 6000);
        }
    }

    private final Runnable unlockFocus = engine::unfocus;

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                gesture = PENDING;
                downX = event.getX();
                downY = event.getY();
                evFrom = evSteps * lens.evStep;
                tracker = VelocityTracker.obtain();
                if (quick.isOpen() || popover.isOpen()) {
                    closeDrawers();
                    gesture = DONE;
                } else {
                    postDelayed(lockFocus, ViewConfiguration.getLongPressTimeout());
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (gesture == PENDING || gesture == DONE) {
                    removeCallbacks(lockFocus);
                    gesture = PINCH;
                    pinch = spread(event);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                onMove(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(lockFocus);
                onLift(event);
                gesture = NOTHING;
                if (tracker != null) {
                    tracker.recycle();
                    tracker = null;
                }
                break;
        }
        return true;
    }

    private static float spread(MotionEvent event) {
        return (float) Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
    }

    private void onMove(MotionEvent event) {
        final float dx = event.getX() - downX, dy = event.getY() - downY;
        if (gesture == PINCH) {
            if (event.getPointerCount() > 1) {
                final float now = spread(event);
                final float next = zoomBar.clamp(zoomBar.getZoom() * now / Math.max(1f, pinch));
                pinch = now;
                zoomBar.setZoom(next);
                engine.setZoom(next);
            }
            return;
        }
        final MotionEvent moved = MotionEvent.obtain(event);
        moved.offsetLocation(0, getTranslationY());
        tracker.addMovement(moved);
        moved.recycle();
        if (gesture == PENDING && Math.hypot(dx, dy) > AndroidUtilities.touchSlop) {
            removeCallbacks(lockFocus);
            if (Math.abs(dx) > Math.abs(dy)) {
                gesture = recording ? DONE : MODE;
            } else if (overlay.isFocusShown()) {
                gesture = EXPOSURE;
                removeCallbacks(unlockFocus);
            } else if (recording) {
                gesture = DONE;
            } else {
                gesture = dy < 0 ? PANEL : PULL;
            }
        }
        if (gesture == EXPOSURE && lens.evStep > 0) {
            final float ev = Math.max(-EV_REACH, Math.min(EV_REACH, evFrom - dy / CameraFinderOverlay.evTrack() * EV_REACH));
            final int steps = Math.max(lens.evRange.getLower(), Math.min(lens.evRange.getUpper(), Math.round(ev / lens.evStep)));
            overlay.setExposure(ev / EV_REACH);
            if (steps != evSteps) {
                if (steps / STEP_TICK != evSteps / STEP_TICK || steps == 0) {
                    CameraStyle.feel(HapticTier.MICRO_TICK);
                }
                evSteps = steps;
                showExposure();
                engine.setExposure(steps);
            }
        } else if (gesture == PULL) {
            setTranslationY(Math.max(0f, getTranslationY() + dy) * 0.92f);
        }
    }

    private void onLift(MotionEvent event) {
        final boolean cancelled = event.getActionMasked() == MotionEvent.ACTION_CANCEL;
        final float dx = event.getX() - downX, dy = event.getY() - downY;
        switch (gesture) {
            case PENDING:
                if (!cancelled) {
                    focusAt(downX, downY, false);
                }
                break;
            case MODE:
                if (!cancelled && Math.abs(dx) > dp(48) && host.canRecord() && host.canPhotograph()) {
                    CameraStyle.feel(HapticTier.MICRO_TICK);
                    strip.setMode(dx > 0 ? CameraModeStripView.MODE_VIDEO : CameraModeStripView.MODE_PHOTO, true);
                }
                break;
            case PANEL:
                if (!cancelled && dy < -dp(40)) {
                    CameraStyle.feel(HapticTier.SOFT_TAP);
                    openQuick(true);
                }
                break;
            case EXPOSURE:
                if (!overlay.isFocusLocked()) {
                    postDelayed(unlockFocus, 6000);
                }
                break;
            case PULL:
                tracker.computeCurrentVelocity(1000);
                if (!cancelled && (getTranslationY() > dp(110) || tracker.getYVelocity() > dp(900))) {
                    host.onClose();
                } else {
                    animate().translationY(0).setDuration(MotionTokens.SHEET.duration()).setInterpolator(MotionTokens.SHEET.interpolator()).start();
                }
                break;
        }
    }
}
