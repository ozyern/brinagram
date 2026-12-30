package org.telegram.ui.Brinagram.camera;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.Range;
import android.util.Size;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.List;

/** What the cameras of this phone can really do. Nothing is offered that is not listed here. */
public final class CameraCapabilityProvider {

    public static final int RATIO_4_3 = 0, RATIO_16_9 = 1, RATIO_1_1 = 2, RATIO_FULL = 3;
    private static final int[][] VIDEO_SIZES = {{1280, 720}, {1920, 1080}, {3840, 2160}};
    private static final int FASTEST_CAPTURE = 120;
    /** Smaller bursts can reach an app at a quarter of the rate they were asked for, so those are taken from this size and scaled down. */
    private static final Size STEADY_BURST = new Size(1920, 1080);

    public static final class VideoMode {
        public final int width, height, fps, captureFps;
        /** Frames come through a constrained high speed session, which has no room for still photos. */
        public final boolean fast;
        final Size capture;

        VideoMode(int width, int height, int fps, int captureFps, boolean fast) {
            this(width, height, fps, captureFps, fast, new Size(width, height));
        }

        VideoMode(int width, int height, int fps, int captureFps, boolean fast, Size capture) {
            this.capture = capture;
            this.width = width;
            this.height = height;
            this.fps = fps;
            this.captureFps = captureFps;
            this.fast = fast;
        }

        public String sizeLabel() {
            return sizeLabel(height);
        }

        public static String sizeLabel(int height) {
            return height == 2160 ? "4K" : height + "p";
        }

        public String label() {
            return sizeLabel() + " · " + fps;
        }

        public int bitrate(boolean hevc) {
            final double base = height >= 2160 ? 42e6 : height >= 1080 ? 14e6 : 7e6;
            return (int) (base * (fps > 30 ? 1.5 : 1) * (hevc ? 0.65 : 1));
        }
    }

    public static final class Lens {
        public final String id;
        public final boolean front, flash, hdrScene, fixedFocus, ois, manual;
        public final int sensorOrientation;
        public final Rect array;
        public final float minZoom, maxZoom;
        public final int[] steadyModes, afModes;
        public final Range<Integer> evRange, isoRange;
        public final float evStep;
        public final Range<Integer>[] fpsRanges;
        public final Size[] jpeg, texture;
        public final List<VideoMode> videoModes = new ArrayList<>();
        public final boolean zoomRatio;

