package org.telegram.messenger;

import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

/** Makes single emoji bitmaps in the chosen style. Only the emoji that were asked for are read from the mapped pack. */
public final class SculptedEmojiRenderer {

    private static final String ASSET = "sculpted.pack";
    private static final int MAGIC = 0x31455242, HEADER = 16, ENTRY = 8;

    private static MappedByteBuffer pack;
    private static int side, count;
    private static boolean opened;
    private static final TextPaint glyph = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private SculptedEmojiRenderer() {}

    /** Null when the style has no picture of its own for this emoji. */
    @Nullable
    static synchronized Bitmap render(EmojiStylePreset style, int page, int index, String code, int size) {
        if (style == EmojiStylePreset.SYSTEM || style == EmojiStylePreset.IMPORTED) {
            glyph.setTypeface(style == EmojiStylePreset.IMPORTED ? EmojiFont.face() : null);
            return renderGlyph(code, size);
        }
        return style == EmojiStylePreset.SCULPTED && open() ? decode(page << 12 | index, size) : null;
    }

    private static boolean open() {
        if (!opened) {
            opened = true;
            try (AssetFileDescriptor file = ApplicationLoader.applicationContext.getAssets().openFd(ASSET);
                 FileInputStream stream = file.createInputStream()) {
                final MappedByteBuffer buffer = stream.getChannel().map(FileChannel.MapMode.READ_ONLY, file.getStartOffset(), file.getLength());
                buffer.order(ByteOrder.LITTLE_ENDIAN);
                if (buffer.getInt(0) == MAGIC) {
                    side = buffer.getInt(8);
                    count = buffer.getInt(12);
                    pack = buffer;
                }
            } catch (IOException e) {
                FileLog.e(e);
            }
        }
        return pack != null;
    }

    private static Bitmap decode(int key, int size) {
        int low = 0, high = count - 1;
        while (low <= high) {
            final int middle = (low + high) >>> 1, at = HEADER + middle * ENTRY;
            final int found = pack.getShort(at) & 0xFFFF;
            if (found < key) {
                low = middle + 1;
            } else if (found > key) {
                high = middle - 1;
            } else {
                final byte[] data = new byte[pack.getShort(at + 2) & 0xFFFF];
                pack.position(pack.getInt(at + 4));
                pack.get(data);
                final BitmapFactory.Options options = new BitmapFactory.Options();
                options.inScaled = false;
                options.inSampleSize = Math.max(1, side / size);
                return BitmapFactory.decodeByteArray(data, 0, data.length, options);
            }
        }
        return null;
    }

    private static Bitmap renderGlyph(String code, int size) {
        if (!glyph.hasGlyph(code)) {
            return null;
        }
        glyph.setTextSize(size);
        glyph.setTextSize(size * Math.min(1f, size / Math.max(1f, glyph.measureText(code))));
        final Paint.FontMetrics metrics = glyph.getFontMetrics();
        final Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawText(code, (size - glyph.measureText(code)) / 2f, (size - metrics.ascent - metrics.descent) / 2f, glyph);
        return bitmap;
    }

    /** Null in the classic style, where reactions keep their original pictures. */
    @Nullable
    public static Drawable reaction(String emoji, View owner) {
        return EmojiStylePreset.current() == EmojiStylePreset.CLASSIC || !Emoji.isValidEmoji(emoji) ? null : new ReactionGlyph(emoji, owner);
    }

    private static final class ReactionGlyph extends Drawable {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final String emoji;
        private final View owner;

        ReactionGlyph(String emoji, View owner) {
            this.emoji = emoji;
            this.owner = owner;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            final Bitmap bitmap = Emoji.bitmapFor(emoji, Math.max(getBounds().width(), AndroidUtilities.dp(34)), owner);
            if (bitmap != null) {
                canvas.drawBitmap(bitmap, null, getBounds(), paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
