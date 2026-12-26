package com.siren.offline;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArraySet;

final class Library extends SQLiteOpenHelper {
    record LoopStat(String label, long count) {}
    interface DownloadListener { void onDownloadChanged(String id); }
    record PendingDownload(Download download, String title, String cover) {}

    record Download(String id, String token, String state, long bytes, long total,
                    String format, String error) {
        boolean active() { return state.equals("queued") || state.equals("running"); }
        boolean ready() { return state.equals("ready"); }
    }

    private static Library instance;
    private final File audioDirectory;
    private final Set<DownloadListener> listeners = new CopyOnWriteArraySet<>();
    private final Object catalogLock = new Object();
    private long revision;
    // All membership writes are synchronized. Progress and checkpoint changes
    // leave the order alone, but a manual retry reuses the token and moves up.
    private volatile long downloadOrderVersion;

    long downloadOrderVersion() { return downloadOrderVersion; }

    static synchronized Library get(Context context) {
        if (instance == null) instance = new Library(context.getApplicationContext());
        return instance;
    }

    private Library(Context context) {
        super(context, "siren.db", null, 4);
        audioDirectory = new File(context.getFilesDir(), "audio");
        audioDirectory.mkdirs();
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE albums (id TEXT PRIMARY KEY, name TEXT NOT NULL, artist TEXT NOT NULL, "
                + "cover TEXT NOT NULL, intro TEXT NOT NULL, position INTEGER DEFAULT -1, detailed INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE tracks (id TEXT PRIMARY KEY, album TEXT NOT NULL, name TEXT NOT NULL, "
                + "artist TEXT NOT NULL, position INTEGER DEFAULT -1)");
        db.execSQL("CREATE TABLE album_tracks (album TEXT NOT NULL, track TEXT NOT NULL, "
                + "position INTEGER NOT NULL, PRIMARY KEY(album, track))");
        db.execSQL("CREATE INDEX tracks_album ON tracks(album, position)");
        db.execSQL("CREATE TABLE downloads (id TEXT PRIMARY KEY, token TEXT NOT NULL, state TEXT NOT NULL, "
                + "bytes INTEGER NOT NULL DEFAULT 0, total INTEGER NOT NULL DEFAULT 0, "
                + "format TEXT NOT NULL DEFAULT '', error TEXT NOT NULL DEFAULT '', created INTEGER NOT NULL)");
        createFavorites(db);
        createLoopStats(db);
        addBatchColumns(db);
    }