        Lens(String id, CameraCharacteristics c) {
            this.id = id;
            front = value(c, CameraCharacteristics.LENS_FACING, CameraMetadata.LENS_FACING_BACK) == CameraMetadata.LENS_FACING_FRONT;
            flash = Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
            sensorOrientation = value(c, CameraCharacteristics.SENSOR_ORIENTATION, 90);
            array = c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
            final Range<Float> zoom = Build.VERSION.SDK_INT >= 30 ? c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) : null;
            zoomRatio = zoom != null;
            minZoom = zoom != null ? zoom.getLower() : 1f;
            final Float digital = c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
            maxZoom = Math.min(10f, zoom != null ? zoom.getUpper() : digital == null ? 1f : digital);
            steadyModes = list(c.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES));
            afModes = list(c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES));
            ois = has(list(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)), CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON);
            fixedFocus = !has(afModes, CameraMetadata.CONTROL_AF_MODE_AUTO);
            hdrScene = has(list(c.get(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES)), CameraMetadata.CONTROL_SCENE_MODE_HDR);
            manual = has(list(c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)), CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR);
            evRange = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
            evStep = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP) == null ? 0f : c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP).floatValue();
            isoRange = c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
            fpsRanges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
            final StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            jpeg = map.getOutputSizes(ImageFormat.JPEG);
            texture = map.getOutputSizes(SurfaceTexture.class);
            final Size[] recorder = map.getOutputSizes(MediaRecorder.class);
            for (int[] size : VIDEO_SIZES) {
                addVideoModes(map, recorder, new Size(size[0], size[1]));
            }
        }

        private void addVideoModes(StreamConfigurationMap map, Size[] recorder, Size size) {
            boolean listed = false;
            for (Size s : recorder) {
                listed |= s.equals(size);
            }
            if (!listed) {
                return;
            }
            final long frame = map.getOutputMinFrameDuration(MediaRecorder.class, size);
            if (encodes(size, 30)) {
                videoModes.add(new VideoMode(size.getWidth(), size.getHeight(), 30, 30, false));
            }
            if (encodes(size, 60)) {
                if (reaches(60) && frame <= 16_700_000L) {
                    videoModes.add(new VideoMode(size.getWidth(), size.getHeight(), 60, 60, false));
                } else if (size.getHeight() < STEADY_BURST.getHeight() && bursts(map, STEADY_BURST)) {
                    videoModes.add(new VideoMode(size.getWidth(), size.getHeight(), 60, FASTEST_CAPTURE, true, STEADY_BURST));
                } else if (bursts(map, size)) {
                    videoModes.add(new VideoMode(size.getWidth(), size.getHeight(), 60, FASTEST_CAPTURE, true));
                }
            }
        }

        private static boolean bursts(StreamConfigurationMap map, Size size) {
            try {
                for (Range<Integer> range : map.getHighSpeedVideoFpsRangesFor(size)) {
                    if (range.getLower() == FASTEST_CAPTURE && range.getUpper() == FASTEST_CAPTURE) {
                        return true;
                    }
                }
            } catch (IllegalArgumentException ignore) {
            }
            return false;
        }

        private boolean reaches(int fps) {
            for (Range<Integer> range : fpsRanges) {
                if (range.getUpper() >= fps) {
                    return true;
                }
            }
            return false;
        }

        public boolean steady() {
            return has(steadyModes, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON);
        }

        /** The brightest range for a dark room that still reaches {@code fps}. */
        public Range<Integer> fpsRange(int fps, boolean fixed) {
            Range<Integer> best = null;
            for (Range<Integer> range : fpsRanges) {
                if (range.getUpper() != fps) {
                    continue;
                }
                if (best == null || (fixed ? range.getLower() > best.getLower() : Math.abs(range.getLower() - 15) < Math.abs(best.getLower() - 15))) {
                    best = range;
                }
            }
            return best == null ? fpsRanges[fpsRanges.length - 1] : best;
        }

        public VideoMode videoMode(int height, int fps) {
            VideoMode best = null;
            int least = Integer.MAX_VALUE;
            for (VideoMode mode : videoModes) {
                final int off = Math.abs(mode.height - height) * 1000 + Math.abs(mode.fps - fps);
                if (off < least) {
                    least = off;
                    best = mode;
                }
            }
            return best;
        }

        public Size photoSize(float aspect, int rank) {
            final int budget = rank == 0 ? Integer.MAX_VALUE : rank == 1 ? 8_400_000 : 3_300_000;
            return closest(jpeg, aspect, budget, Integer.MAX_VALUE);
        }

        public Size previewSize(float aspect) {
            return closest(texture, aspect, 2_800_000, 2400);
        }
    }

    private static final Lens[] lenses = new Lens[2];
    private static boolean loaded;

    private CameraCapabilityProvider() {}

    public static synchronized Lens lens(boolean front) {
        load();
        return lenses[front ? 1 : 0];
    }

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= 28 && (lens(false) != null || lens(true) != null);
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            final CameraManager manager = (CameraManager) ApplicationLoader.applicationContext.getSystemService(Context.CAMERA_SERVICE);
            for (String id : manager.getCameraIdList()) {
                final CameraCharacteristics c = manager.getCameraCharacteristics(id);
                final int level = value(c, CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL, CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY);
                final int facing = value(c, CameraCharacteristics.LENS_FACING, -1);
                final int slot = facing == CameraMetadata.LENS_FACING_FRONT ? 1 : facing == CameraMetadata.LENS_FACING_BACK ? 0 : -1;
                if (slot >= 0 && lenses[slot] == null && level != CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY) {
                    lenses[slot] = new Lens(id, c);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    static Size closest(Size[] sizes, float aspect, int budget, int longest) {
        Size best = null;
        float least = Float.MAX_VALUE;
        for (Size s : sizes) {
            final long area = (long) s.getWidth() * s.getHeight();
            if (area > budget || s.getWidth() > longest) {
                continue;
            }
            final float off = Math.abs(s.getWidth() / (float) s.getHeight() - aspect);
            final boolean same = Math.abs(off - least) < 0.02f;
            if (best == null || !same && off < least || same && area > (long) best.getWidth() * best.getHeight()) {
                least = off;
                best = s;
            }
        }
        return best;
    }

    static boolean encodes(Size size, int fps) {
        for (String type : new String[] {MediaFormat.MIMETYPE_VIDEO_AVC, MediaFormat.MIMETYPE_VIDEO_HEVC}) {
            if (encodes(type, size.getWidth(), size.getHeight(), fps)) {
                return true;
            }
        }
        return false;
    }

    static boolean encodes(String type, int width, int height, int fps) {
        for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
            if (!info.isEncoder()) {
                continue;
            }
            for (String t : info.getSupportedTypes()) {
                if (t.equalsIgnoreCase(type) && info.getCapabilitiesForType(t).getVideoCapabilities().areSizeAndRateSupported(width, height, fps)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Null when the phone has none that keeps up with this size and rate. */
    static String softwareEncoder(String type, int width, int height, int fps) {
        if (Build.VERSION.SDK_INT < 29) {
            return null;
        }
        for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
            if (info.isEncoder() && info.isSoftwareOnly()) {
                for (String t : info.getSupportedTypes()) {
                    if (t.equalsIgnoreCase(type) && info.getCapabilitiesForType(t).getVideoCapabilities().areSizeAndRateSupported(width, height, fps)) {
                        return info.getName();
                    }
                }
            }
        }
        return null;
    }

    static boolean has(int[] values, int wanted) {
        for (int v : values) {
            if (v == wanted) {
                return true;
            }
        }
        return false;
    }

    private static int[] list(int[] values) {
        return values == null ? new int[0] : values;
    }

    private static int value(CameraCharacteristics c, CameraCharacteristics.Key<Integer> key, int other) {
        final Integer v = c.get(key);
        return v == null ? other : v;
    }
}
