package com.example.myapplication;

/** A spot on the map with its name at three scales: country, region (state or province) and local. */
final class Place {
    static final int COUNTRY = 0;
    static final int REGION = 1;
    static final int LOCAL = 2;

    final double lat;
    final double lon;
    final String country;
    final String region;
    final String local;

    Place(double lat, double lon, String country, String region, String local) {
        this.lat = lat;
        this.lon = lon;
        this.country = clean(country);
        this.region = clean(region);
        this.local = clean(local);
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    /** The name at a scale. Falls back to the next wider one when the map has no name at that level. */
    String name(int scale) {
        if (scale >= LOCAL && local != null) return local;
        if (scale >= REGION && region != null) return region;
        return country;
    }

    /** "Vancouver, British Columbia, Canada", skipping names that are missing. */
    String fullLabel() {
        StringBuilder label = new StringBuilder();
        for (String part : new String[]{local, region, country}) {
            if (part == null) continue;
            if (label.length() > 0) label.append(", ");
            label.append(part);
        }
        return label.toString();
    }
}
