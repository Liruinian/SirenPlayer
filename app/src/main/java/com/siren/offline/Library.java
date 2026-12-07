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

final class Library extends SQLiteOpenHelper {
    record LoopStat(String label, long count) {}

    record Download(String id, String token, String state, long bytes, long total,
                    String format, String error) {
        boolean active() { return state.equals("queued") || state.equals("running"); }
        boolean ready() { return state.equals("ready"); }
    }

    private static Library instance;
    private final File audioDirectory;

    static synchronized Library get(Context context) {
        if (instance == null) instance = new Library(context.getApplicationContext());
        return instance;
    }

    private Library(Context context) {
        super(context, "siren.db", null, 3);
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
    }

    private void createFavorites(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE favorites (track TEXT PRIMARY KEY, created INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createFavorites(db);
        if (oldVersion < 3) createLoopStats(db);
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
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void saveDetail(Catalog.Detail detail) {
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

    private Download download(String id) {
        try (Cursor row = getReadableDatabase().rawQuery(
                "SELECT token,state,bytes,total,format,error FROM downloads WHERE id=?", new String[]{id})) {
            if (!row.moveToFirst()) return null;
            return new Download(id, row.getString(0), row.getString(1), row.getLong(2),
                    row.getLong(3), row.getString(4), row.getString(5));
        }
    }

    synchronized Download enqueue(String id) {
        Download previous = download(id);
        if (previous != null && (previous.active() || local(id) != null)) return null;
        String token = previous == null || previous.ready() ? UUID.randomUUID().toString() : previous.token();
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("token", token);
        values.put("state", "queued");
        values.put("created", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("downloads", null, values, SQLiteDatabase.CONFLICT_REPLACE);
        return download(id);
    }

    synchronized boolean update(String id, String token, String state, long bytes, long total, String error) {
        ContentValues values = new ContentValues();
        values.put("state", state);
        values.put("bytes", bytes);
        values.put("total", total);
        values.put("error", error);
        return getWritableDatabase().update("downloads", values,
                "id=? AND token=? AND state IN ('queued','running')", new String[]{id, token}) == 1;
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
    }

    synchronized void remove(String id) throws IOException {
        Download current = download(id);
        if (current == null) return;
        if (current.ready()) {
            File file = audioFile(id, current.format());
            if (file.exists() && !file.delete()) throw new IOException("无法删除离线文件");
        }
        getWritableDatabase().delete("downloads", "id=?", new String[]{id});
        part(current.token()).delete();
        validator(current.token()).delete();
    }

    synchronized void checkFiles() {
        ContentValues missing = new ContentValues();
        missing.put("state", "failed");
        missing.put("format", "");
        missing.put("bytes", 0);
        missing.put("total", 0);
        missing.put("error", "离线文件已丢失");
        for (Download item : downloads().values()) {
            if (item.ready() && local(item.id()) == null) {
                audioFile(item.id(), item.format()).delete();
                getWritableDatabase().update("downloads", missing, "id=?", new String[]{item.id()});
            }
        }
    }

    synchronized File local(String id) {
        Download item = download(id);
        if (item == null || !item.ready()) return null;
        File file = audioFile(id, item.format());
        return file.isFile() && file.length() > 0 && file.length() == item.bytes() ? file : null;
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

