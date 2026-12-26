package com.siren.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.Operation;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.LinkedHashSet;
import java.util.List;

/** Expands an album independently of any Activity, including when the device is offline. */
public final class AlbumBatchWorker extends Worker {
    static final String TAG = "siren-album-batch";
    private static final String ALBUM = "album";

    public AlbumBatchWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    static void schedule(Context context, List<String> albums) {
        WorkManager work = WorkManager.getInstance(context);
        // Never serialize the selection into a single WorkManager Data object.
        for (String id : new LinkedHashSet<>(albums)) {
            OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(AlbumBatchWorker.class)
                    .setInputData(new Data.Builder().putString(ALBUM, id).build())
                    .addTag(TAG).build();
            work.enqueueUniqueWork("siren-album-" + id, ExistingWorkPolicy.KEEP, request);
        }
    }

    @NonNull @Override public Result doWork() {
        String album = getInputData().getString(ALBUM);
        if (album == null || album.isEmpty()) return Result.failure();
        Context context = getApplicationContext();
        Library library = Library.get(context);
        String batch = getId().toString();
        try {
            long revision = library.catalogRevision();
            List<Library.PendingDownload> pending = library.enqueueAlbum(album, batch);
            if (pending == null) {
                ConnectivityManager network = context.getSystemService(ConnectivityManager.class);
                if (network == null || network.getActiveNetwork() == null) return Result.retry();
                Catalog.Detail detail = Catalog.albumDetail(album);
                if (isStopped()) return Result.retry();
                if (!album.equals(detail.album().id())) return failure(library, album);
                if (!library.saveDetail(detail, revision)) return Result.retry();
                pending = library.enqueueAlbum(album, batch);
                if (pending == null) return failure(library, album);
            }

            for (Library.PendingDownload row : pending) {
                if (isStopped()) return Result.retry();
                Operation submitted;
                synchronized (library) {
                    Library.Download item = library.download(row.download().id());
                    if (item == null || !item.active() || !item.token().equals(row.download().token())) continue;
                    submitted = DownloadWorker.schedule(context, item, row.title(), row.cover(), false);
                }
                // Wait only for durable scheduling, never for network transfer.
                submitted.getResult().get();
            }
            return Result.success();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.retry();
        } catch (Exception e) {
            android.util.Log.w(TAG, "Cannot prepare album " + album, e);
            return getRunAttemptCount() < 2 ? Result.retry() : failure(library, album);
        }
    }

    private Result failure(Library library, String album) {
        Context context = AppLanguage.localized(getApplicationContext());
        Catalog.Album entry = library.albums().get(album);
        String title = entry == null ? album : entry.name();
        String text = title + " · " + context.getString(R.string.could_not_load_the_album_tap_refresh);
        new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(context, text, Toast.LENGTH_LONG).show());
        return Result.failure();
    }
}
