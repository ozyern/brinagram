package org.telegram.ui.Components.glass;

import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/** A logo of dots under a glass dome. The constructor does the slow work and belongs off the main thread; {@link #draw} does not allocate. */
@RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
final class LensFilmRenderer {

    private final RuntimeShader shader = new RuntimeShader(AndroidUtilities.readRes(R.raw.brina_lens_film));
    private final Paint paint = new Paint();
    private final LensFilm film = new LensFilm();
    private final LogoDots logo;
    private float builtWidth, builtHeight;

    LensFilmRenderer(@NonNull LogoDots logo) {
        this.logo = logo;
        final BitmapShader mark = new BitmapShader(logo.mark, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        mark.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        shader.setInputShader("mark", mark);
        shader.setFloatUniform("markPx", LogoDots.SIZE);
        shader.setFloatUniform("markSpan", LogoDots.SPAN);
        shader.setFloatUniform("cell", LogoDots.CELL);
        shader.setFloatUniform("base", linear(Color.red(logo.base)), linear(Color.green(logo.base)), linear(Color.blue(logo.base)));
        shader.setFloatUniform("ink", linear(Color.red(logo.ink)), linear(Color.green(logo.ink)), linear(Color.blue(logo.ink)));
        shader.setFloatUniform("faint", linear(Color.red(logo.faint)), linear(Color.green(logo.faint)), linear(Color.blue(logo.faint)), logo.faintStrength);
        paint.setShader(shader);
    }

    private static float linear(int channel) {
        final float c = channel / 255f;
        return c <= 0.04045f ? c / 12.92f : (float) Math.pow((c + 0.055f) / 1.055f, 2.4);
    }

    void draw(@NonNull Canvas canvas, float width, float height, float t) {
        if (builtWidth != width || builtHeight != height) {
            builtWidth = width;
            builtHeight = height;
            final float aspect = width / height, half = LensFilm.viewHalf(aspect);
            shader.setFloatUniform("res", width, height);
            shader.setFloatUniform("aspect", aspect);
            shader.setFloatUniform("viewHalf", half);
            shader.setFloatUniform("soft", half / height / LogoDots.CELL);
        }
        film.at(t);
        shader.setFloatUniform("dome", film.radius, film.height, film.exponent);
        shader.setFloatUniform("shapeP", film.crown, film.shoulder);
        shader.setFloatUniform("dispersion", LensFilm.DISPERSION);
        shader.setFloatUniform("fade", film.fade);
        final LogoMotion motion = logo.motion;
        motion.at(logo.shape, t);
        shader.setFloatUniform("move", motion.moveX, motion.moveY);
        shader.setFloatUniform("zoom", motion.zoom);
        shader.setFloatUniform("lid", motion.lid);
        shader.setFloatUniform("wipe", motion.wipe);
        shader.setFloatUniform("ring", motion.ring, motion.ringStrength);
        canvas.drawRect(0, 0, width, height, paint);
    }
}
