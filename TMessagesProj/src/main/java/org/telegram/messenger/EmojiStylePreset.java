package org.telegram.messenger;

public enum EmojiStylePreset {
    SCULPTED(R.string.BrinaEmojiSculpted),
    CLASSIC(R.string.BrinaEmojiClassic),
    SYSTEM(R.string.BrinaEmojiSystem);

    private static final EmojiStylePreset[] ALL = values();

    public final int title;

    EmojiStylePreset(int title) {
        this.title = title;
    }

    public static EmojiStylePreset current() {
        BrinaConfig.load();
        return ALL[Math.max(0, Math.min(ALL.length - 1, BrinaConfig.emojiStyle))];
    }
}
