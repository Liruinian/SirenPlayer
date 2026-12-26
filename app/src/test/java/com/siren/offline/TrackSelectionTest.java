package com.siren.offline;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class TrackSelectionTest {
    private final Catalog.Track a1 = new Catalog.Track("A1", "A", "One", "");
    private final Catalog.Track a2 = new Catalog.Track("A2", "A", "Two", "");
    private final List<Catalog.Track> album = Arrays.asList(a1, a2);

    @Test public void offlineUsesOnlyAvailableFilesInAlbumOrder() {
        assertEquals(album, TrackSelection.playable(album, true, id -> true));
        assertEquals(Collections.singletonList(a2), TrackSelection.playable(album, true, "A2"::equals));
        assertEquals(Collections.emptyList(), TrackSelection.playable(album, true, id -> false));
    }

    @Test public void onlineDoesNotRequireLocalDownloads() {
        assertEquals(album, TrackSelection.playable(album, false, id -> { throw new AssertionError(id); }));
    }
}
