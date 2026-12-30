package org.telegram.messenger;

import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextPaint;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** An emoji font the user brought along. It is copied into the app's private folder and never leaves the phone. */
public final class EmojiFont {

    private static final int COLLECTION = 0x74746366, TRUETYPE = 0x00010000, TRUE = 0x74727565, OPENTYPE = 0x4F54544F;
    private static final int[] COLOUR_TABLES = {0x43424454, 0x434F4C52, 0x73626978};
    private static final int MAX_TABLES = 256;
    private static final long MAX_BYTES = 400L << 20;
    private static final String PROBE = "\uD83D\uDE00";

    @Nullable
    private static Typeface face;
    private static boolean loaded;

    private EmojiFont() {}

    private static File file() {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), "emoji_font");
    }

    public static boolean exists() {
        return file().length() > 0;
    }

    @Nullable
    static synchronized Typeface face() {
        if (!loaded) {
            loaded = true;
            face = exists() ? open(file()) : null;
        }
        return face;
    }

    /** False, with the previous font kept, when the file is not a colour emoji font. */
    @WorkerThread
    public static boolean install(Uri from) {
        final File taken = new File(file().getPath() + ".part");
        try (InputStream in = ApplicationLoader.applicationContext.getContentResolver().openInputStream(from); FileOutputStream out = new FileOutputStream(taken)) {
            final byte[] buffer = new byte[1 << 16];
            long total = 0;
            for (int read; in != null && (read = in.read(buffer)) > 0; ) {
                total += read;
                if (total > MAX_BYTES) {
                    throw new IOException("too large");
                }
                out.write(buffer, 0, read);
            }
        } catch (Exception e) {
            FileLog.e(e);
            taken.delete();
            return false;
        }
        if (!hasColour(taken) || open(taken) == null || !taken.renameTo(file())) {
            taken.delete();
            return false;
        }
        synchronized (EmojiFont.class) {
            loaded = false;
        }
        return true;
    }

    @Nullable
    private static Typeface open(File source) {
        try {
            final Typeface made = Typeface.createFromFile(source);
            final TextPaint paint = new TextPaint();
            paint.setTypeface(made);
            return made != Typeface.DEFAULT && paint.hasGlyph(PROBE) ? made : null;
        } catch (RuntimeException e) {
            FileLog.e(e);
            return null;
        }
    }

    /** The system answers for glyphs a font lacks, so only the font's own tables tell whether it holds colour pictures. */
    private static boolean hasColour(File source) {
        try (FileInputStream stream = new FileInputStream(source); DataInputStream in = new DataInputStream(stream)) {
            int kind = in.readInt();
            if (kind == COLLECTION) {
                in.readInt();
                in.readInt();
                stream.getChannel().position(in.readInt() & 0xFFFFFFFFL);
                kind = in.readInt();
            }
            if (kind != TRUETYPE && kind != TRUE && kind != OPENTYPE) {
                return false;
            }
            final int tables = Math.min(MAX_TABLES, in.readUnsignedShort());
            in.readFully(new byte[6]);
            final byte[] rest = new byte[12];
            for (int i = 0; i < tables; i++) {
                final int tag = in.readInt();
                for (int colour : COLOUR_TABLES) {
                    if (tag == colour) {
                        return true;
                    }
                }
                in.readFully(rest);
            }
        } catch (IOException e) {
            FileLog.e(e);
        }
        return false;
    }
}
