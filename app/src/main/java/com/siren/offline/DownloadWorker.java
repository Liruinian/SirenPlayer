package com.siren.offline;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.ForegroundInfo;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

public final class DownloadWorker extends Worker {
    private static final String CHANNEL = "downloads";
    private static final Semaphore DOWNLOAD_SLOTS = new Semaphore(2, true);
    private static final Pattern CONTENT_RANGE = Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)");

    private final Library library;
    private final String id;
    private final String token;
    private final String title;
    private final String cover;
    private final Context context;
    private final int notificationId;

    public DownloadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
        this.context = context;
        library = Library.get(context);
        id = getInputData().getString("id");
        token = getInputData().getString("token");
        title = getInputData().getString("title");
        cover = getInputData().getString("cover");
        notificationId = 1000 + (getId().hashCode() & 0x3fffffff);
    }

    static void schedule(Context context, Library.Download item, String title, String cover, boolean replace) {
        Data data = new Data.Builder().putString("id", item.id()).putString("token", item.token())
                .putString("title", title).putString("cover", cover).build();
        NetworkType network = Preferences.of(context).getBoolean(Preferences.UNMETERED_DOWNLOADS, false)
                ? NetworkType.UNMETERED : NetworkType.CONNECTED;
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(DownloadWorker.class)
                .setInputData(data)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(network).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(workName(item.id()), replace ? ExistingWorkPolicy.REPLACE : ExistingWorkPolicy.KEEP, request);
    }

    static void cancel(Context context, String id) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(id));
    }

    private static String workName(String id) { return "siren-download-" + id; }

    @NonNull @Override public Result doWork() {
        if (id == null || token == null) return Result.failure();
        synchronized (token.intern()) {
            return download();
        }
    }

    private Result download() {
        File part = library.part(token);
        File validator = library.validator(token);
        boolean acquired = false;
        try {
            DOWNLOAD_SLOTS.acquire();
            acquired = true;
            if (!library.update(id, token, "running", part.length(), 0, "")) return Result.success();
            setForegroundAsync(notification(part.length(), 0)).get();
            Catalog.Source source = Catalog.source(id);
            try {
                transfer(source, part, validator);
            } catch (ExpiredSource e) {
                source = Catalog.source(id);
                transfer(source, part, validator);
            }
            if (isStopped()) throw new CancellationException();
            String format = AudioFormat.inspect(part);
            Artwork cache = Artwork.get(context);
            cache.cacheCover(cover);
            cache.cacheLyric(id, source.lyric());
            if (isStopped()) throw new CancellationException();
            library.finish(id, token, format, part);
            return Result.success();
        } catch (CancellationException | InterruptedException e) {
            return Result.retry();
        } catch (Exception e) {
            android.util.Log.w("SirenDownload", "Download failed for " + id, e);
            String reason = e.getMessage() == null ? AppLanguage.localized(context).getString(R.string.download_failed) : e.getMessage();
            if (getRunAttemptCount() < 2 && e instanceof IOException) {
                library.update(id, token, "queued", part.length(), 0, reason);
                return Result.retry();
            }
            if (library.update(id, token, "failed", part.length(), 0, reason))
                Telemetry.record(context, Telemetry.DOWNLOAD_ERROR);
            return Result.failure();
        } finally {
            if (acquired) DOWNLOAD_SLOTS.release();
            Library.Download current = library.downloads().get(id);
            if (current == null || !token.equals(current.token())) {
                part.delete();
                validator.delete();
            }
        }
    }

    private void transfer(Catalog.Source source, File part, File validator) throws IOException {
        long offset = part.length();
        String etag = offset > 0 && validator.isFile() ? new String(Files.readAllBytes(validator.toPath()), java.nio.charset.StandardCharsets.UTF_8) : "";
        if (!strongEtag(etag)) offset = 0;
        HttpsURLConnection request = request(source, offset, etag);
        try {
            int status = request.getResponseCode();
            if (status == 401 || status == 403 || status == 404) throw new ExpiredSource(status);
            long total;
            if (offset > 0 && status == 206) {
                total = rangeTotal(request, offset, etag);
                if (total < 0) {
                    request.disconnect();
                    offset = 0;
                    request = request(source, 0, "");
                    status = request.getResponseCode();
                }
            } else {
                total = -1;
            }
            if (offset > 0 && status == 416) {
                request.disconnect();
                offset = 0;
                request = request(source, 0, "");
                status = request.getResponseCode();
            }
            if (status == 200) {
                offset = 0;
                total = request.getContentLengthLong();
            } else if (status != 206 || total < 0) {
                throw new IOException("音源 HTTP " + status);
            }
            String encoding = request.getHeaderField("Content-Encoding");
            if (encoding != null && !encoding.equalsIgnoreCase("identity"))
                throw new IOException("音源返回了意外的传输编码");
            long available = new android.os.StatFs(part.getParent()).getAvailableBytes();
            if (total > 0 && total - offset > available + (offset == 0 ? part.length() : 0)) {
                throw new IOException("设备存储空间不足");
            }
            android.util.Log.i("SirenDownload", "Transfer " + id + ", offset=" + offset + ", total=" + total);
            writeBody(request, part, validator, offset, total);
        } finally {
            request.disconnect();
        }
    }

    private HttpsURLConnection request(Catalog.Source source, long offset, String etag) throws IOException {
        HttpsURLConnection request = Catalog.connect(source.audio().toString());
        request.setRequestProperty("Accept-Encoding", "identity");
        if (offset > 0) {
            request.setRequestProperty("Range", "bytes=" + offset + "-");
            request.setRequestProperty("If-Range", etag);
        }
        return request;
    }

    private static long rangeTotal(HttpsURLConnection request, long offset, String etag) {
        String range = request.getHeaderField("Content-Range");
        if (range == null || !etag.equals(request.getHeaderField("ETag"))) return -1;
        Matcher match = CONTENT_RANGE.matcher(range);
        if (!match.matches()) return -1;
        try {
            long start = Long.parseLong(match.group(1));
            long end = Long.parseLong(match.group(2));
            long total = Long.parseLong(match.group(3));
            long length = request.getContentLengthLong();
            return start == offset && end == total - 1 && total > offset
                    && (length < 0 || length == total - offset) ? total : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void writeBody(HttpsURLConnection request, File part, File validator,
                           long offset, long total) throws IOException {
        String etag = request.getHeaderField("ETag");
        long written = offset;
        long lastUpdate = 0;
        try (InputStream input = request.getInputStream();
             RandomAccessFile output = new RandomAccessFile(part, "rw")) {
            output.setLength(offset);
            output.seek(offset);
            if (strongEtag(etag)) Files.write(validator.toPath(), etag.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            else validator.delete();
            byte[] bytes = new byte[64 * 1024];
            int count;
            while ((count = input.read(bytes)) != -1) {
                if (isStopped()) throw new CancellationException();
                output.write(bytes, 0, count);
                written += count;
                long now = SystemClock.elapsedRealtime();
                if (now - lastUpdate >= 500) {
                    if (!library.update(id, token, "running", written, total, ""))
                        throw new CancellationException();
                    setForegroundAsync(notification(written, total));
                    lastUpdate = now;
                }
            }
            if (written <= 0 || (total >= 0 && written != total)) throw new IOException("音源传输不完整");
            output.getFD().sync();
        }
    }

    private static boolean strongEtag(String etag) {
        return etag != null && etag.length() > 2 && etag.startsWith("\"") && etag.endsWith("\"");
    }

    private ForegroundInfo notification(long bytes, long total) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, AppLanguage.localized(context).getString(R.string.original_audio_downloads),
                NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class)
                .putExtra("offline", true), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_siren)
                .setContentTitle(title)
                .setContentText(AppLanguage.localized(context).getString(R.string.saving_the_original_audio))
                .setContentIntent(open)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setProgress(100, total > 0 ? (int) Math.min(100, bytes * 100 / total) : 0, total <= 0)
                .build();
        return new ForegroundInfo(notificationId, notification,
                Build.VERSION.SDK_INT >= 29 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC : 0);
    }

    private static final class ExpiredSource extends IOException {
        ExpiredSource(int status) { super("音源地址需刷新，HTTP " + status); }
    }
}



