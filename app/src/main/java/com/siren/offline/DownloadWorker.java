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
import androidx.work.Operation;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public final class DownloadWorker extends Worker {
    private static final String CHANNEL = "downloads";
    private static final Semaphore DOWNLOAD_SLOTS = new Semaphore(2, true);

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

    static Operation schedule(Context context, Library.Download item, String title, String cover, boolean replace) {
        Data data = new Data.Builder().putString("id", item.id()).putString("token", item.token())
                .putString("title", title).putString("cover", cover).build();
        NetworkType network = Preferences.of(context).getBoolean(Preferences.UNMETERED_DOWNLOADS, false)
                ? NetworkType.UNMETERED : NetworkType.CONNECTED;
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(DownloadWorker.class)
                .setInputData(data)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(network).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
                .build();
        return WorkManager.getInstance(context).enqueueUniqueWork(workName(item.id()),
                replace ? ExistingWorkPolicy.REPLACE : ExistingWorkPolicy.KEEP, request);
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
            } catch (ResumableTransfer.ExpiredSource e) {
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
            Library.Download current = library.download(id);
            if (current == null || !token.equals(current.token())) {
                part.delete();
                validator.delete();
            }
        }
    }

    private long lastProgressMs;

    private void transfer(Catalog.Source source, File part, File validator) throws IOException {
        lastProgressMs = 0;
        ResumableTransfer.download(() -> Catalog.connect(source.audio().toString()), part, validator,
                new android.os.StatFs(part.getParent()).getAvailableBytes(), (written, total) -> {
                    if (isStopped()) throw new CancellationException();
                    long now = SystemClock.elapsedRealtime();
                    if (lastProgressMs == 0 || now - lastProgressMs >= 500) {
                        if (!library.update(id, token, "running", written, total, ""))
                            throw new CancellationException();
                        setForegroundAsync(notification(written, total));
                        lastProgressMs = now;
                    }
                });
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
}
