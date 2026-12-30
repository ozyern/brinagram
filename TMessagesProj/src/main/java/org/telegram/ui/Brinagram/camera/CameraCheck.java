package org.telegram.ui.Brinagram.camera;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.util.Log;
import android.util.Size;
import android.view.TextureView;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.Lens;
import org.telegram.ui.Brinagram.camera.CameraCapabilityProvider.VideoMode;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Records two seconds in every offered mode, reads the files back and deletes them. */
@RequiresApi(28)
public final class CameraCheck implements CameraEngine.Listener, TextureView.SurfaceTextureListener {

    private static final String TAG = "CameraCheck";
    private static final long CLIP_MS = 2000, LATE_MS = 6000;

    private final List<CameraEngine.Setup> queue = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private final TextureView view;
    private final CameraEngine engine = new CameraEngine(this);
    private final Utilities.Callback<String> done;
    private CameraEngine.Setup now;
    private int session;
    private final Runnable late = () -> next("no answer");

    private CameraCheck(ViewGroup place, Utilities.Callback<String> done) {
        this.done = done;
        for (int i = 0; i < 2; i++) {
            final Lens lens = CameraCapabilityProvider.lens(i == 1);
            if (lens == null) {
                continue;
            }
            Log.i(TAG, (lens.front ? "front" : "back") + " zoom " + lens.minZoom + "-" + lens.maxZoom + " flash " + lens.flash + " ois " + lens.ois + " steady " + lens.steady() + " hdr scene " + lens.hdrScene + " manual " + lens.manual);
            for (float aspect : new float[] {4f / 3f, 16f / 9f, 1f, 2412f / 1080f}) {
                final CameraEngine.Setup photo = new CameraEngine.Setup();
                photo.lens = lens;
                photo.preview = lens.previewSize(aspect);
                photo.photo = lens.photoSize(aspect, 0);
                queue.add(photo);
            }
            for (int codec = 0; codec < 2; codec++) {
                for (VideoMode mode : lens.videoModes) {
                    final CameraEngine.Setup video = new CameraEngine.Setup();
                    video.lens = lens;
                    video.video = true;
                    video.mode = mode;
                    video.hevc = codec == 1;
                    video.audioBitrate = 128_000;
                    video.preview = mode.fast ? new Size(mode.width, mode.height) : lens.previewSize(16f / 9f);
                    video.photo = CameraCapabilityProvider.closest(lens.jpeg, 16f / 9f, mode.width * mode.height, Integer.MAX_VALUE);
                    queue.add(video);
                }
            }
        }
        view = new TextureView(place.getContext());
        view.setSurfaceTextureListener(this);
        place.addView(view, AndroidUtilities.dp(90), AndroidUtilities.dp(160));
    }

    public static void run(ViewGroup place, Utilities.Callback<String> done) {
        new CameraCheck(place, done);
    }

    private void next(String result) {
        AndroidUtilities.cancelRunOnUIThread(late);
        if (now != null) {
            final String name = (now.lens.front ? "front " : "back ") + (now.video ? now.mode.width + "x" + now.mode.height + "@" + now.mode.fps + (now.hevc ? " hevc" : " avc") : "photo " + now.photo);
            Log.i(TAG, name + " -> " + result);
            report.append(name).append(": ").append(result).append('\n');
        }
        if (queue.isEmpty()) {
            now = null;
            Log.i(TAG, "finished");
            engine.release(null);
            ((ViewGroup) view.getParent()).removeView(view);
            done.run(report.toString());
            return;
        }
        now = queue.remove(0);
        AndroidUtilities.runOnUIThread(late, LATE_MS);
        session = engine.start(now, view.getSurfaceTexture());
    }

    @Override
    public void onPreview(int id) {
        if (id != session || now == null) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (now == null || id != session) {
                return;
            }
            if (now.video) {
                final boolean sound = view.getContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
                engine.startVideo(AndroidUtilities.generateVideoPath(true), 0, sound);
                AndroidUtilities.runOnUIThread(engine::stopVideo, CLIP_MS);
            } else {
                engine.takePhoto(0);
            }
        }, 500);
    }

    @Override
    public void onFocus(int state) {}

    @Override
    public void onPhoto(int id, byte[] jpeg) {
        if (jpeg == null) {
            next("no photo");
            return;
        }
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        next(options.outWidth + "x" + options.outHeight + ", " + jpeg.length / 1024 + " KB");
    }

    @Override
    public void onVideo(File file, long durationMs) {
        if (file == null) {
            next("no file");
            return;
        }
        String result;
        final MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(file.getAbsolutePath());
            final StringBuilder text = new StringBuilder();
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                final MediaFormat format = extractor.getTrackFormat(i);
                final String type = format.getString(MediaFormat.KEY_MIME);
                extractor.selectTrack(i);
                int count = 0;
                long first = -1, last = 0;
                while (extractor.getSampleTime() >= 0) {
                    last = extractor.getSampleTime();
                    first = first < 0 ? last : Math.min(first, last);
                    count++;
                    extractor.advance();
                }
                extractor.unselectTrack(i);
                extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                if (type.startsWith("video/")) {
                    text.append(String.format(Locale.US, "%s %dx%d %.1f fps, %d frames, %d ms", type.substring(6), format.getInteger(MediaFormat.KEY_WIDTH), format.getInteger(MediaFormat.KEY_HEIGHT), (count - 1) * 1e6 / Math.max(1, last - first), count, last / 1000));
                } else {
                    text.append(", sound ").append((last - first) / 1000).append(" ms");
                }
            }
            result = text + ", " + file.length() / 1024 + " KB";
        } catch (Exception e) {
            FileLog.e(e);
            result = "unreadable";
        } finally {
            extractor.release();
        }
        file.delete();
        next(result);
    }

    @Override
    public void onFailed(int id) {
        if (id == session) {
            next("refused");
        }
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int width, int height) {
        next(null);
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {}

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
        queue.clear();
        AndroidUtilities.cancelRunOnUIThread(late);
        engine.release(null);
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {}
}
