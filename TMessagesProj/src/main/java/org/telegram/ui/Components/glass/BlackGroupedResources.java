package org.telegram.ui.Components.glass;

import org.telegram.ui.ActionBar.Theme;

public final class BlackGroupedResources implements Theme.ResourcesProvider {

    private static final int BACKDROP = 0xFF000000;
    private static final int CARD = 0xFF1A1A1A;

    public static final BlackGroupedResources INSTANCE = new BlackGroupedResources(CARD);
    /** For plain lists, which have no cards to set apart from the backdrop. */
    public static final BlackGroupedResources LIST = new BlackGroupedResources(BACKDROP);

    private final int surface;

    private BlackGroupedResources(int surface) {
        this.surface = surface;
    }

    @Override
    public int getColor(int key) {
        if (Theme.isCurrentThemeDark()) {
            if (key == Theme.key_windowBackgroundGray || key == Theme.key_actionBarDefault) {
                return BACKDROP;
            }
            if (key == Theme.key_windowBackgroundWhite) {
                return surface;
            }
        }
        return Theme.getColor(key);
    }
}
