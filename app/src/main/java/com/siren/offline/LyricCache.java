package com.siren.offline;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

final class LyricCache {
    private LyricCache() {}

    static final class OfflineMiss extends IOException {}

    interface Source {
        // null means the catalog explicitly supplied no lyric URL.
        byte[] fetch() throws IOException;
    }

    static String load(File file, boolean localOnly, Source source) throws IOException {
        if (file.isFile() && file.length() > 0) {
            String text = decode(Files.readAllBytes(file.toPath()));
            if (!text.trim().isEmpty()) return text;
        }

        // Legacy zero-byte .lrc files are ambiguous. Only a separate marker
        // means confirmed absence. An online request can check again later.
        File absent = new File(file.getParentFile(), file.getName() + ".none");
        if (localOnly) {
            if (absent.isFile()) return "";
            throw new OfflineMiss();
        }

        byte[] bytes = source.fetch();
        String text = bytes == null ? "" : decode(bytes);
        if (bytes != null && text.trim().isEmpty()) throw new IOException("Empty lyric response");
        try {
            if (bytes == null) {
                absent.createNewFile();
            } else {
                File temp = File.createTempFile("lyric-", ".tmp", file.getParentFile());
                try {
                    Files.write(temp.toPath(), bytes);
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    absent.delete();
                } finally {
                    temp.delete();
                }
            }
        } catch (IOException ignored) {
            // A cache write failure need not prevent displaying this response.
        }
        return text;
    }

    private static String decode(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8).replace("\uFEFF", "");
    }
}
