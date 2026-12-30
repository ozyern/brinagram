package org.telegram.ui.Brinagram.camera;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraConstrainedHighSpeedCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.MeteringRectangle;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Range;
import android.util.Size;
import android.view.Surface;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.VideoMode;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** One camera, one session. Every call comes from the interface thread and is carried out in order on the camera's own thread. */
@RequiresApi(28)
public final class CameraEngine {

    public static final int FLASH_OFF = 0, FLASH_AUTO = 1, FLASH_ON = 2, FLASH_TORCH = 3;
    public static final int FOCUS_IDLE = 0, FOCUS_SEARCHING = 1, FOCUS_DONE = 2, FOCUS_FAILED = 3;

    public interface Listener {
        void onPreview(int generation);
        void onFocus(int state);
        void onPhoto(int generation, byte[] jpeg);
        void onVideo(File file, long durationMs);
        void onFailed(int generation);
    }

    /** What a session is built for. Anything else changes on the running session. */
    public static final class Setup {
        public Lens lens;
        public boolean video;
        public VideoMode mode;
        public Size preview, photo;
        public boolean hevc;
        public int audioBitrate;
    }

    private static final long FAST_SHUTTER_NS = 4_000_000L, PRECAPTURE_MS = 1800, DRAIN_MS = 60, FOCUS_MS = 2500, SETTLE_MS = 1000, RETRY_MS = 250;
    private static final int MOST_RETRIES = 3;

    private static final int FINDER_SHORT = 1080;

    private final HandlerThread thread = new HandlerThread("camera-engine");
    private final Handler handler;
    private final Listener listener;

    private Setup setup;
    private int generation;
    private volatile int wanted;
    private CameraDevice device;
    private boolean opening;
    private CameraCaptureSession session;
    private CaptureRequest.Builder request;
    private SurfaceTexture texture;
    private Surface previewSurface;
    private ImageReader photos;
    private CameraRecorder recorder;
    private CameraRelay relay;
    private boolean recording, previewSeen, closed;
    private final ArrayList<Runnable> leftovers = new ArrayList<>();
    private int retries, openToken;
    private volatile Size finderBuffer;

    private float zoom = 1f;
    private int flash, ev;
    private boolean steady, hdr, fastShutter, locked;
    private MeteringRectangle[] metering;
    private int focusState, aeState, iso;
    private long exposureNs;
    private boolean photoPending;
    private Runnable afterPrecapture;
    private boolean precaptureSeen;

    public CameraEngine(Listener listener) {
        this.listener = listener;
        thread.start();
        handler = new Handler(thread.getLooper());
    }

    public int start(Setup next, SurfaceTexture into) {
        final int id = ++wanted;
        handler.post(() -> {
            if (id != wanted || closed) {
                return;
            }
            generation = id;
            retries = 0;
            texture = into;
            dropSession();
            final boolean sameDevice = device != null && setup != null && setup.lens.id.equals(next.lens.id);
            setup = next;
            metering = null;
            locked = false;
            if (sameDevice) {
                configure();
            } else {
                dropDevice();
                open();
            }
        });
        return id;
    }

    /** Lets go of the camera and keeps the thread, so that the next {@link #start} is quick. */
    public void stop(Runnable then) {
        ++wanted;
        final boolean posted = handler.post(() -> {
            dropSession();
            dropDevice();
            if (then != null) {
                AndroidUtilities.runOnUIThread(then);
            }
        });
        if (!posted && then != null) {
            then.run();
        }
    }

    public void release(Runnable then) {
        ++wanted;
        handler.post(() -> {
            closed = true;
            dropSession();
            dropDevice();
            for (Runnable leftover : new ArrayList<>(leftovers)) {
                leftover.run();
            }
            if (then != null) {
                AndroidUtilities.runOnUIThread(then);
            }
            thread.quitSafely();
        });
    }

