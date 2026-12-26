package com.siren.offline;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** An album's contents do not inherit favorites/download filters from its return tab. */
final class TrackSelection {
    private TrackSelection() {}

    static List<Catalog.Track> page(Library library, String albumId, boolean favorites) {
        if (albumId != null) return library.tracks(albumId, false);
        return favorites ? library.favorites() : library.tracks(null, false);
    }

    static List<Catalog.Track> playable(List<?> rows, boolean localOnly, Predicate<String> available) {
        List<Catalog.Track> result = new ArrayList<>();
        for (Object row : rows) {
            if (row instanceof Catalog.Track track && (!localOnly || available.test(track.id()))) result.add(track);
        }
        return result;
    }
}
