package com.siren.offline;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;

final class Catalog {
    static final String ORIGIN = "https://monster-siren.hypergryph.com";
    private static final int JSON_LIMIT = 8 * 1024 * 1024;

    record Album(String id, String name, String artist, String cover, String intro) {}
    record Track(String id, String albumId, String name, String artist) {}
    record Detail(Album album, List<Track> tracks) {}
    record Source(Uri audio, String lyric) {}

    static HttpsURLConnection connect(String address) throws IOException {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol())) throw new IOException("资源地址必须使用 HTTPS");
        HttpsURLConnection request = (HttpsURLConnection) url.openConnection();
        request.setConnectTimeout(12000);
        request.setReadTimeout(18000);
        return request;
    }

    static byte[] get(String address, int limit) throws IOException {
        HttpsURLConnection request = connect(address);
        try {
            int status = request.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status);
            try (InputStream input = request.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > limit) throw new IOException("资源超出大小限制");
                    output.write(buffer, 0, count);
                }
                return output.toByteArray();
            }
        } finally {
            request.disconnect();
        }
    }

    private static Object data(String path) throws IOException, JSONException {
        JSONObject root = new JSONObject(new String(get(ORIGIN + "/api/" + path, JSON_LIMIT),
                StandardCharsets.UTF_8));
        if (root.getInt("code") != 0) throw new IOException(root.optString("msg", "官网接口返回错误"));
        return root.get("data");
    }

    static List<Album> albums() throws IOException, JSONException {
        JSONArray rows = (JSONArray) data("albums");
        List<Album> albums = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) albums.add(album(rows.getJSONObject(i)));
        return albums;
    }

    static List<Track> songs() throws IOException, JSONException {
        return tracks(((JSONObject) data("songs")).getJSONArray("list"), "");
    }

    static Detail albumDetail(String id) throws IOException, JSONException {
        JSONObject row = (JSONObject) data("album/" + Uri.encode(id) + "/detail");
        return new Detail(album(row), tracks(row.getJSONArray("songs"), id));
    }

    static Source source(String id) throws IOException {
        try {
            JSONObject row = (JSONObject) data("song/" + Uri.encode(id));
            Uri url = Uri.parse(nullableString(row, "sourceUrl"));
            if (!"https".equals(url.getScheme()) || url.getHost() == null) {
                throw new IOException("官网未提供可用音源");
            }
            return new Source(url, nullableString(row, "lyricUrl"));
        } catch (JSONException | ClassCastException e) {
            throw new IOException("无法解析官网音源", e);
        }
    }

    private static Album album(JSONObject row) throws JSONException {
        return new Album(row.getString("cid"), row.getString("name"), artistes(row),
                nullableString(row, "coverUrl"), nullableString(row, "intro"));
    }

    private static List<Track> tracks(JSONArray rows, String albumId) throws JSONException {
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            tracks.add(new Track(row.getString("cid"), row.optString("albumCid", albumId),
                    row.getString("name"), artistes(row)));
        }
        return tracks;
    }

    private static String artistes(JSONObject row) {
        JSONArray names = row.optJSONArray("artists");
        if (names == null) names = row.optJSONArray("artistes");
        List<String> result = new ArrayList<>();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String name = names.optString(i);
                if (!name.isEmpty()) result.add(name);
            }
        }
        return String.join(" / ", result);
    }

    private static String nullableString(JSONObject row, String key) {
        return row.isNull(key) ? "" : row.optString(key);
    }
}

