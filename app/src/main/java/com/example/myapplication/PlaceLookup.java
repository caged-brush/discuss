package com.example.myapplication;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Turns a map point into place names with OpenStreetMap's Nominatim service. It needs no API key
 * but asks for an identifying User-Agent and about one request a second, which taps and one
 * lookup per shared article stay well under. Blocking: call from a background thread.
 */
final class PlaceLookup {
    private static final String USER_AGENT = "Hearsay/1.0 (Android course project; place lookup)";
    private static final int MAX_BYTES = 64 * 1024;

    private PlaceLookup() {}

    static Place reverse(double lat, double lon) throws IOException {
        URL url = new URL(String.format(Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&addressdetails=1"
                        + "&accept-language=en&lat=%.5f&lon=%.5f", lat, lon));
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            if (connection.getResponseCode() != 200) {
                throw new IOException("Place lookup HTTP " + connection.getResponseCode());
            }
            return parse(lat, lon, read(connection.getInputStream()));
        } finally {
            connection.disconnect();
        }
    }

    /** Reads Nominatim's address block. Visible for tests. */
    static Place parse(double lat, double lon, String body) throws IOException {
        try {
            JSONObject address = new JSONObject(body).optJSONObject("address");
            if (address == null) return new Place(lat, lon, null, null, null);
            String local = first(address, "city", "town", "village", "municipality", "suburb", "county");
            String region = first(address, "state", "province", "region", "state_district");
            return new Place(lat, lon, first(address, "country"), region, local);
        } catch (JSONException e) {
            throw new IOException("Unexpected place response", e);
        }
    }

    private static String first(JSONObject object, String... keys) {
        for (String key : keys) {
            String value = object.optString(key, "");
            if (!value.isEmpty()) return value;
        }
        return null;
    }

    private static String read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                if (out.size() > MAX_BYTES) throw new IOException("Response too large");
            }
            return out.toString("UTF-8");
        }
    }
}
