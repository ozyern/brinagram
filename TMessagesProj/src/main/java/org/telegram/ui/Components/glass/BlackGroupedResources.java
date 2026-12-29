package org.telegram.ui.Components.glass;

import org.telegram.ui.ActionBar.Theme;

public final class BlackGroupedResources implements Theme.ResourcesProvider {

    public static final BlackGroupedResources INSTANCE = new BlackGroupedResources();

    private static final int BACKDROP = 0xFF000000;
    private static final int CARD = 0xFF1A1A1A;

    private BlackGroupedResources() {}

    @Override
    public int getColor(int key) {
        if (Theme.isCurrentThemeDark()) {
            if (key == Theme.key_windowBackgroundGray || key == Theme.key_actionBarDefault) {
                return BACKDROP;
            }
            if (key == Theme.key_windowBackgroundWhite) {
                return CARD;
            }
        }
        return Theme.getColor(key);
    }
}
