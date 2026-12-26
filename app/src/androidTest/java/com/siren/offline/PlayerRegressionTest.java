package com.siren.offline;

import android.content.Context;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.TextView;

import androidx.media3.session.MediaController;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestName;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Only the local list benchmark may run on a connected device. */
@RunWith(AndroidJUnit4.class)
public class PlayerRegressionTest {
    @Rule public final TestName testName = new TestName();
    private static final List<String> IDS = Arrays.asList("A1", "A2", "B1");
    private ActivityScenario<MainActivity> screen;
    private Library library;
    private Context context;

    @Before public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assumeTrue("Run with -PisolatedTests on a disposable emulator", context.getPackageName().endsWith(".regression"));
        boolean benchmark = "thousandDownloadsUseIncrementalProgressAndStayResponsive".equals(testName.getMethodName());
        if (!benchmark) {
            assertNull("Turn off network before testing", context.getSystemService(ConnectivityManager.class).getActiveNetwork());
        }
        Preferences.of(context).edit().putBoolean(Preferences.CHECK_UPDATES, false)
                .putBoolean(Telemetry.ENABLED, false)
                .putBoolean(Preferences.HISTORY_ENABLED, false).commit();
        library = Library.get(context);
        if (benchmark) {
            assertFalse("Use a clean regression app with no active downloads",
                    library.downloads().values().stream().anyMatch(Library.Download::active));
        }
        Catalog.Album a = new Catalog.Album("A", "Album A", "X", "", "");
        Catalog.Album b = new Catalog.Album("B", "Album B", "Y", "", "");
        Catalog.Track a1 = new Catalog.Track("A1", "A", "Test A1", "X");
        Catalog.Track a2 = new Catalog.Track("A2", "A", "Test A2", "X");
        Catalog.Track b1 = new Catalog.Track("B1", "B", "Test B1", "Y");
        library.saveCatalog(Arrays.asList(a, b), Arrays.asList(a1, a2, b1));
        library.saveDetail(new Catalog.Detail(a, Arrays.asList(a1, a2)));
        library.setFavorite(Arrays.asList("A2", "B1"), true);
        for (String id : IDS) library.remove(id);
        silence("A2");
        SystemClock.sleep(10);
        silence("B1");
        screen = ActivityScenario.launch(MainActivity.class);
        await("Media3 session", a0 -> controller(a0) != null);
        screen.onActivity(activity -> activity.getPreferences(Context.MODE_PRIVATE)
                .edit().putBoolean("notificationsAsked", true).commit());
    }

    @After public void tearDown() throws Exception {
        if (screen != null) {
            screen.onActivity(a -> {
                if (controller(a) != null) {
                    controller(a).stop();
                    controller(a).clearMediaItems();
                }
            });
            screen.close();
        }
        if (library != null) {
            for (String id : IDS) {
                DownloadWorker.cancel(context, id);
                library.remove(id);
            }
        }
    }

    private void silence(String id) throws Exception {
        Library.Download d = library.enqueue(id);
        assertNotNull(d);
        int size = 16000 * 60;
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.put("RIFF".getBytes()).putInt(36 + size).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(8000).putInt(16000)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(size);
        File part = library.part(d.token());
        try (RandomAccessFile file = new RandomAccessFile(part, "rw")) {
            file.write(header.array());
            file.setLength(44L + size);
        }
        library.finish(id, d.token(), AudioFormat.inspect(part), part);
    }

    private static Object field(MainActivity a, String name) {
        try {
            Field f = MainActivity.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(a);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static MediaController controller(MainActivity a) {
        return (MediaController) field(a, "controller");
    }

    private void await(String label, Predicate<MainActivity> condition) {
        long deadline = SystemClock.elapsedRealtime() + 20000;
        AtomicBoolean done = new AtomicBoolean();
        do {
            screen.onActivity(a -> done.set(condition.test(a)));
            if (done.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < deadline);
        fail("Timed out waiting for " + label);
    }

    private static View find(View v, String title) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView t && title.contentEquals(t.getText())) return v;
        if (v instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), title);
                if (result != null) return result;
            }
        }
        return null;
    }

    private void click(String title) {
        await(title, a -> find(a.getWindow().getDecorView(), title) != null);
        screen.onActivity(a -> {
            View target = find(a.getWindow().getDecorView(), title);
            while (!target.isClickable()) target = (View) target.getParent();
            assertTrue(target.isEnabled());
            assertTrue(target.performClick());
        });
    }

    private void tab(int index) {
        screen.onActivity(a -> ((TextView[]) field(a, "tabLabels"))[index].performClick());
    }

    private void press(String name) {
        await(name, a -> field(a, name) instanceof View v && v.isShown() && v.isEnabled());
        screen.onActivity(a -> assertTrue(((View) field(a, name)).performClick()));
    }

    private void playing(String id) {
        await("playing " + id, a -> controller(a).getCurrentMediaItem() != null
                && id.equals(controller(a).getCurrentMediaItem().mediaId) && controller(a).isPlaying());
        screen.onActivity(a -> assertNull(controller(a).getPlayerError()));
    }

    private void albumFromPlayer() {
        await("mini player", a -> ((View) field(a, "mini")).isShown());
        screen.onActivity(a -> assertTrue(((View) field(a, "mini")).performAccessibilityAction(
                android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null)));
        await("album title", a -> field(a, "playerAlbum") instanceof TextView t
                && t.isShown() && "Album A".contentEquals(t.getText()));
        screen.onActivity(a -> assertTrue(((View) ((View) field(a, "playerAlbum")).getParent()).performClick()));
        await("A detail", a -> "A".equals(field(a, "albumId")));
        screen.onActivity(a -> {
            List<?> rows = (List<?>) field(a, "rows");
            assertEquals(2, rows.size());
            assertEquals("A1", ((Catalog.Track) rows.get(0)).id());
            assertEquals("A2", ((Catalog.Track) rows.get(1)).id());
        });
    }

    @Test public void offlineAlbumSkipsMissingFirstTrackAndNeverQueuesAnotherAlbum() {
        tab(2);
        click("Test A2");
        playing("A2");
        albumFromPlayer();
        click(context.getString(R.string.play_album));
        await("single playable item", a -> controller(a).getMediaItemCount() == 1);
        playing("A2");
        screen.onActivity(a -> assertTrue(controller(a).getCurrentMediaItem().mediaMetadata.extras.getBoolean("localOnly")));
        press("mini");
        await("cover", a -> field(a, "playerCover") instanceof View v && v.isShown() && v.getWidth() > 0);
        screen.onActivity(a -> {
            View cover = (View) field(a, "playerCover");
            long time = SystemClock.uptimeMillis();
            for (int action : new int[]{android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP}) {
                var tap = android.view.MotionEvent.obtain(time, time, action, 30f, 30f, 0);
                cover.dispatchTouchEvent(tap);
                tap.recycle();
            }
        });
        await("offline lyric message", a -> field(a, "lyricsEmpty") instanceof TextView t
                && t.isShown() && a.getString(R.string.lyrics_not_cached).contentEquals(t.getText()));
    }

    @Test public void favoritesAndSongsOpenOnlyThePlayingAlbum() {
        for (int index : new int[]{3, 1}) {
            tab(index);
            click("Test A2");
            playing("A2");
            albumFromPlayer();
            screen.onActivity(MainActivity::onBackPressed);
            screen.onActivity(a -> assertEquals(index, field(a, "tab")));
        }
        tab(0);
        click("Album A");
        await("direct album", a -> "A".equals(field(a, "albumId")) && ((List<?>) field(a, "rows")).size() == 2);
    }

    @Test public void searchDistinguishesNoMatchesAndSingular() {
        tab(2);
        screen.onActivity(a -> ((EditText) field(a, "searchInput")).setText("xyz-no-match"));
        await("no match", a -> ((TextView) field(a, "emptyText")).isShown()
                && a.getString(R.string.no_matching_songs).contentEquals(((TextView) field(a, "emptyText")).getText()));
        press("clearSearch");
        await("restored list", a -> ((List<?>) field(a, "rows")).size() == 2);
        tab(1);
        screen.onActivity(a -> ((EditText) field(a, "searchInput")).setText("Test A2"));
        await("one song", a -> a.getResources().getQuantityString(R.plurals.song_count, 1, 1)
                .contentEquals(((TextView) field(a, "status")).getText()));
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.ENGLISH);
        var en = context.createConfigurationContext(config).getResources();
        for (int n : new int[]{0, 1, 2}) {
            String suffix = n == 1 ? "" : "s";
            assertEquals(n + " song" + suffix, en.getQuantityString(R.plurals.song_count, n, n));
            assertEquals(n + " album" + suffix, en.getQuantityString(R.plurals.album_count, n, n));
            assertEquals("Remove " + n + " offline track" + suffix + "?", en.getQuantityString(R.plurals.remove_tracks, n, n));
        }
    }

    @Test public void albumWorkSurvivesRecreationBeforeExpansion() throws Exception {
        await("album grid", a -> ((AbsListView) field(a, "list")).getChildCount() > 0);
        screen.onActivity(a -> assertTrue(((AbsListView) field(a, "list")).getChildAt(0).performLongClick()));
        // Delay the worker at its catalog revision read, without blocking the
        // SQLiteOpenHelper monitor required to rebuild the UI.
        Field gate = Library.class.getDeclaredField("catalogLock");
        gate.setAccessible(true);
        synchronized (gate.get(library)) {
            press("batchDownload");
            screen.recreate();
            assertNull(library.download("A1"));
        }
        await("durable work", a -> library.download("A1") != null);
        assertEquals("queued", library.download("A1").state());
        assertEquals(3, library.downloads().size());
        assertTrue(library.download("A2").ready());
    }

    @Test public void controlsPauseResumeAndAdvance() {
        tab(2);
        click("Test B1");
        playing("B1");
        press("miniToggle");
        await("paused", a -> !controller(a).isPlaying());
        press("miniToggle");
        playing("B1");
        press("miniNext");
        playing("A2");
    }

    @Test public void offlineAlbumHandlesZeroAndAllFiles() throws Exception {
        tab(2);
        click("Test A2");
        playing("A2");
        albumFromPlayer();
        screen.onActivity(a -> {
            controller(a).stop();
            controller(a).clearMediaItems();
        });
        library.remove("A2");
        await("missing audio", a -> !((java.util.Map<?, ?>) field(a, "downloads")).containsKey("A2"));
        click(context.getString(R.string.play_album));
        screen.onActivity(a -> assertEquals(0, controller(a).getMediaItemCount()));
        silence("A1");
        silence("A2");
        await("ready album", a -> {
            java.util.Map<?, ?> rows = (java.util.Map<?, ?>) field(a, "downloads");
            return library.hasLocal((Library.Download) rows.get("A1"))
                    && library.hasLocal((Library.Download) rows.get("A2"));
        });
        click(context.getString(R.string.play_album));
        playing("A1");
        screen.onActivity(a -> {
            assertEquals(2, controller(a).getMediaItemCount());
            assertEquals("A2", controller(a).getMediaItemAt(1).mediaId);
        });
    }

    private long sampleFirstOfflineLayout(int sample) throws InterruptedException {
        tab(0);
        CountDownLatch snapshot = new CountDownLatch(1);
        CountDownLatch layout = new CountDownLatch(1);
        long[] times = new long[5];
        // Observe creation itself: ActivityScenario.recreate() can return after the
        // first frame. Async snapshots are timed at the first pre-draw exposing them.
        ActivityLifecycleCallback callback = (activity, stage) -> {
            if (stage != Stage.CREATED || !(activity instanceof MainActivity a)) return;
            View decor = a.getWindow().getDecorView();
            ViewTreeObserver.OnPreDrawListener ready = new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if (field(a, "downloads") instanceof java.util.Map<?, ?> map && map.size() == 1002) {
                        times[1] = System.nanoTime();
                        decor.getViewTreeObserver().removeOnPreDrawListener(this);
                        snapshot.countDown();
                    }
                    return true;
                }
            };
            decor.getViewTreeObserver().addOnPreDrawListener(ready);
            ready.onPreDraw();
        };
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.runOnMainSync(() -> ActivityLifecycleMonitorRegistry.getInstance().addLifecycleCallback(callback));
        try {
            times[0] = System.nanoTime();
            screen.recreate();
            assertTrue("Download snapshot timeout", snapshot.await(20, TimeUnit.SECONDS));
        } finally {
            instrumentation.runOnMainSync(() -> ActivityLifecycleMonitorRegistry.getInstance().removeLifecycleCallback(callback));
        }
        screen.onActivity(a -> {
            assertEquals(0, field(a, "tab"));
            TextView target = ((TextView[]) field(a, "tabLabels"))[2];
            View decor = a.getWindow().getDecorView();
            decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    AbsListView view = (AbsListView) field(a, "list");
                    if (view != null && view.isShown() && view.getCount() == 1002 && view.getChildCount() > 0
                            && view.getChildAt(0).getHeight() > 0 && view.getChildAt(0).isEnabled()) {
                        times[4] = System.nanoTime();
                        decor.getViewTreeObserver().removeOnPreDrawListener(this);
                        layout.countDown();
                    }
                    return true;
                }
            });
            times[2] = System.nanoTime();
            boolean clicked = target.performClick();
            times[3] = System.nanoTime();
            assertTrue(clicked);
        });
        assertTrue("Offline rows layout timeout", layout.await(20, TimeUnit.SECONDS));
        android.util.Log.i("SirenPerf", "sample=" + sample + " rows=1002"
                + " recreateToSnapshotMs=" + (times[1] - times[0]) / 1_000_000.0
                + " recreateToClickMs=" + (times[2] - times[0]) / 1_000_000.0
                + " bindMs=" + (times[3] - times[2]) / 1_000_000.0
                + " clickToPreDrawMs=" + (times[4] - times[2]) / 1_000_000.0
                + " totalMs=" + (times[4] - times[0]) / 1_000_000.0);
        return times[3] - times[2];
    }

    @Test public void thousandDownloadsUseIncrementalProgressAndStayResponsive() throws Exception {
        // Keep the 1,000-row fixture inactive. No transfer or external media is needed.
        var db = library.getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < 1000; i++) {
                String id = "perf-" + i;
                db.execSQL("INSERT OR REPLACE INTO tracks(id,album,name,artist) VALUES(?,?,?,?)",
                        new Object[]{id, "B", id, "Perf"});
                db.execSQL("INSERT OR REPLACE INTO downloads(id,token,state,created) VALUES(?,?,?,?)",
                        new Object[]{id, id, "failed", i});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        try {
            long[] bindNs = new long[5];
            for (int sample = 0; sample < bindNs.length; sample++) {
                bindNs[sample] = sampleFirstOfflineLayout(sample + 1);
            }
            Arrays.sort(bindNs);
            await("thousand downloads", a -> ((List<?>) field(a, "rows")).size() == 1002);
            java.util.concurrent.atomic.AtomicInteger frames = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicInteger slow = new java.util.concurrent.atomic.AtomicInteger();
            android.view.Window.OnFrameMetricsAvailableListener metrics = (window, frame, dropped) -> {
                frames.incrementAndGet();
                if (frame.getMetric(android.view.FrameMetrics.TOTAL_DURATION) > 33_333_333L) slow.incrementAndGet();
            };
            screen.onActivity(a -> a.getWindow().addOnFrameMetricsAvailableListener(metrics,
                    new android.os.Handler(android.os.Looper.getMainLooper())));
            Library.Download pending = library.enqueue("perf-1");
            assertNotNull(pending);
            for (int n = 1; n <= 12; n++) {
                assertTrue(library.update("perf-1", pending.token(), "running", n, 12, ""));
                SystemClock.sleep(100);
            }
            await("last update", a -> {
                var d = (Library.Download) ((java.util.Map<?, ?>) field(a, "downloads")).get("perf-1");
                return d != null && d.bytes() == 12;
            });
            screen.onActivity(a -> a.getWindow().removeOnFrameMetricsAvailableListener(metrics));
            assertEquals("perf-1", pending.token());
            await("retry with same token moves to top", a -> {
                var items = (List<?>) field(a, "rows");
                return !items.isEmpty() && "perf-1".equals(((Catalog.Track) items.get(0)).id());
            });
            android.util.Log.i("SirenPerf", "rows=1002 medianBindMs=" + bindNs[bindNs.length / 2] / 1_000_000.0
                    + " reportedFrames=" + frames.get() + " over33ms=" + slow.get());
        } finally {
            db.delete("downloads", "id LIKE 'perf-%'", null);
            db.delete("tracks", "id LIKE 'perf-%'", null);
        }
    }
}
