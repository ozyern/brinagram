package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.SweepGradient;
import android.os.Build;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.R;

/** Glass whose lower inner edge splits the light into violet, amber and blue. */
@SuppressLint("ViewConstructor")
public class CallSummaryButtonView extends CallControlButtonView {

    private static final String PRISM =
        "uniform float2 center;" +
        "uniform float radius;" +
        "half4 main(float2 p) {" +
        "  float2 d = (p - center) / radius;" +
        "  float along = clamp(d.x * 0.5 + 0.5, 0.0, 1.0);" +
        "  half3 color = mix(half3(0.66, 0.27, 0.62), half3(0.88, 0.66, 0.25), half(smoothstep(0.14, 0.56, along)));" +
        "  color = mix(color, half3(0.36, 0.55, 0.92), half(smoothstep(0.70, 0.98, along)));" +
        "  float rim = smoothstep(0.42, 1.0, length(d));" +
        "  float alpha = rim * rim * smoothstep(-0.12, 0.62, d.y) * 0.82;" +
        "  return half4(color, 1.0) * half(alpha);" +
        "}";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean shaded = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;

    public CallSummaryButtonView(Context context, CallBackdropView backdrop, String label) {
        super(context, backdrop, R.drawable.brina_call_summary, label);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Prism.apply(paint, circle.centerX(), circle.centerY(), circle.width() / 2f);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpf2(2.5f));
            paint.setShader(new SweepGradient(circle.centerX(), circle.centerY(),
                new int[] {0x4D5C8CEB, 0xCC5C8CEB, 0xE6F2B83D, 0xCCA8459E, 0x00A8459E, 0x00A8459E, 0x4D5C8CEB},
                new float[] {0f, 0.08f, 0.25f, 0.42f, 0.55f, 0.95f, 1f}));
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private static final class Prism {
        static void apply(Paint paint, float cx, float cy, float r) {
            final RuntimeShader shader = new RuntimeShader(PRISM);
            shader.setFloatUniform("center", cx, cy);
            shader.setFloatUniform("radius", r);
            paint.setShader(shader);
        }
    }

    @Override
    protected void drawOnGlass(Canvas canvas, float strength) {
        if (shaded && !canvas.isHardwareAccelerated()) {
            return;
        }
        paint.setAlpha(Math.round(255 * strength));
        canvas.drawCircle(circle.centerX(), circle.centerY(), circle.width() / 2f - (shaded ? 0f : paint.getStrokeWidth() / 2f), paint);
    }
}