    private void createFavorites(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE favorites (track TEXT PRIMARY KEY, created INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createFavorites(db);
        if (oldVersion < 3) createLoopStats(db);
        if (oldVersion < 4) {
            addBatchColumns(db);
            invalidateChangedDetails(db);
        }
    }

    private void addBatchColumns(SQLiteDatabase db) {
        // A retried expansion must not recreate rows the user has already cancelled.
        db.execSQL("ALTER TABLE albums ADD COLUMN last_batch TEXT");
        db.execSQL("ALTER TABLE downloads ADD COLUMN batch TEXT");
        db.execSQL("CREATE INDEX downloads_batch ON downloads(batch)");
    }

    private void createLoopStats(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE loop_stats (track TEXT PRIMARY KEY, count INTEGER NOT NULL)");
    }

    void recordLoop(String id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR IGNORE INTO loop_stats(track,count) VALUES(?,0)", new Object[]{id});
            db.execSQL("UPDATE loop_stats SET count=count+1 WHERE track=?", new Object[]{id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<LoopStat> loopStats() {
        List<LoopStat> stats = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT COALESCE(t.name,s.track),s.count FROM loop_stats s "
                        + "LEFT JOIN tracks t ON s.track=t.id ORDER BY s.count DESC,s.track", null)) {
            while (rows.moveToNext()) stats.add(new LoopStat(rows.getString(0), rows.getLong(1)));
        }
        return stats;
    }

    void clearLoopStats() {
        getWritableDatabase().delete("loop_stats", null, null);
    }

    Set<String> favoriteIds() {
        Set<String> ids = new LinkedHashSet<>();
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT track FROM favorites", null)) {
            while (rows.moveToNext()) ids.add(rows.getString(0));
        }
        return ids;
    }

    List<Catalog.Track> favorites() {
        return readTracks("SELECT t.id,t.album,t.name,t.artist FROM favorites f JOIN tracks t "
                + "ON f.track=t.id ORDER BY f.created DESC,f.rowid DESC", null);
    }

    void setFavorite(List<String> ids, boolean favorite) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            for (String id : ids) {
                if (favorite) db.execSQL("INSERT OR IGNORE INTO favorites(track,created) VALUES(?,?)",
                        new Object[]{id, now});
                else db.delete("favorites", "track=?", new String[]{id});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void saveCatalog(List<Catalog.Album> albums, List<Catalog.Track> tracks) {
        synchronized (catalogLock) {
            writeCatalog(albums, tracks);
            revision++;
        }
    }

    long catalogRevision() {
        synchronized (catalogLock) {
            return revision;
        }
    }

    private void writeCatalog(List<Catalog.Album> albums, List<Catalog.Track> tracks) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE albums SET position=-1");
            db.execSQL("UPDATE tracks SET position=-1");
            int position = 0;
            for (Catalog.Album album : albums) {
                db.execSQL("INSERT OR IGNORE INTO albums(id,name,artist,cover,intro) VALUES(?,?,?,?,?)",
                        new Object[]{album.id(), album.name(), album.artist(), album.cover(), album.intro()});
                db.execSQL("UPDATE albums SET name=?,artist=?,cover=?,position=? WHERE id=?",
                        new Object[]{album.name(), album.artist(), album.cover(), position++, album.id()});
            }
            position = 0;
            for (Catalog.Track track : tracks) {
                saveTrack(db, track);
                db.execSQL("UPDATE tracks SET position=? WHERE id=?", new Object[]{position++, track.id()});
            }
            invalidateChangedDetails(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void invalidateChangedDetails(SQLiteDatabase db) {
        // Keep a known official order only when it still describes this catalog.
        // Historical track rows are referenced by downloads, favorites and stats.
        db.execSQL("UPDATE albums SET detailed=0 WHERE detailed=1 AND ("
                + "EXISTS (SELECT 1 FROM album_tracks a LEFT JOIN tracks t ON t.id=a.track "
                + "WHERE a.album=albums.id AND (t.id IS NULL OR t.position<0 OR t.album<>a.album)) "
                + "OR EXISTS (SELECT 1 FROM tracks t WHERE t.album=albums.id AND t.position>=0 "
                + "AND NOT EXISTS (SELECT 1 FROM album_tracks a WHERE a.album=albums.id AND a.track=t.id)))");
        db.execSQL("DELETE FROM album_tracks WHERE album IN (SELECT id FROM albums WHERE detailed=0)");
    }

    boolean saveDetail(Catalog.Detail detail, long expectedRevision) {
        synchronized (catalogLock) {
            if (expectedRevision != revision) return false;
            writeDetail(detail);
            return true;
        }
    }

    void saveDetail(Catalog.Detail detail) {
        synchronized (catalogLock) {
            writeDetail(detail);
        }
    }

    private void writeDetail(Catalog.Detail detail) {
        SQLiteDatabase db = getWritableDatabase();
        Catalog.Album album = detail.album();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR IGNORE INTO albums(id,name,artist,cover,intro) VALUES(?,?,?,?,?)",
                    new Object[]{album.id(), album.name(), album.artist(), album.cover(), album.intro()});
            db.execSQL("UPDATE albums SET intro=?,detailed=1 WHERE id=?", new Object[]{album.intro(), album.id()});
            db.delete("album_tracks", "album=?", new String[]{album.id()});
            int position = 0;
            for (Catalog.Track track : detail.tracks()) {
                saveTrack(db, track);
                db.execSQL("INSERT OR IGNORE INTO album_tracks(album,track,position) VALUES(?,?,?)",
                        new Object[]{album.id(), track.id(), position++});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void saveTrack(SQLiteDatabase db, Catalog.Track track) {
        db.execSQL("INSERT OR IGNORE INTO tracks(id,album,name,artist) VALUES(?,?,?,?)",
                new Object[]{track.id(), track.albumId(), track.name(), track.artist()});
        db.execSQL("UPDATE tracks SET album=?,name=?,artist=CASE WHEN ?='' THEN artist ELSE ? END WHERE id=?",
                new Object[]{track.albumId(), track.name(), track.artist(), track.artist(), track.id()});
    }

    Map<String, Catalog.Album> albums() {
        Map<String, Catalog.Album> result = new LinkedHashMap<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT id,name,artist,cover,intro FROM albums ORDER BY position<0,position,id", null)) {
            while (rows.moveToNext()) {
                Catalog.Album album = new Catalog.Album(rows.getString(0), rows.getString(1),
                        rows.getString(2), rows.getString(3), rows.getString(4));
                result.put(album.id(), album);
            }
        }
        return result;
    }

    List<Catalog.Album> currentAlbums(Map<String, Catalog.Album> all) {
        List<Catalog.Album> result = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT id FROM albums WHERE position>=0 ORDER BY position", null)) {
            while (rows.moveToNext()) {
                Catalog.Album album = all.get(rows.getString(0));
                if (album != null) result.add(album);
            }
        }
        return result;
    }

    List<Catalog.Track> tracks(String albumId, boolean offline) {
        String fields = "SELECT t.id,t.album,t.name,t.artist FROM tracks t ";
        if (offline) return readTracks(fields + "JOIN downloads d ON d.id=t.id ORDER BY d.created DESC,t.id", null);
        if (albumId == null) return readTracks(fields + "WHERE t.position>=0 ORDER BY t.position", null);
        List<Catalog.Track> ordered = readTracks(fields + "JOIN album_tracks a ON a.track=t.id "
                + "WHERE a.album=? ORDER BY a.position", new String[]{albumId});
        return ordered.isEmpty()
                ? readTracks(fields + "WHERE t.album=? AND t.position>=0 ORDER BY t.position", new String[]{albumId})
                : ordered;
    }

    private List<Catalog.Track> readTracks(String sql, String[] args) {
        List<Catalog.Track> result = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(sql, args)) {
            while (rows.moveToNext()) {
                result.add(new Catalog.Track(rows.getString(0), rows.getString(1),
                        rows.getString(2), rows.getString(3)));
            }
        }
        return result;
    }

    record OfflineSnapshot(Map<String, Download> items, List<Catalog.Track> tracks) {}

    OfflineSnapshot offlineSnapshot() {
        Map<String, Download> items = new LinkedHashMap<>();
        List<Catalog.Track> tracks = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT d.id,d.token,d.state,d.bytes,d.total,d.format,d.error,t.id,t.album,t.name,t.artist "
                        + "FROM downloads d LEFT JOIN tracks t ON t.id=d.id ORDER BY d.created DESC,d.id", null)) {
            while (rows.moveToNext()) {
                String id = rows.getString(0);
                items.put(id, new Download(id, rows.getString(1), rows.getString(2), rows.getLong(3),
                        rows.getLong(4), rows.getString(5), rows.getString(6)));
                if (!rows.isNull(7))
                    tracks.add(new Catalog.Track(id, rows.getString(8), rows.getString(9), rows.getString(10)));
            }
        }
        return new OfflineSnapshot(items, tracks);
    }

    Map<String, Download> downloads() {
        Map<String, Download> result = new LinkedHashMap<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT id,token,state,bytes,total,format,error FROM downloads", null)) {
            while (rows.moveToNext()) {
                Download download = new Download(rows.getString(0), rows.getString(1), rows.getString(2),
                        rows.getLong(3), rows.getLong(4), rows.getString(5), rows.getString(6));
                result.put(download.id(), download);
            }
        }
        return result;
    }

    void addDownloadListener(DownloadListener listener) { listeners.add(listener); }

    void removeDownloadListener(DownloadListener listener) { listeners.remove(listener); }

    private void changed(String id) {
        for (DownloadListener listener : listeners) listener.onDownloadChanged(id);
    }

    Download download(String id) {
        try (Cursor row = getReadableDatabase().rawQuery(
                "SELECT token,state,bytes,total,format,error FROM downloads WHERE id=?", new String[]{id})) {
            if (!row.moveToFirst()) return null;
            return new Download(id, row.getString(0), row.getString(1), row.getLong(2),
                    row.getLong(3), row.getString(4), row.getString(5));
        }
    }

    synchronized Download enqueue(String id) {
        Download item = enqueue(id, null);
        if (item != null) {
            downloadOrderVersion++;
            changed(id);
        }
        return item;
    }

    private Download enqueue(String id, String batch) {
        Download previous = download(id);
        if (previous != null && (previous.active() || hasLocal(previous))) return null;
        String token = previous == null || previous.ready() ? UUID.randomUUID().toString() : previous.token();
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("token", token);
        values.put("state", "queued");
        values.put("batch", batch);
        values.put("created", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("downloads", null, values, SQLiteDatabase.CONFLICT_REPLACE);
        return new Download(id, token, "queued", 0, 0, "", "");
    }

    // null means there is no local track list. An empty list is a successful no-op.
    synchronized List<PendingDownload> enqueueAlbum(String album, String batch) {
        SQLiteDatabase db = getWritableDatabase();
        List<String> inserted = new ArrayList<>();
        List<PendingDownload> pending = new ArrayList<>();
        db.beginTransaction();
        try {
            boolean replay;
            try (Cursor row = db.rawQuery("SELECT last_batch FROM albums WHERE id=?", new String[]{album})) {
                if (!row.moveToFirst()) return null;
                replay = batch.equals(row.getString(0));
            }
            if (!replay) {
                List<Catalog.Track> tracks = tracks(album, false);
                if (tracks.isEmpty()) return null;
                for (Catalog.Track track : tracks) {
                    if (enqueue(track.id(), batch) != null) inserted.add(track.id());
                }
                db.execSQL("UPDATE albums SET last_batch=? WHERE id=?", new Object[]{batch, album});
            }
            // After process death, resume scheduling only the surviving rows of this
            // exact request. Never re-add cancelled downloads or restart a manual retry.
            try (Cursor rows = db.rawQuery("SELECT d.id,d.token,d.state,d.bytes,d.total,d.format,d.error,"
                    + "t.name,COALESCE(a.cover,'') FROM downloads d JOIN tracks t ON t.id=d.id "
                    + "LEFT JOIN albums a ON a.id=t.album WHERE d.batch=? AND d.state IN ('queued','running') "
                    + "ORDER BY d.rowid", new String[]{batch})) {
                while (rows.moveToNext()) {
                    Download item = new Download(rows.getString(0), rows.getString(1), rows.getString(2),
                            rows.getLong(3), rows.getLong(4), rows.getString(5), rows.getString(6));
                    pending.add(new PendingDownload(item, rows.getString(7), rows.getString(8)));
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (!inserted.isEmpty()) downloadOrderVersion++;
        for (String id : inserted) changed(id);
        return pending;
    }

    synchronized boolean update(String id, String token, String state, long bytes, long total, String error) {
        ContentValues values = new ContentValues();
        values.put("state", state);
        values.put("bytes", bytes);
        values.put("total", total);
        values.put("error", error);
        boolean updated = getWritableDatabase().update("downloads", values,
                "id=? AND token=? AND state IN ('queued','running')", new String[]{id, token}) == 1;
        if (updated) changed(id);
        return updated;
    }

    synchronized void finish(String id, String token, String format, File part) throws IOException {
        Download current = download(id);
        if (current == null || !current.active() || !current.token().equals(token)) return;
        File audio = audioFile(id, format);
        long length = part.length();
        if (!part.renameTo(audio)) throw new IOException("无法写入离线文件");
        ContentValues values = new ContentValues();
        values.put("state", "ready");
        values.put("bytes", length);
        values.put("total", length);
        values.put("format", format);
        values.put("error", "");
        getWritableDatabase().update("downloads", values, "id=? AND token=?", new String[]{id, token});
        validator(token).delete();
        changed(id);
    }

    synchronized void remove(String id) throws IOException {
        Download current = download(id);
        if (current == null) return;
        if (current.ready()) {
            File file = audioFile(id, current.format());
            if (file.exists() && !file.delete()) throw new IOException("无法删除离线文件");
        }
        getWritableDatabase().delete("downloads", "id=?", new String[]{id});
        downloadOrderVersion++;
        part(current.token()).delete();
        validator(current.token()).delete();
        changed(id);
    }

    void checkFiles() { checkFiles(downloads().values()); }

    void checkFiles(Iterable<Download> items) {
        ContentValues missing = new ContentValues();
        missing.put("state", "failed");
        missing.put("format", "");
        missing.put("bytes", 0);
        missing.put("total", 0);
        missing.put("error", "离线文件已丢失");
        for (Download item : items) {
            if (!item.ready() || hasLocal(item)) continue;
            // Do not hold SQLiteOpenHelper's monitor during the whole file scan.
            synchronized (this) {
                if (!item.equals(download(item.id())) || hasLocal(item)) continue;
                audioFile(item.id(), item.format()).delete();
                getWritableDatabase().update("downloads", missing, "id=?", new String[]{item.id()});
                changed(item.id());
            }
        }
    }

    synchronized File local(String id) {
        Download item = download(id);
        return hasLocal(item) ? audioFile(id, item.format()) : null;
    }

    boolean hasLocal(Download item) {
        if (item == null || !item.ready() || item.bytes() <= 0) return false;
        File file = audioFile(item.id(), item.format());
        return file.isFile() && file.length() == item.bytes();
    }

    boolean hasReadyFiles() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM downloads WHERE state='ready' LIMIT 1", null)) {
            return c.moveToFirst();
        }
    }

    File part(String token) { return new File(audioDirectory, token + ".part"); }
    File validator(String token) { return new File(audioDirectory, token + ".resume"); }

    private File audioFile(String id, String format) {
        return new File(audioDirectory, android.net.Uri.encode(id) + "." + AudioFormat.extension(format));
    }
}
