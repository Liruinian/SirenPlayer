package com.siren.offline;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

final class AudioFormat {
    // Structural checks for incomplete downloads. Decoding remains the player's job.
    static String inspect(File file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            if (in.length() < 12) throw new IOException("音频文件不完整");
            int magic = in.readInt();
            if ((magic >>> 8) == 0x494433) {
                // ID3v2 stores its payload length in four 7-bit bytes.
                int version = magic & 0xff;
                in.skipBytes(1);
                int flags = in.readUnsignedByte();
                long offset = 10;
                for (int shift = 21; shift >= 0; shift -= 7) {
                    int part = in.readUnsignedByte();
                    if (part >= 128) throw invalid();
                    offset += (long) part << shift;
                }
                if (version == 4 && (flags & 0x10) != 0) offset += 10;
                if (offset > in.length() - 4) throw invalid();
                in.seek(offset);
                magic = in.readInt();
            }
            if (magic == 0x664c6143) return flac(in);
            if ((magic & 0xffe00000) == 0xffe00000) return mp3(in, magic);
            if (magic == 0x4f676753) return ogg(in);
            int second = in.readInt();
            if (second == 0x66747970) return m4a(in, Integer.toUnsignedLong(magic));
            if (magic == 0x52494646 && in.readInt() == 0x57415645) return wav(in, littleEndian(second));
            throw invalid();
        } catch (EOFException e) {
            throw invalid();
        }
    }

    private static IOException invalid() {
        return new IOException("音频格式无法识别或文件不完整");
    }

    private static String flac(RandomAccessFile in) throws IOException {
        // The first metadata block must be a 34-byte STREAMINFO block.
        int header = in.readInt();
        if ((header & 0x7fffffff) != 34) throw invalid();
        long metadataStart = in.getFilePointer();
        int minBlock = in.readUnsignedShort();
        int maxBlock = in.readUnsignedShort();
        in.skipBytes(6);
        int sampleRate = in.readInt() >>> 12;
        if (minBlock < 16 || maxBlock < minBlock || sampleRate == 0) throw invalid();
        in.seek(metadataStart + 34);
        while (header >= 0) {
            header = in.readInt();
            int length = header & 0xffffff;
            if (length > in.length() - in.getFilePointer()) throw invalid();
            in.seek(in.getFilePointer() + length);
        }
        if (in.length() - in.getFilePointer() < 8 || (in.readUnsignedShort() & 0xfffe) != 0xfff8)
            throw invalid();
        return "FLAC";
    }

    private static final int[] MPEG1_KBPS = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
    private static final int[] MPEG2_KBPS = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[] MPEG_RATES = {44100, 48000, 32000};

    private static String mp3(RandomAccessFile in, int header) throws IOException {
        int version = (header >>> 19) & 3;
        int layer = (header >>> 17) & 3;
        int bitrate = (header >>> 12) & 15;
        int rate = (header >>> 10) & 3;
        if (version == 1 || layer != 1 || bitrate == 0 || bitrate == 15 || rate == 3) throw invalid();
        int hz = MPEG_RATES[rate] / (version == 3 ? 1 : version == 2 ? 2 : 4);
        int kbps = (version == 3 ? MPEG1_KBPS : MPEG2_KBPS)[bitrate];
        int frameLength = (version == 3 ? 144000 : 72000) * kbps / hz + ((header >>> 9) & 1);
        if (in.length() - in.getFilePointer() < frameLength - 4) throw invalid();
        return "MP3";
    }

    private static String ogg(RandomAccessFile in) throws IOException {
        if (in.readUnsignedByte() != 0) throw invalid();
        int flags = in.readUnsignedByte();
        in.skipBytes(20);
        int segments = in.readUnsignedByte();
        int payload = 0;
        for (int i = 0; i < segments; i++) payload += in.readUnsignedByte();
        if (payload == 0 || payload > in.length() - in.getFilePointer()) throw invalid();
        in.skipBytes(payload);
        if ((flags & 4) == 0 && in.readInt() != 0x4f676753) throw invalid();
        return "OGG";
    }

    private static String m4a(RandomAccessFile in, long size) throws IOException {
        // Accept both fast-start and trailing moov layouts.
        int type = 0x66747970;
        boolean movie = false, media = false;
        while (true) {
            long header = 8;
            if (size == 1) {
                size = in.readLong();
                header = 16;
            }
            long remaining = in.length() - in.getFilePointer();
            if (size == 0) size = remaining + header;
            if (size < header || size - header > remaining) throw invalid();
            long payload = size - header;
            if (type == 0x66747970 && payload < 8) throw invalid(); // ftyp
            if (type == 0x6d6f6f76 && payload >= 8) movie = true;   // moov
            if (type == 0x6d646174 && payload > 0) media = true;     // mdat
            if (movie && media) return "M4A";
            if (remaining - payload < 8) throw invalid();
            in.seek(in.getFilePointer() + payload);
            size = Integer.toUnsignedLong(in.readInt());
            type = in.readInt();
        }
    }

    private static long littleEndian(int value) {
        return Integer.toUnsignedLong(Integer.reverseBytes(value));
    }

    private static String wav(RandomAccessFile in, long riffSize) throws IOException {
        long end = in.getFilePointer() - 4 + riffSize;
        if (end > in.length()) throw invalid();
        String format = null;
        boolean audio = false;
        while (in.getFilePointer() + 8 <= end) {
            int type = in.readInt();
            long length = littleEndian(in.readInt());
            long position = in.getFilePointer();
            if (length > end - position) throw invalid();
            if (type == 0x666d7420 && length >= 16) {
                int codec = Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
                int channels = Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
                if (channels == 0 || in.readInt() == 0) throw invalid();
                if (codec == 0xfffe && length >= 40) {
                    in.seek(position + 24);
                    codec = Integer.reverseBytes(in.readInt());
                }
                format = codec == 1 || codec == 3 ? "WAV PCM" : "WAV";
            }
            if (type == 0x64617461 && length > 0) audio = true;
            if (format != null && audio) return format;
            in.seek(position + length + (length & 1));
        }
        throw invalid();
    }

    static boolean lossless(String format) {
        return "WAV PCM".equals(format) || "FLAC".equals(format);
    }

    static String extension(String format) {
        return switch (format) {
            case "WAV", "WAV PCM" -> "wav";
            case "MP3" -> "mp3";
            case "FLAC" -> "flac";
            case "OGG" -> "ogg";
            case "M4A" -> "m4a";
            default -> "audio";
        };
    }
}
