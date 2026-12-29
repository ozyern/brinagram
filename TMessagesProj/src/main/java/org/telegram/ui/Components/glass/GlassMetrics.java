package org.telegram.ui.Components.glass;

public final class GlassMetrics {

    private GlassMetrics() {}

    /** clipOutPath() requires API 26. */
    @SuppressWarnings("deprecation")
    public static void clipOut(android.graphics.Canvas canvas, android.graphics.Path path) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            canvas.clipOutPath(path);
        } else {
            canvas.clipPath(path, android.graphics.Region.Op.DIFFERENCE);
        }
    }

    public static final int MENU_RADIUS_DP = 20;
}
