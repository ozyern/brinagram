package org.telegram.ui.Brinagram.calls;

import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.R;

import java.util.ArrayList;

public final class CallRecordConfig {

    public static final int AUTO_OFF = 0, AUTO_ALL = 1, AUTO_UNKNOWN = 2, AUTO_SELECTED = 3;

    public static final int[] AUTO_TITLES = {R.string.BrinaRecordAutoOff, R.string.BrinaRecordAutoAll, R.string.BrinaRecordAutoUnknown, R.string.BrinaRecordAutoSelected};
    public static final int[] KEEP_DAYS = {0, 30, 90};
    public static final int[] CAP_MB = {0, 500, 1000, 5000};

    private CallRecordConfig() {}

    static boolean shouldRecord(int mode, boolean contact, boolean selected) {
        return mode == AUTO_ALL || mode == AUTO_UNKNOWN && !contact || mode == AUTO_SELECTED && selected;
    }

    static int bitrate() {
        return BrinaConfig.callRecordHigh ? 96_000 : 64_000;
    }

    public static ArrayList<Long> people() {
        return parse(BrinaConfig.callRecordPeople);
    }

    static ArrayList<Long> parse(String saved) {
        final ArrayList<Long> ids = new ArrayList<>();
        for (String id : saved.split(",")) {
            try {
                ids.add(Long.parseLong(id));
            } catch (NumberFormatException ignore) {}
        }
        return ids;
    }

    public static void setPeople(ArrayList<Long> ids) {
        final StringBuilder saved = new StringBuilder();
        for (long id : ids) {
            if (id > 0) {
                saved.append(saved.length() == 0 ? "" : ",").append(id);
            }
        }
        BrinaConfig.setCallRecordPeople(saved.toString());
    }
}
