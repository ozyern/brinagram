package org.telegram.messenger;

import java.util.regex.Pattern;

/**
 * UI strings are replaced by language packs from the server at runtime, so the product name is
 * rewritten on lookup. Only the capitalized word changes; links such as t.me stay intact.
 */
public final class BrinaBrand {

    public static final String APP_NAME = "Brinagram";

    private static final Pattern WORD = Pattern.compile("\bTelegram\b");
    private static final Pattern WORD_UPPER = Pattern.compile("\bTELEGRAM\b");

    private BrinaBrand() {}

    public static String apply(String value) {
        if (value == null) {
            return null;
        }
        if (value.indexOf("Telegram") >= 0) {
            value = WORD.matcher(value).replaceAll(APP_NAME);
        }
        if (value.indexOf("TELEGRAM") >= 0) {
            value = WORD_UPPER.matcher(value).replaceAll("BRINAGRAM");
        }
        return value;
    }
}
