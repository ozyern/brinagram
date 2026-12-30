package org.telegram.ui.Brinagram.calls;

import android.media.MediaCodec;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * An MP4 file is unreadable until its index is written at the very end, so a call is first kept as self-framed AAC,
 * which survives a killed process, and is repackaged once the call is over.
 */
final class AacContainer {

    static final int HEADER = 7;
    static final int FRAME = 1024;

    private static final int RATE_INDEX = 3;

    private AacContainer() {}

    static void header(byte[] out, int payload, int channels) {
        final int size = payload + HEADER;
        out[0] = (byte) 0xFF;
        out[1] = (byte) 0xF1;
        out[2] = (byte) (1 << 6 | RATE_INDEX << 2 | channels >> 2);
        out[3] = (byte) ((channels & 3) << 6 | size >> 11);
        out[4] = (byte) (size >> 3);
        out[5] = (byte) ((size & 7) << 5 | 0x1F);
        out[6] = (byte) 0xFC;
    }

    /** Returns the length in milliseconds, or 0 if there was no sound to save. */
    static long toM4a(File framed, File target) throws IOException {
        final byte[] header = new byte[HEADER];
        final ByteBuffer frame = ByteBuffer.allocate(8192);
        final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        MediaMuxer muxer = null;
        long frames = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(framed), 1 << 16))) {
            while (true) {
                final int size;
                try {
                    in.readFully(header);
                    size = ((header[3] & 3) << 11 | (header[4] & 0xFF) << 3 | (header[5] & 0xFF) >> 5) - HEADER;
                    if (header[0] != (byte) 0xFF || size <= 0 || size > frame.capacity()) {
                        break;
                    }
                    in.readFully(frame.array(), 0, size);
                } catch (EOFException e) {
                    break;
                }
                if (muxer == null) {
                    final int channels = (header[2] & 1) << 2 | (header[3] & 0xFF) >> 6;
                    final MediaFormat format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, DualStreamPcmMixer.RATE, channels);
                    format.setByteBuffer("csd-0", ByteBuffer.wrap(new byte[] {(byte) (2 << 3 | RATE_INDEX >> 1), (byte) ((RATE_INDEX & 1) << 7 | channels << 3)}));
                    muxer = new MediaMuxer(target.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                    muxer.addTrack(format);
                    muxer.start();
                }
                info.set(0, size, frames++ * FRAME * 1_000_000L / DualStreamPcmMixer.RATE, MediaCodec.BUFFER_FLAG_KEY_FRAME);
                frame.position(0).limit(size);
                muxer.writeSampleData(0, frame, info);
            }
        } finally {
            if (muxer != null) {
                if (frames > 0) {
                    muxer.stop();
                }
                muxer.release();
            }
        }
        return frames * FRAME * 1000 / DualStreamPcmMixer.RATE;
    }
}
