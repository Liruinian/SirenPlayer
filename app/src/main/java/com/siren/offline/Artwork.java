package com.siren.offline;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

final class Artwork {
    private static final long COVER_CACHE_BYTES = 64L * 1024 * 1024;
    private static Artwork instance;
    private final File directory;
    private final File coverCache;
    private final Object[] coverLocks = new Object[16];
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> memory = new LruCache<>(20 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap image) { return image.getByteCount(); }
    };

    static synchronized Artwork get(Context context) {
        if (instance == null) instance = new Artwork(context.getApplicationContext());
        return instance;
    }

    private Artwork(Context context) {
        directory = new File(context.getFilesDir(), "artwork");
        directory.mkdirs();
        coverCache = new File(context.getCacheDir(), "covers");
        coverCache.mkdirs();
        Arrays.setAll(coverLocks, i -> new Object());
    }

    void bind(ImageView view, String address, boolean offline) { bind(view, address, offline, null); }

    void bind(ImageView view, String address, boolean offline, java.util.function.Consumer<Bitmap> loaded) {
        view.setTag(address);
        if (address == null || address.isEmpty()) {
            view.setImageResource(R.drawable.ic_siren);
            if (loaded != null) loaded.accept(null);
            return;
        }
        Bitmap found = memory.get(address);
        if (found != null) {
            view.setImageBitmap(found);
            if (loaded != null) loaded.accept(found);
            return;
        }
        view.setImageResource(R.drawable.ic_siren);
        executor.execute(() -> {
            Bitmap image = cover(address, !offline, false);
            main.post(() -> {
                if (!address.equals(view.getTag())) return;
                if (image != null) view.setImageBitmap(image);
                if (loaded != null) loaded.accept(image);
            });
        });
    }

    void cacheCover(String address) { cover(address, true, true); }

    Bitmap forShare(String address) { return cover(address, true, false); }

    synchronized long temporaryBytes() {
        File[] files = coverCache.listFiles((dir, name) -> name.endsWith(".jpg"));
        long total = 0;
        if (files != null) for (File file : files) total += file.length();
        return total;
    }

    synchronized long clearTemporary() {
        File[] files = coverCache.listFiles((dir, name) -> name.endsWith(".jpg"));
        if (files != null) for (File file : files) file.delete();
        memory.evictAll();
        return temporaryBytes();
    }

    Uri cachedCoverUri(String address) {
        if (address == null || address.isEmpty()) return null;
        String name = digest(address) + ".jpg";
        File file = new File(directory, name);
        if (!file.isFile()) file = new File(coverCache, name);
        return file.isFile() ? Uri.fromFile(file) : null;
    }

    private Bitmap cover(String address, boolean network, boolean persistent) {
        if (address == null || address.isEmpty()) return null;
        synchronized (coverLocks[address.hashCode() & (coverLocks.length - 1)]) {
            String name = digest(address) + ".jpg";
            File saved = new File(directory, name);
            File temporary = new File(coverCache, name);
            Bitmap image = memory.get(address);
            if (image == null && saved.isFile()) image = BitmapFactory.decodeFile(saved.getPath());
            if (image == null && temporary.isFile()) image = BitmapFactory.decodeFile(temporary.getPath());
            if (temporary.isFile()) temporary.setLastModified(System.currentTimeMillis());
            if (image == null && network) image = fetchCover(address);
            if (image == null) return null;
            try {
                if (persistent && !saved.isFile()) storeCover(saved, image);
                else if (!saved.isFile() && !temporary.isFile()) {
                    coverCache.mkdirs();
                    storeCover(temporary, image);
                    trimCovers();
                }
            } catch (IOException ignored) {
                // A cache write failure can still display the decoded bitmap.
            }
            memory.put(address, image);
            return image;
        }
    }

    private Bitmap fetchCover(String address) {
        try {
            byte[] bytes = Catalog.get(address, 12 * 1024 * 1024);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 840)
                options.inSampleSize *= 2;
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (IOException ignored) {
            return null;
        }
    }

    private synchronized void trimCovers() {
        File[] files = coverCache.listFiles((dir, name) -> name.endsWith(".jpg"));
        if (files == null) return;
        long bytes = 0;
        for (File file : files) bytes += file.length();
        if (bytes <= COVER_CACHE_BYTES) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File file : files) {
            if (bytes <= COVER_CACHE_BYTES) break;
            long size = file.length();
            if (file.delete()) bytes -= size;
        }
    }

    private synchronized void storeCover(File target, Bitmap image) throws IOException {
        File temp = File.createTempFile("cover-", ".tmp", target.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                if (!image.compress(Bitmap.CompressFormat.JPEG, 88, out)) return;
            }
            temp.renameTo(target);
        } finally {
            temp.delete();
        }
    }

    String lyric(String id, boolean localOnly) throws IOException {
        File file = lyricFile(id);
        if (!file.isFile() && !localOnly) cacheLyric(id, Catalog.source(id).lyric());
        return file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
    }

    void cacheLyric(String id, String url) {
        File file = lyricFile(id);
        if (file.isFile()) return;
        File temp = null;
        try {
            byte[] bytes = url.isEmpty() ? new byte[0] : Catalog.get(url, 1024 * 1024);
            temp = File.createTempFile("lyric-", ".tmp", directory);
            Files.write(temp.toPath(), bytes);
            temp.renameTo(file);
        } catch (IOException ignored) {
            // Lyrics are optional and can be fetched on demand.
        } finally {
            if (temp != null) temp.delete();
        }
    }

    private File lyricFile(String id) { return new File(directory, digest(id) + ".lrc"); }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) {
                result.append(Character.forDigit((item & 0xF0) >> 4, 16));
                result.append(Character.forDigit(item & 0x0F, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}

