package com.siren.offline;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.*;

public final class LyricsTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    @Test public void sortsAndMergesDuplicateTimes() {
        var lines = Lyrics.parse("\ufeff[ar:test]\r\n[00:03.2]C\r\n[00:01.10][00:02.987]A\n[00:01.100]B\n");
        assertEquals(List.of(new Lyrics.Line(1100, "A\nB"), new Lyrics.Line(2987, "A"),
                new Lyrics.Line(3200, "C")), lines);
        assertEquals(132100L, Lyrics.parse("[02:12:10]A").get(0).timeMs());
    }

    @Test public void emptyAndPlainTextAreUntimed() {
        assertTrue(Lyrics.parse("").isEmpty());
        assertTrue(Lyrics.parse(null).isEmpty());
        var plain = Lyrics.parse("A\r\n\r\nB");
        assertEquals(List.of(new Lyrics.Line(-1, "A"), new Lyrics.Line(-1, "B")), plain);
        assertEquals(-1, Lyrics.activeIndex(plain, 100));
    }

    @Test public void highlightIncludesThe150msBoundary() {
        var lines = Lyrics.parse("[00:01.10]A\n[00:03.2]C");
        assertEquals(-1, Lyrics.activeIndex(lines, 949));
        assertEquals(0, Lyrics.activeIndex(lines, 950));
        assertEquals(1, Lyrics.activeIndex(lines, 5000));
    }

    private static byte[] unexpectedNetwork() {
        throw new AssertionError("Unexpected network request");
    }

    @Test public void timeoutCanBeRetriedAndOfflineNeverFetches() throws IOException {
        File file = new File(temp.getRoot(), "retry.lrc");
        assertThrows(IOException.class, () -> LyricCache.load(file, false,
                () -> { throw new IOException("timeout"); }));
        assertFalse(file.exists());
        assertThrows(LyricCache.OfflineMiss.class,
                () -> LyricCache.load(file, true, LyricsTest::unexpectedNetwork));
        assertEquals("A", LyricCache.load(file, false, () -> "A".getBytes(StandardCharsets.UTF_8)));
        assertEquals("A", LyricCache.load(file, true, LyricsTest::unexpectedNetwork));
        assertEquals("A", LyricCache.load(file, false, LyricsTest::unexpectedNetwork));
    }

    @Test public void legacyEmptyFileAndEmptyHttpBodyAreRetryable() throws IOException {
        File file = temp.newFile("legacy.lrc");
        assertThrows(LyricCache.OfflineMiss.class,
                () -> LyricCache.load(file, true, LyricsTest::unexpectedNetwork));
        assertThrows(IOException.class, () -> LyricCache.load(file, false, () -> new byte[0]));
        assertEquals("B", LyricCache.load(file, false, () -> "B".getBytes(StandardCharsets.UTF_8)));
        assertEquals("B", new String(Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test public void confirmedNoLyricsIsDistinctFromOfflineMiss() throws IOException {
        File file = new File(temp.getRoot(), "none.lrc");
        assertEquals("", LyricCache.load(file, false, () -> null));
        assertFalse(file.exists());
        assertEquals("", LyricCache.load(file, true, LyricsTest::unexpectedNetwork));
        assertEquals("C", LyricCache.load(file, false, () -> "C".getBytes(StandardCharsets.UTF_8)));
        assertEquals("C", LyricCache.load(file, true, LyricsTest::unexpectedNetwork));
    }
}
