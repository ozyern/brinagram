package org.telegram.messenger;

import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONObject;
import org.telegram.ui.Components.glass.GlassConfig;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Brinagram's own settings as one JSON file. Holds no account data, so it can move between devices. */
public final class SettingsBackup {

    private static final int VERSION = 1;
    private static final int MOST_BYTES = 256 * 1024;
    private static final float MOST_FACTOR = 100f;

    private SettingsBackup() {}

    /** Only settings that exist here and carry the same kind of value, in a sane range, are taken over. */
    public static void restore(Map<String, ?> source, Map<String, ?> known, SharedPreferences.Editor target) {
        for (Map.Entry<String, ?> entry : known.entrySet()) {
            final String key = entry.getKey();
            final Object now = entry.getValue(), next = source.get(key);
            if (now instanceof Boolean && next instanceof Boolean) {
                target.putBoolean(key, (Boolean) next);
            } else if (now instanceof String && next instanceof String) {
                target.putString(key, (String) next);
            } else if (now instanceof Integer && next instanceof Number) {
                target.putInt(key, ((Number) next).intValue());
            } else if (now instanceof Float && next instanceof Number && ((Number) next).floatValue() >= 0f && ((Number) next).floatValue() <= MOST_FACTOR) {
                target.putFloat(key, ((Number) next).floatValue());
            }
        }
        target.apply();
    }

    private static Map<String, Object> toMap(JSONObject json) {
        final Map<String, Object> map = new HashMap<>();
        for (Iterator<String> keys = json.keys(); keys.hasNext(); ) {
            final String key = keys.next();
            map.put(key, json.opt(key));
        }
        return map;
    }

    public static boolean write(Uri uri) {
        final ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
        try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
            if (out == null) {
                return false;
            }
            out.write(new JSONObject().put("version", VERSION).put("general", new JSONObject(BrinaConfig.snapshot())).put("glass", new JSONObject(GlassConfig.snapshot()))
                .toString(2).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    public static boolean read(Uri uri) {
        final ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) {
                return false;
            }
            final JSONObject json = new JSONObject(readText(in));
            final Map<String, Object> general = toMap(json.getJSONObject("general")), glass = toMap(json.getJSONObject("glass"));
            BrinaConfig.restore(general);
            GlassConfig.restore(glass);
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static String readText(InputStream in) throws IOException {
        final ByteArrayOutputStream text = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) > 0) {
            text.write(buffer, 0, read);
            if (text.size() > MOST_BYTES) {
                throw new IOException("Settings file is too large");
            }
        }
        return new String(text.toByteArray(), StandardCharsets.UTF_8);
    }
}
