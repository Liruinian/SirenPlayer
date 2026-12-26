package com.siren.offline;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LibraryRegressionTest {
    private File root;
    private Context isolated;
    private Library library;

    @Before public void setUp() throws Exception {
        Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        root = Files.createTempDirectory(target.getCacheDir().toPath(), "library-test-").toFile();
        isolated = new ContextWrapper(target) {
            @Override public File getFilesDir() { return root; }
            @Override public File getDatabasePath(String name) { return new File(root, name); }
            @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                    SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler handler) {
                return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(), factory, handler);
            }
            @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                    SQLiteDatabase.CursorFactory factory) {
                return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory);
            }
        };
        // Never replace Library.get() or touch the running app's database / audio.
        library = openLibrary();
    }

    private Library openLibrary() throws Exception {
        Constructor<Library> constructor = Library.class.getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        return constructor.newInstance(isolated);
    }

    @After public void tearDown() {
        if (library != null) library.close();
        if (root != null) deleteTestFiles(root);
    }

    private static void deleteTestFiles(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTestFiles(child);
        assertTrue(file.toString(), file.delete());
    }

    private static Catalog.Album album(String id) {
        return new Catalog.Album(id, id, "artist", "", "");
    }

    private static Catalog.Track track(String album, String id) {
        return new Catalog.Track(id, album, id, "artist");
    }

    private void finish(Library.Download item) throws Exception {
        // Only storage identity and length matter here. No media transfer or playback.
        File part = library.part(item.token());
        Files.write(part.toPath(), new byte[]{1, 2, 3, 4});
        library.finish(item.id(), item.token(), "MP3", part);
    }

    @Test public void refreshedMembersReplaceOldOrderButPreserveHistoryAndOtherAlbums() throws Exception {
        Catalog.Album a = album("A"), b = album("B");
        Catalog.Track a1 = track("A", "A1"), a2 = track("A", "A2"), a3 = track("A", "A3");
        Catalog.Track b1 = track("B", "B1"), b2 = track("B", "B2");
        List<Catalog.Album> albums = Arrays.asList(a, b);
        library.saveCatalog(albums, Arrays.asList(a1, a2, b1, b2));
        Catalog.Detail old = new Catalog.Detail(a, Arrays.asList(a2, a1));
        library.saveDetail(old);
        library.saveDetail(new Catalog.Detail(b, Arrays.asList(b2, b1)));
        library.setFavorite(Collections.singletonList("A2"), true);
        finish(library.enqueue("A2"));
        long staleRevision = library.catalogRevision();

        library.saveCatalog(albums, Arrays.asList(a1, a3, b1, b2));
        assertFalse(library.saveDetail(old, staleRevision));
        assertEquals(Arrays.asList(a1, a3), library.tracks("A", false));
        assertEquals(Arrays.asList(b2, b1), library.tracks("B", false));
        assertEquals(Collections.singletonList(a2), library.favorites());
        assertEquals(Collections.singletonList(a2), library.tracks(null, true));
        assertNotNull(library.local("A2"));
        List<Library.PendingDownload> jobs = library.enqueueAlbum("A", "current");
        assertEquals(2, jobs.size());
        assertEquals("A1", jobs.get(0).download().id());
        assertEquals("A3", jobs.get(1).download().id());
        assertTrue(library.saveDetail(new Catalog.Detail(a, Arrays.asList(a3, a1)), library.catalogRevision()));
        assertEquals(Arrays.asList(a3, a1), library.tracks("A", false));
    }

    @Test public void batchReplayAfterReopenSkipsCancelledReadyAndAlreadyActiveRows() throws Exception {
        library.saveCatalog(Collections.singletonList(album("A")),
                Arrays.asList(track("A", "A1"), track("A", "A2"), track("A", "A3")));
        finish(library.enqueue("A1"));
        Library.Download manual = library.enqueue("A2");
        List<Library.PendingDownload> jobs = library.enqueueAlbum("A", "batch");
        assertEquals(1, jobs.size());
        Library.Download queued = jobs.get(0).download();
        assertEquals("A3", queued.id());

        library.close();
        library = openLibrary();
        assertEquals(jobs, library.enqueueAlbum("A", "batch"));
        library.remove("A3");
        assertTrue(library.enqueueAlbum("A", "batch").isEmpty());
        assertNull(library.download("A3"));
        assertTrue(library.hasLocal(library.download("A1")));
        assertEquals(manual, library.download("A2"));
        List<Library.PendingDownload> next = library.enqueueAlbum("A", "explicit-retry");
        assertEquals(1, next.size());
        assertNotEquals(queued.token(), next.get(0).download().token());
        assertFalse(library.update("A3", queued.token(), "running", 1, 4, ""));
    }

    @Test public void oneProgressUpdateInThousandTracksEmitsOnlyTheChangedId() throws Exception {
        List<Catalog.Track> tracks = new ArrayList<>();
        for (int i = 0; i < 1000; i++) tracks.add(track("A", "T" + i));
        library.saveCatalog(Collections.singletonList(album("A")), tracks);
        List<String> events = new ArrayList<>();
        Library.DownloadListener listener = events::add;
        library.addDownloadListener(listener);
        assertEquals(1000, library.enqueueAlbum("A", "large").size());
        assertEquals(1000, events.size());
        events.clear();
        Library.Download item = library.download("T500");
        assertFalse(library.update("T500", "wrong-token", "running", 2, 4, ""));
        assertTrue(library.update("T500", item.token(), "running", 2, 4, ""));
        assertEquals(Collections.singletonList("T500"), events);
        assertEquals(2, library.download("T500").bytes());
        assertEquals("queued", library.download("T501").state());

        events.clear();
        finish(item);
        assertTrue(library.local("T500").delete());
        library.checkFiles();
        assertEquals("failed", library.download("T500").state());
        library.remove("T500");
        assertEquals(Arrays.asList("T500", "T500", "T500"), events);
        library.removeDownloadListener(listener);
        library.remove("T501");
        assertEquals(3, events.size());
    }

    @Test public void upgradeV3RepairsStaleAlbumAndKeepsSavedData() throws Exception {
        // Build the pre-batch schema before the helper's first database access.
        File dbFile = isolated.getDatabasePath("siren.db");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)) {
            db.execSQL("CREATE TABLE albums(id TEXT PRIMARY KEY,name TEXT,artist TEXT,cover TEXT,"
                    + "intro TEXT,position INTEGER DEFAULT -1,detailed INTEGER DEFAULT 0)");
            db.execSQL("CREATE TABLE tracks(id TEXT PRIMARY KEY,album TEXT,name TEXT,artist TEXT,position INTEGER DEFAULT -1)");
            db.execSQL("CREATE TABLE album_tracks(album TEXT,track TEXT,position INTEGER,PRIMARY KEY(album,track))");
            db.execSQL("CREATE TABLE favorites(track TEXT PRIMARY KEY,created INTEGER)");
            db.execSQL("CREATE TABLE loop_stats(track TEXT PRIMARY KEY,count INTEGER)");
            db.execSQL("CREATE TABLE downloads(id TEXT PRIMARY KEY,token TEXT,state TEXT,bytes INTEGER DEFAULT 0,"
                    + "total INTEGER DEFAULT 0,format TEXT DEFAULT '',error TEXT DEFAULT '',created INTEGER)");
            db.execSQL("INSERT INTO albums VALUES('A','A','artist','','',0,1)");
            db.execSQL("INSERT INTO tracks VALUES('A1','A','A1','artist',0),('A2','A','A2','artist',-1)");
            db.execSQL("INSERT INTO album_tracks VALUES('A','A2',0)");
            db.execSQL("INSERT INTO favorites VALUES('A2',1)");
            db.execSQL("INSERT INTO downloads VALUES('A2','saved','ready',4,4,'MP3','',1)");
            db.setVersion(3);
        }
        Files.write(new File(root, "audio/A2.mp3").toPath(), new byte[]{1, 2, 3, 4});
        assertTrue(library.getReadableDatabase().getVersion() >= 4);
        assertEquals(Collections.singletonList(track("A", "A1")), library.tracks("A", false));
        assertEquals(Collections.singletonList(track("A", "A2")), library.favorites());
        assertNotNull(library.local("A2"));
        assertEquals("A1", library.enqueueAlbum("A", "after-upgrade").get(0).download().id());
    }
}
