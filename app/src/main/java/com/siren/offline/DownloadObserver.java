package com.siren.offline;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

/** One snapshot per visible session, followed by coalesced changes in write order. */
final class DownloadObserver {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService reader = Executors.newSingleThreadExecutor();
    private final Library library;
    private final BiConsumer<Map<String, Library.Download>, List<Catalog.Track>> sink;
    private final Set<String> pending = new HashSet<>();
    private long orderVersion; // accessed only on the reader thread
    private final Runnable flush = this::flush;
    private final Library.DownloadListener listener = id -> main.post(() -> changed(id));
    private boolean active;
    private int generation;

    DownloadObserver(Library library, BiConsumer<Map<String, Library.Download>, List<Catalog.Track>> sink) {
        this.library = library;
        this.sink = sink;
    }

    void start() {
        int session = ++generation;
        active = true;
        library.addDownloadListener(listener);
        reader.execute(() -> snapshot(session, true));
    }

    void refresh() {
        if (!active) return;
        int session = generation;
        reader.execute(() -> snapshot(session, false));
    }

    private void snapshot(int session, boolean validate) {
        // Read the revision first so a concurrent insertion cannot be missed.
        orderVersion = library.downloadOrderVersion();
        Library.OfflineSnapshot view = library.offlineSnapshot();
        // The UI takes ownership of items. Keep a separate list for file checks.
        List<Library.Download> files = validate ? new ArrayList<>(view.items().values()) : null;
        main.post(() -> {
            if (generation == session) sink.accept(view.items(), view.tracks());
        });
        if (files != null) library.checkFiles(files);
    }

    private void changed(String id) {
        if (!active) return;
        if (pending.isEmpty()) main.postDelayed(flush, 60);
        pending.add(id);
    }

    private void flush() {
        int session = generation;
        Set<String> ids = new HashSet<>(pending);
        pending.clear();
        reader.execute(() -> {
            if (orderVersion != library.downloadOrderVersion()) {
                snapshot(session, false);
                return;
            }
            Map<String, Library.Download> changes = new HashMap<>();
            for (String id : ids) {
                Library.Download item = library.download(id);
                if (item == null) {
                    snapshot(session, false);
                    return;
                }
                changes.put(id, item);
            }
            main.post(() -> {
                if (generation == session) sink.accept(changes, null);
            });
        });
    }

    void stop() {
        generation++;
        active = false;
        library.removeDownloadListener(listener);
        main.removeCallbacks(flush);
        pending.clear();
    }

    void close() {
        stop();
        reader.shutdown();
    }
}
