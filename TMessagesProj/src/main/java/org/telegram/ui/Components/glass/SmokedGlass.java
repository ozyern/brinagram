package org.telegram.ui.Components.glass;

/** Dark-mode material: charcoal film, light from above, no constant outline. */
public final class SmokedGlass {

    public static final int FILM = 0xFF1A1A1E;
    public static final int CARD = 0xFF1B1B1F;

    static final float BAR_ALPHA = 0.74f, CALM_ALPHA = 0.80f, MENU_ALPHA = 0.72f;

    static final int[] SHEEN = {0x38FFFFFF, 0x0BFFFFFF, 0x0AFFFFFF, 0x0FFFFFFF};
    static final float[] SHEEN_STOPS = {0f, 0.42f, 0.8f, 1f};
    /** Share of the height by which the light falls off from left to right. */
    static final float SHEEN_TILT = 0.16f;
    static final int INNER_SHADE = 0x73000000;
    /** The shade follows the lit part only; all the way round it reads as an outline. */
    static final float SHADE_REACH = 0.45f;

    static final int LENS_TOP = 0x24FFFFFF, LENS_BOTTOM = 0x1AFFFFFF;

    static final int FIELD = 0x17FFFFFF;
    /** For a field that content scrolls under. */
    public static final int PINNED_FIELD = 0xE6161619;
    public static final float FIELD_SHEEN = 0.2f;
    public static final int FIELD_CONTENT = 0x73FFFFFF;
    public static final int CLOSE_FILL = 0x17FFFFFF, CLOSE_GLYPH = 0x99FFFFFF;

    static final float IDLE_TAB_ALPHA = 0.56f;

    private SmokedGlass() {
    }
}
