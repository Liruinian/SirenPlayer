package com.siren.offline;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
final class PlaybackCache {
    record Usage(long bytes, long inUse) {}

    private static PlaybackCache instance;
    private final SimpleCache cache;
    private final Map<String, Integer> readers = new HashMap<>();

    static synchronized PlaybackCache get(Context context) {
        if (instance == null) instance = new PlaybackCache(context.getApplicationContext());
        return instance;
    }

    private PlaybackCache(Context context) {
        cache = new SimpleCache(new File(context.getCacheDir(), "stream"),
                new LeastRecentlyUsedCacheEvictor(512L * 1024 * 1024),
                new StandaloneDatabaseProvider(context));
    }

    DataSource.Factory factory(DataSource.Factory upstream) {
        CacheDataSource.Factory factory = new CacheDataSource.Factory().setCache(cache)
                .setUpstreamDataSourceFactory(upstream)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
        return () -> new ProtectedSource(factory.createDataSource());
    }

    synchronized Usage usage() {
        long inUse = 0;
        for (String key : readers.keySet()) {
            for (var span : cache.getCachedSpans(key)) inUse += span.length;
        }
        return new Usage(cache.getCacheSpace(), inUse);
    }

    synchronized Usage clear() {
        for (String key : cache.getKeys()) {
            if (!readers.containsKey(key)) cache.removeResource(key);
        }
        return usage();
    }

    private synchronized void retain(String key) {
        readers.put(key, readers.getOrDefault(key, 0) + 1);
    }

    private synchronized void release(String key) {
        int count = readers.getOrDefault(key, 0);
        if (count <= 1) readers.remove(key);
        else readers.put(key, count - 1);
    }

    private final class ProtectedSource implements DataSource {
        private final DataSource delegate;
        private String key;

        ProtectedSource(DataSource delegate) { this.delegate = delegate; }

        @Override public long open(DataSpec spec) throws IOException {
            key = spec.key == null ? spec.uri.toString() : spec.key;
            retain(key);
            return delegate.open(spec);
        }

        @Override public int read(byte[] buffer, int offset, int length) throws IOException {
            return delegate.read(buffer, offset, length);
        }

        @Override public void close() throws IOException {
            try {
                delegate.close();
            } finally {
                if (key != null) {
                    release(key);
                    key = null;
                }
            }
        }

        @Override public Uri getUri() { return delegate.getUri(); }
        @Override public Map<String, List<String>> getResponseHeaders() { return delegate.getResponseHeaders(); }
        @Override public void addTransferListener(TransferListener listener) { delegate.addTransferListener(listener); }
    }
}

