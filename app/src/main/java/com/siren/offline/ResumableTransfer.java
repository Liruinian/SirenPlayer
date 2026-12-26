package com.siren.offline;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The caller supplies the connection. Production always uses Catalog.connect (HTTPS). */
final class ResumableTransfer {
    private static final Pattern CONTENT_RANGE = Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern STRONG_TAG = Pattern.compile("\"[\\x21\\x23-\\x7e]+\"");
    private static final int MAX_TAG = 8192;

    interface Open { HttpURLConnection connect() throws IOException; }
    interface Progress { void update(long written, long total); }

    static final class ExpiredSource extends IOException {
        ExpiredSource(int status) { super("音源地址需刷新，HTTP " + status); }
    }

    private record Resume(long offset, String tag, long total) {}
    private ResumableTransfer() {}

    static void download(Open open, File part, File validator, long available, Progress progress) throws IOException {
        Resume resume = checkpoint(part, validator);
        // A rejected checkpoint permits exactly one fresh request, never an unbounded loop.
        while (true) {
            HttpURLConnection request = open.connect();
            try {
                request.setRequestProperty("Accept-Encoding", "identity");
                if (resume != null) {
                    request.setRequestProperty("Range", "bytes=" + resume.offset() + "-");
                    request.setRequestProperty("If-Range", resume.tag());
                }
                int status = request.getResponseCode();
                if (status == 401 || status == 403 || status == 404) throw new ExpiredSource(status);

                long offset = 0;
                long total;
                if (status == 200) {
                    // Range ignored or If-Range failed. Replace the entire old representation.
                    total = request.getContentLengthLong();
                } else if (resume != null && (status == 206 || status == 416)) {
                    total = status == 206 ? rangeTotal(request, resume) : -1;
                    if (total < 0) {
                        Files.deleteIfExists(validator.toPath());
                        resume = null;
                        continue;
                    }
                    offset = resume.offset();
                } else {
                    throw new IOException("音源 HTTP " + status);
                }
                String encoding = request.getHeaderField("Content-Encoding");
                if (encoding != null && !encoding.equalsIgnoreCase("identity"))
                    throw new IOException("音源返回了意外的传输编码");
                if (total == 0) throw new IOException("音源传输不完整");
                if (total > 0 && total - offset - (offset == 0 ? part.length() : 0) > available)
                    throw new IOException("设备存储空间不足");
                writeBody(request, part, validator, offset, total, progress);
                return;
            } finally {
                request.disconnect();
            }
        }
    }

    private static Resume checkpoint(File part, File validator) throws IOException {
        long offset = part.length();
        if (offset <= 0 || !validator.isFile() || validator.length() > MAX_TAG + 21) return null;
        String saved = new String(Files.readAllBytes(validator.toPath()), StandardCharsets.UTF_8);
        int separator = saved.indexOf('\n');
        String tag = separator < 0 ? saved : saved.substring(0, separator);
        if (!strongTag(tag)) return null;
        // Earlier versions only saved the ETag. Accept those checkpoints too.
        if (separator < 0) return new Resume(offset, tag, -1);
        try {
            long total = Long.parseLong(saved.substring(separator + 1));
            return total > offset ? new Resume(offset, tag, total) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean strongTag(String tag) {
        return tag != null && tag.length() <= MAX_TAG && STRONG_TAG.matcher(tag).matches();
    }

    private static long rangeTotal(HttpURLConnection request, Resume resume) {
        String range = request.getHeaderField("Content-Range");
        if (range == null || !resume.tag().equals(request.getHeaderField("ETag"))) return -1;
        Matcher match = CONTENT_RANGE.matcher(range);
        if (!match.matches()) return -1;
        try {
            long start = Long.parseLong(match.group(1));
            long end = Long.parseLong(match.group(2));
            long total = Long.parseLong(match.group(3));
            long length = request.getContentLengthLong();
            return start == resume.offset() && end == total - 1 && total > start
                    && (resume.total() < 0 || total == resume.total())
                    && (length < 0 || length == total - start) ? total : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static void writeBody(HttpURLConnection request, File part, File validator,
                                  long offset, long total, Progress progress) throws IOException {
        String tag = request.getHeaderField("ETag");
        long written = offset;
        try (InputStream input = request.getInputStream();
             RandomAccessFile output = new RandomAccessFile(part, "rw")) {
            if (offset > 0 && output.length() != offset) throw new IOException("下载临时文件已变更");
            output.setLength(offset);
            output.seek(offset);
            if (strongTag(tag)) {
                String saved = total > 0 ? tag + "\n" + total : tag;
                Files.write(validator.toPath(), saved.getBytes(StandardCharsets.UTF_8));
            } else {
                Files.deleteIfExists(validator.toPath());
            }
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (total >= 0 && count > total - written) throw new IOException("音源长度与声明不符");
                output.write(buffer, 0, count);
                written += count;
                progress.update(written, total);
            }
            if (written <= offset || (total >= 0 && written != total)) throw new IOException("音源传输不完整");
            output.getFD().sync();
        }
    }
}
