package com.example.myapplication;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** The phone's position through the platform LocationManager, so no Google Play services are needed. */
final class LocationHelper {
    static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION};
    private static final long TIMEOUT_MS = 8_000;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private LocationHelper() {}

    static boolean hasPermission(Context context) {
        for (String permission : PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                return true;
            }
        }
        return false;
    }

    /** Calls back once on the main thread with the position, or null when there is none in time. */
    static void find(Context context, Consumer<Location> done) {
        Handler main = new Handler(Looper.getMainLooper());
        boolean[] finished = {false};
        Consumer<Location> once = location -> main.post(() -> {
            if (finished[0]) return;
            finished[0] = true;
            done.accept(location);
        });
        if (!hasPermission(context)) {
            once.accept(null);
            return;
        }
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        Location known = lastKnown(manager);
        if (known != null) {
            once.accept(known);
            return;
        }
        main.postDelayed(() -> once.accept(null), TIMEOUT_MS);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            once.accept(null);
            return;
        }
        String provider = firstEnabled(manager);
        if (provider == null) {
            once.accept(null);
            return;
        }
        try {
            manager.getCurrentLocation(provider, new CancellationSignal(),
                    ContextCompat.getMainExecutor(context), once::accept);
        } catch (SecurityException e) {
            once.accept(null);
        }
    }

    /** Finds the place name for the phone's position, and calls back on the main thread (null on failure). */
    static void findPlace(Context context, Consumer<Place> done) {
        Handler main = new Handler(Looper.getMainLooper());
        find(context, location -> {
            if (location == null) {
                done.accept(null);
                return;
            }
            IO.execute(() -> {
                Place place;
                try {
                    place = PlaceLookup.reverse(location.getLatitude(), location.getLongitude());
                } catch (java.io.IOException e) {
                    place = null;
                }
                Place result = place;
                main.post(() -> done.accept(result));
            });
        });
    }

    private static Location lastKnown(LocationManager manager) {
        Location best = null;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                    best = candidate;
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // Provider missing on this device, or permission revoked: try the next one
            }
        }
        return best;
    }

    private static String firstEnabled(LocationManager manager) {
        for (String provider : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (manager.isProviderEnabled(provider)) return provider;
        }
        return null;
    }
}
