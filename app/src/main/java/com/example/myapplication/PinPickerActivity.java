package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.TilesOverlay;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lets the author drop a pin where a story belongs. Returns lat, lon and a place name. */
public class PinPickerActivity extends SignedInActivity {
    static final String EXTRA_LAT = "pin_lat";
    static final String EXTRA_LON = "pin_lon";
    static final String EXTRA_LABEL = "pin_label";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private MapView map;
    private Marker marker;
    private GeoPoint picked;
    private View confirm;
    private TextView hint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        Configuration.getInstance().setUserAgentValue("Hearsay/1.0 (Android course project; map tiles)");
        File cache = new File(getCacheDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(cache);
        Configuration.getInstance().setOsmdroidTileCache(new File(cache, "tiles"));
        ScreenLayout.showPage(this, R.layout.activity_pin_picker, getString(R.string.pin_title));
        hint = findViewById(R.id.pinHint);
        confirm = findViewById(R.id.pinConfirm);
        map = findViewById(R.id.pinMap);
        map.setTileSource(TileSourceFactory.MAPNIK);
        if (Realm.beneath(this)) map.getOverlayManager().getTilesOverlay().setColorFilter(TilesOverlay.INVERT_COLORS);
        map.setMultiTouchControls(true);
        map.setMinZoomLevel(2.0);
        map.getController().setZoom(3.0);
        map.getController().setCenter(new GeoPoint(30.0, 0.0));
        map.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint point) {
                drop(point);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint point) {
                return false;
            }
        }));
        confirm.setEnabled(false);
        confirm.setOnClickListener(view -> finishWithPin());
        double lat = getIntent().getDoubleExtra(EXTRA_LAT, Double.NaN);
        double lon = getIntent().getDoubleExtra(EXTRA_LON, Double.NaN);
        if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
            map.getController().setZoom(10.0);
            map.getController().setCenter(new GeoPoint(lat, lon));
            drop(new GeoPoint(lat, lon));
        } else if (LocationHelper.hasPermission(this)) {
            LocationHelper.find(this, location -> {
                if (location != null && picked == null && !isFinishing()) {
                    map.getController().setZoom(9.0);
                    map.getController().setCenter(new GeoPoint(location.getLatitude(), location.getLongitude()));
                }
            });
        }
    }

    private void drop(GeoPoint point) {
        picked = point;
        if (marker == null) {
            marker = new Marker(map);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(androidx.core.content.ContextCompat.getDrawable(this,
                    Realm.beneath(this) ? R.drawable.ic_pin_legend : R.drawable.ic_pin_real));
            map.getOverlays().add(marker);
        }
        marker.setPosition(point);
        map.invalidate();
        confirm.setEnabled(true);
        hint.setText(R.string.pin_ready);
    }

    private void finishWithPin() {
        if (picked == null) return;
        confirm.setEnabled(false);
        double lat = picked.getLatitude();
        double lon = picked.getLongitude();
        IO.execute(() -> {
            String label;
            try {
                label = PlaceLookup.reverse(lat, lon).fullLabel();
            } catch (IOException e) {
                label = "";
            }
            String name = label;
            runOnUiThread(() -> {
                setResult(RESULT_OK, new Intent().putExtra(EXTRA_LAT, lat).putExtra(EXTRA_LON, lon)
                        .putExtra(EXTRA_LABEL, name));
                finish();
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override
    protected void onPause() {
        if (map != null) map.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (map != null) map.onDetach();
        super.onDestroy();
    }
}
