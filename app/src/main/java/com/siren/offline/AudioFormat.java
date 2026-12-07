package com.siren.offline;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

final class AudioFormat {
    static String inspect(File file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            if (in.length() < 12) throw new IOException("音频文件不完整");
            int magic = in.readInt();
            if (magic == 0x664C6143) return "FLAC";
            if ((magic >>> 8) == 0x494433 || ((magic >>> 16) & 0xFFE0) == 0xFFE0) return "MP3";
            if (magic == 0x4F676753) return "OGG";
            if (in.readInt() == 0x66747970) return "M4A";
            if (magic == 0x52494646 && in.readInt() == 0x57415645) {
                while (in.getFilePointer() + 8 <= in.length()) {
                    int type = in.readInt();
                    long length = Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
                    long position = in.getFilePointer();
                    if (length > in.length() - position) break;
                    if (type == 0x666d7420 && length >= 16) {
                        int codec = Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
                        if (codec == 0xFFFE && length >= 40) {
                            in.seek(position + 24);
                            codec = Integer.reverseBytes(in.readInt());
                        }
                        return codec == 1 || codec == 3 ? "WAV PCM" : "WAV";
                    }
                    in.seek(position + length + (length & 1));
                }
            }
            throw new IOException("官网返回了无法识别的音频格式");
        }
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

