package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.MapTileIndex;

/**
 * The base map the reader chose in Settings: OpenStreetMap, or one of Mapbox's styles drawn from the
 * Mapbox Styles API as raster tiles. A Studio style of your own works too, by its "user/styleId".
 */
final class MapTiles {
    static final class Style {
        final String key;
        final int nameRes;
        /** The Mapbox style path "owner/id", or null for OpenStreetMap. */
        final String path;

        Style(String key, int nameRes, String path) {
            this.key = key;
            this.nameRes = nameRes;
            this.path = path;
        }
    }

    static final String PIONEER = "pioneer";
    static final String ANTIQUE = "antique";
    /** An early 19th-century world map from the David Rumsey collection, georeferenced by Allmaps. */
    private static final String ANTIQUE_MAP = "ce0d0a0f8985b4c9";
    private static final String PARCHMENT = "zhangyang382910/cmxcpoine00cg01r65t244hud";
    private static final String DUSK = "zhangyang382910/cmxcpoj0h00d701sqf67a1w00";
    static final Style[] STYLES = {
            new Style("osm", R.string.map_style_osm, null),
            new Style("streets", R.string.map_style_streets, "mapbox/streets-v12"),
            new Style("outdoors", R.string.map_style_outdoors, "mapbox/outdoors-v12"),
            new Style("light", R.string.map_style_light, "mapbox/light-v11"),
            new Style("dark", R.string.map_style_dark, "mapbox/dark-v11"),
            new Style("satellite", R.string.map_style_satellite, "mapbox/satellite-streets-v12"),
            // Made for this app: Mapbox's Streets and Dark restyled through the Styles API.
            new Style("parchment", R.string.map_style_parchment, PARCHMENT),
            new Style("dusk", R.string.map_style_dusk, DUSK),
            // Thunderforest Pioneer: an old-timey parchment map of the real world (free hobby key).
            new Style(PIONEER, R.string.map_style_pioneer, null),
            // A real scanned antique map (no modern labels), tiled by the Allmaps tile server.
            new Style(ANTIQUE, R.string.map_style_antique, null),
    };
    static final String CUSTOM = "custom";
    /** Plain map on the Real layer; on Legends the map wears the look of the world being viewed. */
    static final String AUTO = "auto";

    private MapTiles() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE);
    }

    /** The saved choice: a key from {@link #STYLES}, or {@link #CUSTOM}. */
    static String choice(Context context) {
        return prefs(context).getString("map_style", AUTO);
    }

    static String customPath(Context context) {
        return prefs(context).getString("map_style_custom", "");
    }

    static void choose(Context context, String key) {
        prefs(context).edit().putString("map_style", key).apply();
    }

    static void setCustomPath(Context context, String path) {
        prefs(context).edit().putString("map_style_custom", path.trim()).apply();
    }

    /** True for a "owner/styleId" pair, the tail of a mapbox://styles/owner/styleId address. */
    static boolean validPath(String path) {
        return path != null && path.trim().matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+");
    }

    static ITileSource source(Context context) {
        return source(context, false, null);
    }

    /**
     * The base map for the current view. With Auto, the Real layer stays plain OpenStreetMap, while
     * Legends shows the antique scanned map for the Pirate Age and dusk for every other world.
     */
    static ITileSource source(Context context, boolean legends, World world) {
        String key = choice(context);
        String path = null;
        if (AUTO.equals(key)) {
            if (legends) path = world == World.PIRATE ? PARCHMENT : DUSK;
        } else if (CUSTOM.equals(key)) {
            if (validPath(customPath(context))) path = customPath(context).trim();
        } else {
            for (Style style : STYLES) if (style.key.equals(key)) path = style.path;
        }
        if (ANTIQUE.equals(key) || (AUTO.equals(key) && legends && world == World.PIRATE)) return antique();
        String forgeKey = context.getString(R.string.thunderforest_key).trim();
        boolean pioneer = PIONEER.equals(key);
        if (pioneer && !forgeKey.isEmpty()) return pioneer(forgeKey);
        if (PIONEER.equals(key)) path = PARCHMENT;
        String token = context.getString(R.string.mapbox_access_token).trim();
        // No token (or no style) means the plain OpenStreetMap map rather than a blank one.
        if (path == null || token.isEmpty()) return TileSourceFactory.MAPNIK;
        return mapbox(path, token);
    }

    private static ITileSource antique() {
        return new OnlineTileSourceBase("Allmaps " + ANTIQUE_MAP, 0, 12, 256, ".png",
                new String[]{"https://allmaps.xyz/maps/" + ANTIQUE_MAP + "/"},
                "Map: David Rumsey Map Collection (CC BY-NC-SA 3.0), georeferenced with Allmaps") {
            @Override
            public String getTileURLString(long index) {
                return getBaseUrl() + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getX(index) + "/"
                        + MapTileIndex.getY(index) + ".png";
            }
        };
    }

    private static ITileSource pioneer(String apiKey) {
        return new OnlineTileSourceBase("Thunderforest Pioneer", 0, 22, 256, ".png",
                new String[]{"https://tile.thunderforest.com/pioneer/"},
                "Maps \u00a9 Thunderforest, Data \u00a9 OpenStreetMap contributors") {
            @Override
            public String getTileURLString(long index) {
                return getBaseUrl() + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getX(index) + "/"
                        + MapTileIndex.getY(index) + ".png?apikey=" + apiKey;
            }
        };
    }

    private static ITileSource mapbox(String path, String token) {
        return new OnlineTileSourceBase("Mapbox " + path, 0, 22, 256, ".png",
                new String[]{"https://api.mapbox.com/styles/v1/" + path + "/tiles/256/"},
                "\u00a9 Mapbox \u00a9 OpenStreetMap") {
            @Override
            public String getTileURLString(long index) {
                return getBaseUrl() + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getX(index) + "/"
                        + MapTileIndex.getY(index) + "@2x?access_token=" + token;
            }
        };
    }
}
