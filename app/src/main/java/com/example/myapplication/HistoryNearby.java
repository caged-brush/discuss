package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * "Then and now": Wikipedia articles about places, battles and landmarks around a point, from the
 * public geosearch API (no key). Blocking: call from a background thread.
 */
final class HistoryNearby {
    static final class Entry {
        final long id;
        final String title;
        final String summary;

        Entry(long id, String title, String summary) {
            this.id = id;
            this.title = title;
            this.summary = summary;
        }

        String url() {
            return "https://en.wikipedia.org/?curid=" + id;
        }
    }

    private static final String USER_AGENT = "Hearsay/1.0 (Android course project; history nearby)";

    private HistoryNearby() {}

    static List<Entry> around(double lat, double lon) throws IOException {
        URL url = new URL(String.format(Locale.US,
                "https://en.wikipedia.org/w/api.php?action=query&format=json&generator=geosearch"
                        + "&ggscoord=%.4f%%7C%.4f&ggsradius=10000&ggslimit=12&prop=extracts"
                        + "&exintro=1&explaintext=1&exchars=260&exlimit=max&redirects=1", lat, lon));
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            if (connection.getResponseCode() != 200) throw new IOException("History HTTP " + connection.getResponseCode());
            return parse(read(connection.getInputStream()));
        } finally {
            connection.disconnect();
        }
    }

    /** Visible for tests. Orders by the API's distance ranking. */
    static List<Entry> parse(String body) throws IOException {
        try {
            JSONObject pages = new JSONObject(body).optJSONObject("query");
            List<Entry> out = new ArrayList<>();
            if (pages == null) return out;
            pages = pages.optJSONObject("pages");
            if (pages == null) return out;
            JSONArray names = pages.names();
            List<JSONObject> all = new ArrayList<>();
            for (int i = 0; names != null && i < names.length(); i++) all.add(pages.getJSONObject(names.getString(i)));
            all.sort((a, b) -> Integer.compare(a.optInt("index", 99), b.optInt("index", 99)));
            for (JSONObject page : all) {
                String title = page.optString("title", "");
                if (title.isEmpty()) continue;
                out.add(new Entry(page.optLong("pageid"), title, page.optString("extract", "").trim()));
            }
            return out;
        } catch (org.json.JSONException e) {
            throw new IOException("Unexpected history response", e);
        }
    }

    private static String read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                if (out.size() > 256 * 1024) throw new IOException("Response too large");
            }
            return out.toString("UTF-8");
        }
    }
}