    @SuppressLint("MissingPermission")
    private void open() {
        if (opening) {
            return;
        }
        opening = true;
        final int id = generation, token = ++openToken;
        try {
            final CameraManager manager = (CameraManager) ApplicationLoader.applicationContext.getSystemService(Context.CAMERA_SERVICE);
            manager.openCamera(setup.lens.id, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice camera) {
                    opening = false;
                    if (closed || wanted != generation) {
                        camera.close();
                        if (!closed && generation != id) {
                            open();
                        }
                        return;
                    }
                    if (!camera.getId().equals(setup.lens.id)) {
                        camera.close();
                        open();
                        return;
                    }
                    device = camera;
                    configure();
                }

                @Override
                public void onDisconnected(@NonNull CameraDevice camera) {
                    lost(camera);
                }

                @Override
                public void onError(@NonNull CameraDevice camera, int error) {
                    FileLog.e("camera error " + error);
                    lost(camera);
                }

                private void lost(CameraDevice camera) {
                    camera.close();
                    if (token != openToken) {
                        return;
                    }
                    opening = false;
                    if (device == camera || device == null) {
                        dropSession();
                        device = null;
                        retryOrFail();
                    }
                }
            }, handler);
        } catch (Exception e) {
            opening = false;
            FileLog.e(e);
            retryOrFail();
        }
    }

    private void fail() {
        final int id = generation;
        AndroidUtilities.runOnUIThread(() -> listener.onFailed(id));
    }

    private void dropDevice() {
        if (device != null) {
            ++openToken;
            device.close();
            device = null;
        }
    }

    /** A finder that changes its shape gives its buffers the size of the view, which is not one that the camera offers. */
    public void keepFinderSize(SurfaceTexture surface) {
        final Size size = finderBuffer;
        if (size != null) {
            surface.setDefaultBufferSize(size.getWidth(), size.getHeight());
        }
    }

    private void letGoLater(Runnable release) {
        final Runnable once = new Runnable() {
            @Override
            public void run() {
                if (leftovers.remove(this)) {
                    release.run();
                }
            }
        };
        leftovers.add(once);
        handler.postDelayed(once, SETTLE_MS);
    }

    /** The camera service now and then drops a session or a device on a quick change, and takes it back a moment later. */
    private void retryOrFail() {
        if (closed || retries >= MOST_RETRIES || wanted != generation) {
            fail();
            return;
        }
        ++retries;
        final int id = generation;
        dropSession();
        dropDevice();
        handler.postDelayed(() -> {
            if (!closed && id == wanted && device == null) {
                open();
            }
        }, RETRY_MS * retries);
    }

    private void dropSession() {
        if (recording) {
            try {
                session.stopRepeating();
            } catch (Exception e) {
                FileLog.e(e);
            }
            if (relay != null) {
                relay.setEncoder(null);
            }
            finishVideo();
        } else if (recorder != null) {
            recorder.release();
            recorder = null;
        }
        afterPrecapture = null;
        photoPending = false;
        if (session != null) {
            session.close();
            session = null;
        }
        if (relay != null) {
            relay.release();
            letGoLater(relay::releaseInput);
            relay = null;
        }
        if (photos != null) {
            photos.setOnImageAvailableListener(null, null);
            letGoLater(photos::close);
            photos = null;
        }
        if (previewSurface != null) {
            previewSurface.release();
            previewSurface = null;
        }
        request = null;
    }

    private void configure() {
        try {
            previewSeen = false;
            final boolean relayed = setup.video;
            final boolean turned = relayed && setup.lens.sensorOrientation % 180 != 0;
            final int finderWidth = turned ? FINDER_SHORT : setup.preview.getWidth(), finderHeight = turned ? FINDER_SHORT * setup.preview.getWidth() / setup.preview.getHeight() : setup.preview.getHeight();
            finderBuffer = new Size(finderWidth, finderHeight);
            texture.setDefaultBufferSize(finderWidth, finderHeight);
            previewSurface = new Surface(texture);
            final List<Surface> outputs = new ArrayList<>();
            if (relayed) {
                final int id = generation;
                relay = new CameraRelay(handler, previewSurface, finderWidth, finderHeight, setup.mode.capture, setup.mode.width, setup.mode.height, setup.mode.captureFps, setup.mode.fps, () -> {
                    if (recorder != null) {
                        recorder.onFed();
                    }
                });
                recorder = new CameraRecorder(setup.mode, setup.hevc, setup.audioBitrate, surface -> handler.post(() -> {
                    if (id == generation && relay != null && (recorder != null || surface == null)) {
                        relay.setEncoder(surface);
                    }
                }));
            }
            outputs.add(relayed ? relay.input : previewSurface);
            if (!setup.video || !setup.mode.fast) {
                photos = ImageReader.newInstance(setup.photo.getWidth(), setup.photo.getHeight(), ImageFormat.JPEG, 2);
                photos.setOnImageAvailableListener(this::onImage, handler);
                outputs.add(photos.getSurface());
            }
            request = device.createCaptureRequest(setup.video ? CameraDevice.TEMPLATE_RECORD : CameraDevice.TEMPLATE_PREVIEW);
            request.addTarget(outputs.get(0));
            fill(request);
            createSession(outputs);
        } catch (Exception e) {
            FileLog.e(e);
            retryOrFail();
        }
    }

    private void createSession(List<Surface> outputs) throws Exception {
        final int id = generation;
        final List<OutputConfiguration> list = new ArrayList<>();
        for (Surface surface : outputs) {
            list.add(new OutputConfiguration(surface));
        }
        final boolean fast = setup.video && setup.mode.fast;
        final SessionConfiguration configuration = new SessionConfiguration(fast ? SessionConfiguration.SESSION_HIGH_SPEED : SessionConfiguration.SESSION_REGULAR, list, handler::post, new CameraCaptureSession.StateCallback() {
            @Override
            public void onConfigured(@NonNull CameraCaptureSession configured) {
                if (id != generation || device == null || request == null) {
                    return;
                }
                session = configured;
                results = new Results(id);
                repeat();
            }

            @Override
            public void onConfigureFailed(@NonNull CameraCaptureSession failed) {
                if (id != generation) {
                    return;
                }
                if (setup.video && photos != null) {
                    photos.close();
                    photos = null;
                    outputs.remove(outputs.size() - 1);
                    try {
                        createSession(outputs);
                        return;
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                }
                retryOrFail();
            }
        });
        configuration.setSessionParameters(request.build());
        device.createCaptureSession(configuration);
    }

    private void repeat() {
        if (session == null || request == null) {
            return;
        }
        try {
            if (session instanceof CameraConstrainedHighSpeedCaptureSession) {
                session.setRepeatingBurst(((CameraConstrainedHighSpeedCaptureSession) session).createHighSpeedRequestList(request.build()), results, handler);
            } else {
                session.setRepeatingRequest(request.build(), results, handler);
            }
        } catch (Exception e) {
            FileLog.e(e);
            if (!previewSeen) {
                retryOrFail();
            }
        }
    }

    private void refresh() {
        if (request != null) {
            fill(request);
            repeat();
        }
    }

    private void fill(CaptureRequest.Builder b) {
        final Lens lens = setup.lens;
        final boolean fast = setup.video && setup.mode.fast;
        b.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO);
        b.set(CaptureRequest.CONTROL_AWB_MODE, CameraMetadata.CONTROL_AWB_MODE_AUTO);
        final int fps = setup.video ? setup.mode.captureFps : 30;
        b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fast ? new Range<>(fps, fps) : lens.fpsRange(fps, setup.video));
        b.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON);
        b.set(CaptureRequest.FLASH_MODE, lens.flash && flash == FLASH_TORCH ? CameraMetadata.FLASH_MODE_TORCH : CameraMetadata.FLASH_MODE_OFF);
        if (lens.flash && !setup.video && (flash == FLASH_AUTO || flash == FLASH_ON)) {
            b.set(CaptureRequest.CONTROL_AE_MODE, flash == FLASH_ON ? CameraMetadata.CONTROL_AE_MODE_ON_ALWAYS_FLASH : CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH);
        }
        b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, ev);
        b.set(CaptureRequest.CONTROL_AE_LOCK, locked);
        if (metering != null && !lens.fixedFocus) {
            b.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO);
            b.set(CaptureRequest.CONTROL_AF_REGIONS, metering);
        } else {
            final int mode = setup.video ? CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO : CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE;
            b.set(CaptureRequest.CONTROL_AF_MODE, CameraCapabilityProvider.has(lens.afModes, mode) ? mode : CameraMetadata.CONTROL_AF_MODE_OFF);
            b.set(CaptureRequest.CONTROL_AF_REGIONS, null);
        }
        b.set(CaptureRequest.CONTROL_AE_REGIONS, metering);
        b.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE);
        final boolean hold = setup.video && steady && !fast && lens.steady();
        b.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, hold ? CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON : CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
        if (lens.ois) {
            b.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON);
        }
        if (lens.zoomRatio && Build.VERSION.SDK_INT >= 30) {
            b.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
        } else {
            b.set(CaptureRequest.SCALER_CROP_REGION, crop(lens, zoom));
        }
    }

    private static Rect crop(Lens lens, float zoom) {
        final int w = Math.round(lens.array.width() / zoom), h = Math.round(lens.array.height() / zoom);
        final int x = (lens.array.width() - w) / 2, y = (lens.array.height() - h) / 2;
        return new Rect(x, y, x + w, y + h);
    }

    private CameraCaptureSession.CaptureCallback results;

    /** Results are told apart by generation: a high speed session delivers them under the name of an inner session, never its own. */
    private final class Results extends CameraCaptureSession.CaptureCallback {

        private final int id;

        Results(int id) {
            this.id = id;
        }

        @Override
        public void onCaptureCompleted(@NonNull CameraCaptureSession from, @NonNull CaptureRequest done, @NonNull TotalCaptureResult result) {
            if (id != generation || session == null) {
                return;
            }
            if (!previewSeen) {
                previewSeen = true;
                retries = 0;
                AndroidUtilities.runOnUIThread(() -> listener.onPreview(id));
            }
            final Integer sensitivity = result.get(CaptureResult.SENSOR_SENSITIVITY);
            final Long exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME);
            if (sensitivity != null && exposure != null) {
                iso = sensitivity;
                exposureNs = exposure;
            }
            final Integer ae = result.get(CaptureResult.CONTROL_AE_STATE);
            if (ae != null) {
                aeState = ae;
                if (afterPrecapture != null) {
                    if (ae == CameraMetadata.CONTROL_AE_STATE_PRECAPTURE) {
                        precaptureSeen = true;
                    } else if (precaptureSeen && ae != CameraMetadata.CONTROL_AE_STATE_SEARCHING) {
                        runAfterPrecapture();
                    }
                }
            }
            final Integer af = result.get(CaptureResult.CONTROL_AF_STATE);
            if (af != null && metering != null && focusState == FOCUS_SEARCHING) {
                if (af == CameraMetadata.CONTROL_AF_STATE_FOCUSED_LOCKED) {
                    setFocus(FOCUS_DONE);
                } else if (af == CameraMetadata.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED) {
                    setFocus(FOCUS_FAILED);
                }
            }
        }
    }

    private void setFocus(int state) {
        if (focusState != state) {
            focusState = state;
            AndroidUtilities.runOnUIThread(() -> listener.onFocus(state));
        }
    }

    public void setZoom(float ratio) {
        handler.post(() -> {
            if (zoom != ratio) {
                zoom = ratio;
                handler.removeCallbacks(refreshSoon);
                handler.post(refreshSoon);
            }
        });
    }

    private final Runnable refreshSoon = this::refresh;

    /** Steps of {@link Lens#evStep}. */
    public void setExposure(int steps) {
        handler.post(() -> {
            if (ev != steps) {
                ev = steps;
                handler.removeCallbacks(refreshSoon);
                handler.post(refreshSoon);
            }
        });
    }

    public void setOptions(int flash, boolean steady, boolean hdr, boolean fastShutter) {
        handler.post(() -> {
            this.flash = flash;
            this.steady = steady;
            this.hdr = hdr;
            this.fastShutter = fastShutter;
            refresh();
        });
    }

    /** @param x and {@param y} from 0 to 1 over the upright picture as it is seen, before any crop by the finder. */
    public void focus(float x, float y, boolean lock) {
        handler.post(() -> {
            if (session == null || request == null) {
                return;
            }
            final Lens lens = setup.lens;
            float u = lens.front ? 1f - x : x, v = y, sx, sy;
            switch (lens.sensorOrientation) {
                case 90: sx = v; sy = 1f - u; break;
                case 180: sx = 1f - u; sy = 1f - v; break;
                case 270: sx = 1f - v; sy = u; break;
                default: sx = u; sy = v;
            }
            final float array = lens.array.width() / (float) lens.array.height(), stream = setup.preview.getWidth() / (float) setup.preview.getHeight();
            if (stream > array) {
                sy = 0.5f + (sy - 0.5f) * array / stream;
            } else {
                sx = 0.5f + (sx - 0.5f) * stream / array;
            }
            if (!lens.zoomRatio) {
                sx = 0.5f + (sx - 0.5f) / zoom;
                sy = 0.5f + (sy - 0.5f) / zoom;
            }
            final int side = Math.round(Math.min(lens.array.width(), lens.array.height()) * 0.14f);
            final int left = clamp(Math.round(sx * lens.array.width()) - side / 2, lens.array.width() - side);
            final int top = clamp(Math.round(sy * lens.array.height()) - side / 2, lens.array.height() - side);
            metering = new MeteringRectangle[] {new MeteringRectangle(left, top, side, side, MeteringRectangle.METERING_WEIGHT_MAX - 1)};
            locked = false;
            focusState = FOCUS_IDLE;
            setFocus(FOCUS_SEARCHING);
            fill(request);
            repeat();
            if (lens.fixedFocus || session instanceof CameraConstrainedHighSpeedCaptureSession) {
                setFocus(FOCUS_DONE);
            } else {
                request.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START);
                try {
                    session.capture(request.build(), results, handler);
                } catch (Exception e) {
                    FileLog.e(e);
                }
                request.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE);
            }
            handler.removeCallbacks(giveUpFocus);
            handler.removeCallbacks(lockExposure);
            handler.postDelayed(giveUpFocus, FOCUS_MS);
            if (lock) {
                handler.postDelayed(lockExposure, 700);
            }
        });
    }

    private final Runnable giveUpFocus = () -> {
        if (focusState == FOCUS_SEARCHING) {
            setFocus(FOCUS_FAILED);
        }
    };

    private final Runnable lockExposure = () -> {
        locked = true;
        refresh();
    };

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }

    public void unfocus() {
        handler.post(() -> {
            handler.removeCallbacks(lockExposure);
            if (metering != null || locked) {
                metering = null;
                locked = false;
                focusState = FOCUS_IDLE;
                refresh();
            }
        });
    }

    /** @param rotation how far the phone is turned from upright, in degrees clockwise */
    public void takePhoto(int rotation) {
        final int id = wanted;
        handler.post(() -> {
            if (session == null || photos == null || photoPending) {
                photoMissed(id);
                return;
            }
            photoPending = true;
            final boolean dark = aeState == CameraMetadata.CONTROL_AE_STATE_FLASH_REQUIRED;
            if (!setup.video && setup.lens.flash && (flash == FLASH_ON || flash == FLASH_AUTO && dark)) {
                afterPrecapture = () -> shoot(rotation, true);
                precaptureSeen = false;
                try {
                    request.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CameraMetadata.CONTROL_AE_PRECAPTURE_TRIGGER_START);
                    session.capture(request.build(), results, handler);
                    request.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CameraMetadata.CONTROL_AE_PRECAPTURE_TRIGGER_IDLE);
                } catch (Exception e) {
                    FileLog.e(e);
                }
                handler.postDelayed(precaptureLate, PRECAPTURE_MS);
            } else {
                shoot(rotation, false);
            }
        });
    }

    private void photoMissed(int id) {
        AndroidUtilities.runOnUIThread(() -> listener.onPhoto(id, null));
    }

    private void runAfterPrecapture() {
        handler.removeCallbacks(precaptureLate);
        final Runnable next = afterPrecapture;
        afterPrecapture = null;
        if (next != null) {
            next.run();
        }
    }

    private final Runnable precaptureLate = this::runAfterPrecapture;

    private void shoot(int rotation, boolean withFlash) {
        final int id = generation;
        try {
            final CaptureRequest.Builder b = device.createCaptureRequest(setup.video ? CameraDevice.TEMPLATE_VIDEO_SNAPSHOT : CameraDevice.TEMPLATE_STILL_CAPTURE);
            fill(b);
            b.addTarget(photos.getSurface());
            if (recording) {
                b.addTarget(relay.input);
            }
            b.set(CaptureRequest.JPEG_ORIENTATION, jpegOrientation(setup.lens, rotation));
            b.set(CaptureRequest.JPEG_QUALITY, (byte) 95);
            if (!setup.video && !withFlash) {
                if (fastShutter && setup.lens.manual && exposureNs > FAST_SHUTTER_NS && setup.lens.isoRange != null) {
                    b.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF);
                    b.set(CaptureRequest.SENSOR_EXPOSURE_TIME, FAST_SHUTTER_NS);
                    b.set(CaptureRequest.SENSOR_SENSITIVITY, (int) Math.min(setup.lens.isoRange.getUpper(), (long) iso * exposureNs / FAST_SHUTTER_NS));
                } else if (hdr && setup.lens.hdrScene) {
                    b.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_USE_SCENE_MODE);
                    b.set(CaptureRequest.CONTROL_SCENE_MODE, CameraMetadata.CONTROL_SCENE_MODE_HDR);
                }
            }
            session.capture(b.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureFailed(@NonNull CameraCaptureSession from, @NonNull CaptureRequest done, @NonNull android.hardware.camera2.CaptureFailure failure) {
                    photoPending = false;
                    photoMissed(id);
                }
            }, handler);
        } catch (Exception e) {
            FileLog.e(e);
            photoPending = false;
            photoMissed(id);
        }
    }

    public static int jpegOrientation(Lens lens, int rotation) {
        return (lens.front ? lens.sensorOrientation - rotation + 360 : lens.sensorOrientation + rotation) % 360;
    }

    private void onImage(ImageReader reader) {
        byte[] bytes = null;
        try (Image image = reader.acquireNextImage()) {
            if (image != null) {
                final ByteBuffer data = image.getPlanes()[0].getBuffer();
                bytes = new byte[data.remaining()];
                data.get(bytes);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        photoPending = false;
        final byte[] jpeg = bytes;
        final int id = generation;
        AndroidUtilities.runOnUIThread(() -> listener.onPhoto(id, jpeg));
    }

    public void startVideo(File file, int rotation, boolean sound) {
        handler.post(() -> {
            if (session == null || recorder == null || recording) {
                AndroidUtilities.runOnUIThread(() -> listener.onVideo(null, 0));
                return;
            }
            try {
                recorder.start(file, jpegOrientation(setup.lens, rotation), sound);
                recording = true;
            } catch (Exception e) {
                FileLog.e(e);
                recording = false;
                AndroidUtilities.runOnUIThread(() -> listener.onVideo(null, 0));
            }
        });
    }

    public void pauseVideo(boolean pause) {
        handler.post(() -> {
            if (recording) {
                if (pause) {
                    recorder.pause();
                } else {
                    recorder.resume();
                }
            }
        });
    }

    public void stopVideo() {
        handler.post(() -> {
            if (!recording) {
                return;
            }
            relay.setEncoder(null);
            handler.postDelayed(finishVideo, DRAIN_MS);
        });
    }

    private final Runnable finishVideo = () -> {
        if (recording) {
            finishVideo();
        }
    };

    private void finishVideo() {
        handler.removeCallbacks(finishVideo);
        recording = false;
        final CameraRecorder ending = recorder;
        recorder = null;
        ending.stop((file, duration) -> AndroidUtilities.runOnUIThread(() -> listener.onVideo(file, duration)));
    }
}
