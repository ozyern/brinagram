package org.telegram.ui.Components.glass;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

import java.util.Arrays;

/** The constructor does the slow work and belongs off the main thread; {@link #draw} does not allocate. */
@RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
final class LensFilmRenderer {

    static final int MARK_SIZE = Math.round(1400f * LensFilm.SLOT_H);

    private static final String CHARSET = " .'`,:;-_~^\"=+*<>!|/\\()[]{}#%@&$";
    private static final int GLYPH_W = 48, GLYPH_H = 80;
    private static final float[][] CIRCLES = {{0.3f, 0.22f}, {0.7f, 0.16f}, {0.3f, 0.52f}, {0.7f, 0.46f}, {0.3f, 0.82f}, {0.7f, 0.76f}};
    private static final float CIRCLE_RADIUS = 0.2f;
    private static final float ROWS = 90f, MARGIN = 0.8f, CONTRAST = 1.6f;

    private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.brina_lens_film));
    private final Paint paint = new Paint();
    private final LensFilm film = new LensFilm();

    private final float[][] shapes = new float[CHARSET.length()][6];
    private final float[] markRect = new float[4];
    private Bitmap small;
    private int[] smallPixels;

    private float builtWidth, builtHeight;

    LensFilmRenderer(@NonNull Bitmap mark, int width, int height) {
        shader.setInputShader("atlas", clamp(buildAtlas()));
        shader.setFloatUniform("glyphPx", GLYPH_W, GLYPH_H);
        placeMark(mark);
        shader.setInputShader("markTex", clamp(mark));
        shader.setFloatUniform("markRect", markRect[0], markRect[1], markRect[2], markRect[3]);
        shader.setFloatUniform("markSize", mark.getWidth(), mark.getHeight());

        shader.setFloatUniform("ink", 0.93f, 0.947f, 1f);
        shader.setFloatUniform("floorCol", 0.0012f, 0.0014f, 0.002f);
        shader.setFloatUniform("depth", 1f);
        shader.setFloatUniform("ior", 1.47f);
        shader.setFloatUniform("knee", 0.9f);
        shader.setFloatUniform("slopeCap", 1.4f);
        shader.setFloatUniform("samples", 8f);
        shader.setFloatUniform("reflectAmt", 1f);
        shader.setFloatUniform("softbox", 4f);
        shader.setFloatUniform("walls", 6f);
        shader.setFloatUniform("ringLight", 0f);
        shader.setFloatUniform("ringSpread", 0.45f);
        shader.setFloatUniform("ball", LensFilm.DOME_X, LensFilm.DOME_Y, 0f, 0f);
        shader.setFloatUniform("domeCenter", LensFilm.DOME_X, LensFilm.DOME_Y);
        shader.setFloatUniform("domeAspect", 1f);
        shader.setFloatUniform("wavePhase", 0f);
        shader.setFloatUniform("ripple", 0f, 0.055f, 0f, 0.9f);
        shader.setFloatUniform("reveal", 1f);
        shader.setFloatUniform("revealSoft", 0.06f);
        shader.setFloatUniform("seed", 0f);
        shader.setFloatUniform("typed", 1f);
        shader.setFloatUniform("resolve", 0f);
        shader.setFloatUniform("dots", 0.05f);
        shader.setFloatUniform("balance", 0.97f, 1f, 1.03f);
        shader.setFloatUniform("vignette", 0.25f);
        shader.setFloatUniform("exposure", 1f);
        shader.setFloatUniform("saturation", 1.5f);
        shader.setFloatUniform("blackLevel", 0.012f);
        if (width > 0 && height > 0) {
            fit(width, height);
        }
        paint.setShader(shader);
    }

    void draw(@NonNull Canvas canvas, float width, float height, float t) {
        if (builtWidth != width || builtHeight != height) {
            fit(width, height);
        }
        film.at(t);
        shader.setFloatUniform("dome", film.radius, film.height, film.exponent);
        shader.setFloatUniform("shapeP", film.crown, film.flat, film.shoulder);
        shader.setFloatUniform("edgeP", film.edge);
        shader.setFloatUniform("wave", film.ring, 0.02f, 0f, film.ringReach);
        shader.setFloatUniform("dispersion", film.dispersion);
        shader.setFloatUniform("fade", film.fade);
        canvas.drawRect(0, 0, width, height, paint);
    }

    private static BitmapShader clamp(Bitmap bitmap) {
        return new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    }

    private Bitmap buildAtlas() {
        final int count = CHARSET.length();
        final Bitmap bitmap = Bitmap.createBitmap(GLYPH_W * count, GLYPH_H, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(bitmap);
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.create(Typeface.MONOSPACE, 700, false));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(GLYPH_H * 0.8f);
        final Paint.FontMetrics metrics = text.getFontMetrics();
        final float baseline = GLYPH_H / 2f - (metrics.ascent + metrics.descent) / 2f;
        for (int i = 0; i < count; i++) {
            canvas.save();
            canvas.clipRect(i * GLYPH_W, 0, (i + 1) * GLYPH_W, GLYPH_H);
            canvas.drawText(CHARSET, i, i + 1, i * GLYPH_W + GLYPH_W / 2f, baseline, text);
            canvas.restore();
        }
        final int stride = bitmap.getWidth();
        final int[] pixels = new int[stride * GLYPH_H];
        bitmap.getPixels(pixels, 0, stride, 0, 0, stride, GLYPH_H);
        final float r = CIRCLE_RADIUS * GLYPH_W;
        for (int k = 0; k < 6; k++) {
            final float cx = CIRCLES[k][0] * GLYPH_W, cy = CIRCLES[k][1] * GLYPH_H;
            float most = 1e-6f;
            for (int i = 0; i < count; i++) {
                float sum = 0;
                int n = 0;
                for (int y = Math.max(0, (int) Math.floor(cy - r)); y <= Math.min(GLYPH_H - 1, (int) Math.ceil(cy + r)); y++) {
                    for (int x = Math.max(0, (int) Math.floor(cx - r)); x <= Math.min(GLYPH_W - 1, (int) Math.ceil(cx + r)); x++) {
                        if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) {
                            sum += (pixels[y * stride + i * GLYPH_W + x] >>> 24) / 255f;
                            n++;
                        }
                    }
                }
                shapes[i][k] = n > 0 ? sum / n : 0f;
                most = Math.max(most, shapes[i][k]);
            }
            for (int i = 0; i < count; i++) {
                shapes[i][k] /= most;
            }
        }
        return bitmap;
    }

    private void placeMark(Bitmap mark) {
        final int w = mark.getWidth(), h = mark.getHeight();
        final int[] pixels = new int[w * h];
        mark.getPixels(pixels, 0, w, 0, 0, w, h);
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((pixels[y * w + x] >>> 24) > 12) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) {
            minX = minY = 0;
            maxX = w - 1;
            maxY = h - 1;
        }
        final float bx = minX / (float) w, by = minY / (float) h;
        final float bw = (maxX - minX + 1f) / w, bh = (maxY - minY + 1f) / h;
        final float aspect = w / (float) h;
        final float inkWidth = Math.min(LensFilm.SLOT_W, LensFilm.SLOT_H * bw * aspect / bh);
        final float width = inkWidth / bw, height = width / aspect;
        markRect[0] = LensFilm.SLOT_X - (bx + bw / 2 - 0.5f) * width - width / 2;
        markRect[1] = LensFilm.SLOT_Y + (by + bh / 2 - 0.5f) * height - height / 2;
        markRect[2] = width;
        markRect[3] = height;

        // Halved repeatedly so that every source pixel contributes.
        final float footprint = 2f * CIRCLE_RADIUS * 2f / ROWS * GLYPH_W / GLYPH_H;
        final int targetW = Math.max(8, Math.round(width / footprint));
        Bitmap b = mark;
        while (b.getWidth() / 2 >= targetW) {
            b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, Math.max(1, b.getHeight() / 2), true);
        }
        small = Bitmap.createScaledBitmap(b, targetW, Math.max(1, Math.round(targetW / aspect)), true);
        smallPixels = new int[small.getWidth() * small.getHeight()];
        small.getPixels(smallPixels, 0, small.getWidth(), 0, 0, small.getWidth(), small.getHeight());
    }

    private float coverage(float x, float y) {
        final float u = (x - markRect[0]) / markRect[2], v = (y - markRect[1]) / markRect[3];
        if (u < 0f || v < 0f || u > 1f || v > 1f) {
            return 0f;
        }
        final int w = small.getWidth(), h = small.getHeight();
        final float fx = u * (w - 1), fy = (1f - v) * (h - 1);
        final int x0 = (int) fx, y0 = (int) fy;
        final int x1 = Math.min(x0 + 1, w - 1), y1 = Math.min(y0 + 1, h - 1);
        final float ax = fx - x0, ay = fy - y0;
        final float top = inkAt(x0, y0) * (1 - ax) + inkAt(x1, y0) * ax;
        final float bottom = inkAt(x0, y1) * (1 - ax) + inkAt(x1, y1) * ax;
        return top * (1 - ay) + bottom * ay;
    }

    private float inkAt(int x, int y) {
        return (smallPixels[y * small.getWidth() + x] >>> 24) / 255f;
    }

    private void fit(float width, float height) {
        builtWidth = width;
        builtHeight = height;
        final float aspect = width / height, half = LensFilm.viewHalf(aspect);
        final float cellH = 2f / ROWS, cellW = cellH * GLYPH_W / GLYPH_H;
        final float halfW = aspect * half + MARGIN, halfH = half + MARGIN;
        final float originX = (float) Math.floor(-halfW / cellW) * cellW;
        final float originY = (float) Math.floor(-halfH / cellH) * cellH;
        final int cols = (int) Math.ceil(2 * halfW / cellW) + 2, rows = (int) Math.ceil(2 * halfH / cellH) + 2;
        final int[] cells = new int[cols * rows];
        Arrays.fill(cells, 0xFF000000 | CHARSET.indexOf('.') << 16);
        final int cx0 = Math.max(0, (int) Math.floor((markRect[0] - originX) / cellW) - 1);
        final int cx1 = Math.min(cols - 1, (int) Math.ceil((markRect[0] + markRect[2] - originX) / cellW) + 1);
        final int cy0 = Math.max(0, (int) Math.floor((markRect[1] - originY) / cellH) - 1);
        final int cy1 = Math.min(rows - 1, (int) Math.ceil((markRect[1] + markRect[3] - originY) / cellH) + 1);
        final float[] v = new float[6];
        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                float top = 0f;
                for (int i = 0; i < 6; i++) {
                    v[i] = coverage(originX + (cx + CIRCLES[i][0]) * cellW, originY + (cy + 1f - CIRCLES[i][1]) * cellH);
                    top = Math.max(top, v[i]);
                }
                if (top < 0.04f) {
                    continue;
                }
                for (int i = 0; i < 6; i++) {
                    v[i] = (float) Math.pow(v[i] / top, CONTRAST) * top;
                }
                int best = 0;
                float bestDistance = Float.MAX_VALUE;
                for (int g = 0; g < shapes.length; g++) {
                    float distance = 0f;
                    for (int i = 0; i < 6; i++) {
                        final float e = shapes[g][i] - v[i];
                        distance += e * e;
                    }
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = g;
                    }
                }
                cells[cy * cols + cx] = 0xFF00FF00 | best << 16;
            }
        }
        final BitmapShader type = clamp(Bitmap.createBitmap(cells, cols, rows, Bitmap.Config.ARGB_8888));
        type.setFilterMode(BitmapShader.FILTER_MODE_NEAREST);
        shader.setInputShader("typeMap", type);
        shader.setFloatUniform("typeOrigin", originX, originY);
        shader.setFloatUniform("typeCell", cellW, cellH);
        shader.setFloatUniform("typeDims", cols, rows);
        shader.setFloatUniform("res", width, height);
        shader.setFloatUniform("aspect", aspect);
        shader.setFloatUniform("viewHalf", half);
    }
}
