package com.siren.offline;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.Assert.*;

public final class AudioFormatTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private String inspect(byte[] bytes) throws IOException {
        File file = temp.newFile();
        Files.write(file.toPath(), bytes);
        return AudioFormat.inspect(file);
    }

    private void reject(byte[] bytes) {
        assertThrows(IOException.class, () -> inspect(bytes));
    }

    @Test public void rejectsUnknownAndHeaderOnlyFiles() {
        reject(new byte[11]);
        reject(new byte[20]);
        reject(new byte[]{102, 76, 97, 67, 0, 0, 0, 0, 0, 0, 0, 0});
        for (int magic : new int[]{0x49443304, 0xfffb9000, 0x4f676753, 0x52494646})
            reject(ByteBuffer.allocate(12).putInt(magic).array());
        reject(ByteBuffer.allocate(12).putInt(12).putInt(0x66747970).array());
    }

    @Test public void verifiesFlacMetadataAndFrameSync() throws IOException {
        ByteBuffer file = ByteBuffer.allocate(60).putInt(0x664c6143).putInt(34);
        file.putInt(8, 0x10001000).putInt(18, 44100 << 12);
        file.position(42);
        file.putInt(0x81000002).putShort((short) 0).putShort((short) 0xfff8);
        assertEquals("FLAC", inspect(file.array()));
        reject(Arrays.copyOf(file.array(), 48));
        file.putInt(18, 0);
        reject(file.array());
        file.putInt(18, 44100 << 12);
        file.putInt(42, 0x81000040);
        reject(file.array());
    }

    @Test public void checksMpegFrameAfterOptionalId3Tag() throws IOException {
        byte[] frame = ByteBuffer.allocate(417).putInt(0xfffb9000).array();
        assertEquals("MP3", inspect(frame));
        reject(Arrays.copyOf(frame, frame.length - 1));
        ByteBuffer tagged = ByteBuffer.allocate(10 + 128 + frame.length);
        tagged.putInt(0x49443303).putShort((short) 0).putInt(0x100);
        tagged.position(138);
        tagged.put(frame);
        assertEquals("MP3", inspect(tagged.array()));
        tagged.putInt(6, 0x80000000);
        reject(tagged.array());
    }

    private byte[] wav(int codec, int dataSize) {
        // Includes a padded odd-length JUNK chunk before the format block.
        ByteBuffer file = ByteBuffer.allocate(58).order(ByteOrder.LITTLE_ENDIAN);
        file.putInt(0x46464952).putInt(50).putInt(0x45564157);
        file.putInt(0x4b4e554a).putInt(1).putShort((short) 0);
        file.putInt(0x20746d66).putInt(16).putShort((short) codec).putShort((short) 1);
        file.putInt(44100).putInt(88200).putShort((short) 2).putShort((short) 16);
        file.putInt(0x61746164).putInt(dataSize).putInt(0);
        return file.array();
    }

    @Test public void needsWaveDataWithinRiffSize() throws IOException {
        assertEquals("WAV PCM", inspect(wav(1, 4)));
        assertEquals("WAV", inspect(wav(6, 4)));
        reject(wav(1, 0));
        reject(wav(1, 8));
        reject(Arrays.copyOf(wav(1, 4), 57));
    }

    @Test public void verifiesOggPageBounds() throws IOException {
        ByteBuffer page = ByteBuffer.allocate(36).putInt(0x4f676753);
        page.put(5, (byte) 6).put(26, (byte) 1).put(27, (byte) 8);
        assertEquals("OGG", inspect(page.array()));
        reject(Arrays.copyOf(page.array(), 35));
    }

    @Test public void needsMovieAndMediaBoxes() throws IOException {
        ByteBuffer file = ByteBuffer.allocate(48);
        file.putInt(16).putInt(0x66747970).putLong(0);
        file.putInt(16).putInt(0x6d646174).putLong(0);
        file.putInt(16).putInt(0x6d6f6f76).putLong(0);
        assertEquals("M4A", inspect(file.array()));
        reject(Arrays.copyOf(file.array(), 32));
        file.putInt(16, -1);
        reject(file.array());
    }

    @Test public void extensionAndLosslessLabels() {
        assertEquals("wav", AudioFormat.extension("WAV PCM"));
        assertFalse(AudioFormat.lossless("MP3"));
        assertTrue(AudioFormat.lossless("FLAC"));
    }
}
