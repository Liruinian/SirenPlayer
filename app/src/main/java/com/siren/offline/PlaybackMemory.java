package com.siren.offline;

import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import org.json.JSONException;
import org.json.JSONObject;

final class PlaybackMemory {
    record Entry(String id, String title, String artist, String albumId, long position, boolean offline) {
        Catalog.Track track() { return new Catalog.Track(id, albumId, title, artist); }
    }

    private final Context context;

    PlaybackMemory(Context context) { this.context = context.getApplicationContext(); }

    static void clear(Context context) {
        Preferences.of(context).edit().remove(Preferences.HISTORY).apply();
    }

    Entry read() {
        if (!Preferences.of(context).getBoolean(Preferences.HISTORY_ENABLED, true)) return null;
        String raw = Preferences.of(context).getString(Preferences.HISTORY, "");
        if (raw.isEmpty()) return null;
        try {
            JSONObject saved = new JSONObject(raw);
            return new Entry(saved.getString("id"), saved.getString("title"), saved.optString("artist"),
                    saved.optString("albumId"), saved.getLong("position"), saved.optBoolean("offline"));
        } catch (JSONException e) {
            return null;
        }
    }

    void write(MediaItem item, long position, boolean completed) {
        var prefs = Preferences.of(context);
        if (!prefs.getBoolean(Preferences.HISTORY_ENABLED, true) || item == null || item.localConfiguration == null)
            return;
        MediaMetadata meta = item.mediaMetadata;
        if (meta.title == null) return;
        try {
            JSONObject saved = new JSONObject();
            saved.put("id", item.mediaId);
            saved.put("title", meta.title.toString());
            saved.put("artist", meta.artist == null ? "" : meta.artist.toString());
            saved.put("albumId", meta.extras == null ? "" : meta.extras.getString("album", ""));
            saved.put("position", completed ? 0 : Math.max(0, position));
            saved.put("offline", "siren-local".equals(item.localConfiguration.uri.getScheme()));
            prefs.edit().putString(Preferences.HISTORY, saved.toString()).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}


