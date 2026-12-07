package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.kwabenaberko.newsapilib.models.Article;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tap the map to read news and events for that spot. The scale buttons choose how wide the search
 * is: the country, the region (state or province) or the town around the tap.
 */
public class NewsMapActivity extends SignedInActivity {
    private static final int[] ZOOM = {4, 7, 11};
    private static final ExecutorService IO = Executors.newCachedThreadPool();

    private MapView map;
    private Marker marker;
    private MaterialButtonToggleGroup layerGroup;
    private List<BeneathLoader.Post> posts = new ArrayList<>();
    private final List<Marker> pins = new ArrayList<>();
    private MaterialButtonToggleGroup scaleGroup;
    private MaterialButtonToggleGroup kindGroup;
    private TextView placeLabel;
    private TextView status;
    private View progress;
    private ArticleBrowseRecyclerAdapter adapter;
    private BottomSheetBehavior<View> sheet;
    private Place place;
    /** Bumped on every request so a slow answer for an earlier tap cannot overwrite a newer one. */
    private int generation;

    private final ActivityResultLauncher<String[]> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (LocationHelper.hasPermission(this)) useMyLocation();
                else status.setText(R.string.map_location_denied);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        Configuration.getInstance().setUserAgentValue("Hearsay/1.0 (Android course project; map tiles)");
        File cache = new File(getCacheDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(cache);
        Configuration.getInstance().setOsmdroidTileCache(new File(cache, "tiles"));
        ScreenLayout.showTab(this, R.layout.activity_news_map, R.id.navMap);
        // The map needs every pixel: the tab is already named by the navigation bar.
        findViewById(R.id.screenToolbar).setVisibility(View.GONE);
        sheet = BottomSheetBehavior.from(findViewById(R.id.mapSheet));
        sheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
        findViewById(R.id.mapHeader).setOnClickListener(view -> sheet.setState(
                sheet.getState() == BottomSheetBehavior.STATE_COLLAPSED
                        ? BottomSheetBehavior.STATE_HALF_EXPANDED : BottomSheetBehavior.STATE_COLLAPSED));

        placeLabel = findViewById(R.id.mapPlace);
        status = findViewById(R.id.mapStatus);
        progress = findViewById(R.id.mapProgress);
        scaleGroup = findViewById(R.id.mapScale);
        kindGroup = findViewById(R.id.mapKind);
        RecyclerView list = findViewById(R.id.mapResults);
        adapter = new ArticleBrowseRecyclerAdapter();
        list.setAdapter(adapter);

        map = findViewById(R.id.mapView);
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);
        map.setMinZoomLevel(2.0);
        map.getController().setZoom(3.0);
        map.getController().setCenter(new GeoPoint(30.0, 0.0));
        map.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint point) {
                select(point.getLatitude(), point.getLongitude(), false);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint point) {
                return false;
            }
        }));
        // Touching the map must not scroll the page underneath it.
        map.setOnTouchListener((view, event) -> {
            view.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        if (Realm.beneath(this)) map.getOverlayManager().getTilesOverlay().setColorFilter(Realm.mapTint());
        layerGroup = findViewById(R.id.mapLayers);
        layerGroup.check(R.id.layerBoth);
        layerGroup.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) {
                showPins();
                showLoreHere();
            }
        });
        scaleGroup.check(R.id.scaleCountry);
        kindGroup.check(R.id.kindNews);
        MaterialButtonToggleGroup.OnButtonCheckedListener again = (group, id, checked) -> {
            if (checked && place != null) {
                if (group == scaleGroup) zoomForScale();
                search();
            }
        };
        scaleGroup.addOnButtonCheckedListener(again);
        kindGroup.addOnButtonCheckedListener(again);
        findViewById(R.id.mapLocate).setOnClickListener(view -> useMyLocation());
        status.setText(R.string.map_hint);
        if (savedInstanceState != null) {
            Bundle state = savedInstanceState;
            // Rotating recreates the screen: put the camera, filters and chosen place back.
            map.getController().setZoom(state.getDouble("zoom", 3.0));
            map.getController().setCenter(new GeoPoint(state.getDouble("lat", 30.0), state.getDouble("lon", 0.0)));
            layerGroup.check(state.getInt("layer", R.id.layerBoth));
            scaleGroup.check(state.getInt("scale", R.id.scaleCountry));
            kindGroup.check(state.getInt("kind", R.id.kindNews));
            if (state.containsKey("placeLat")) {
                select(state.getDouble("placeLat"), state.getDouble("placeLon"), false);
            }
        } else if (LocationHelper.hasPermission(this)) {
            useMyLocation();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (map == null) return;
        GeoPoint center = (GeoPoint) map.getMapCenter();
        out.putDouble("lat", center.getLatitude());
        out.putDouble("lon", center.getLongitude());
        out.putDouble("zoom", map.getZoomLevelDouble());
        out.putInt("layer", layerGroup.getCheckedButtonId());
        out.putInt("scale", scaleGroup.getCheckedButtonId());
        out.putInt("kind", kindGroup.getCheckedButtonId());
        if (place != null) {
            out.putDouble("placeLat", place.lat);
            out.putDouble("placeLon", place.lon);
        }
    }

    /** Pins for the posts in the user's groups: real events and legends, filtered by the layer switch. */
    private void loadPins() {
        BeneathLoader.load(currentUid, false, loaded -> {
            if (isFinishing() || loaded == null) return;
            posts = loaded;
            showPins();
        });
    }

    private void showPins() {
        if (map == null) return;
        map.getOverlays().removeAll(pins);
        pins.clear();
        int layer = layerGroup.getCheckedButtonId();
        for (BeneathLoader.Post post : posts) {
            if (post.lat == null || post.lon == null) continue;
            boolean legend = post.tag.beneath;
            if (layer == R.id.layerReal && legend || layer == R.id.layerLegends && !legend) continue;
            Marker pin = new Marker(map);
            pin.setPosition(new GeoPoint(post.lat, post.lon));
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            pin.setIcon(androidx.core.content.ContextCompat.getDrawable(this,
                    legend ? R.drawable.ic_pin_legend : R.drawable.ic_pin_real));
            pin.setOnMarkerClickListener((marker, view) -> {
                showPost(post, legend);
                return true;
            });
            pins.add(pin);
            map.getOverlays().add(pin);
        }
        if (layer != R.id.layerReal) {
            for (Lore lore : Lore.ALL) {
                Marker pin = new Marker(map);
                pin.setPosition(new GeoPoint(lore.lat, lore.lon));
                pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                pin.setIcon(androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_pin_legend));
                pin.setOnMarkerClickListener((marker, view) -> {
                    showLore(lore);
                    return true;
                });
                pins.add(pin);
                map.getOverlays().add(pin);
            }
        }
        map.invalidate();
    }

    private void showLore(Lore lore) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(lore.title)
                .setMessage(lore.tag.display(this) + "\n📍 " + lore.place + " · "
                        + getString(R.string.lore_archive_label) + "\n\n" + lore.text)
                .setPositiveButton(R.string.pin_close, null)
                .setNeutralButton(getString(R.string.lore_real_news, lore.city()), (dialog, item) -> showRealNews(lore))
                .show();
    }

    /** The other half of a legend: what the real news says about the same town, one tap from the tale. */
    private void showRealNews(Lore lore) {
        showMessage(getString(R.string.lore_real_loading, lore.city()));
        IO.execute(() -> {
            List<NewsItem> found = new ArrayList<>();
            try {
                Set<String> urls = new HashSet<>();
                for (NewsItem item : NewsHub.shared().search("\"" + lore.city() + "\"", 20)) {
                    if (ArticleView.isArticleUrl(item.url) && urls.add(item.url)) found.add(item);
                    if (found.size() == 6) break;
                }
            } catch (IOException e) {
                found.clear();
            }
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (found.isEmpty()) {
                    showMessage(getString(R.string.lore_real_none, lore.city()));
                    return;
                }
                String[] titles = new String[found.size()];
                for (int i = 0; i < titles.length; i++) titles[i] = found.get(i).title;
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(getString(R.string.lore_real_title, lore.city()))
                        .setItems(titles, (dialog, which) -> {
                            NewsItem item = found.get(which);
                            startActivity(ArticleView.intent(this, item.title, item.url, item.author, item.description));
                        })
                        .setNegativeButton(R.string.pin_close, null)
                        .show();
            });
        });
    }

    /** Under the real headlines, point at the archive's legends that belong to the same place. */
    private void showLoreHere() {
        TextView link = findViewById(R.id.mapLoreLink);
        List<Lore> here = new ArrayList<>();
        if (place != null && layerGroup.getCheckedButtonId() != R.id.layerReal) {
            for (Lore lore : Lore.ALL) if (lore.near(place, scale())) here.add(lore);
        }
        if (here.isEmpty()) {
            link.setVisibility(View.GONE);
            return;
        }
        link.setText(here.size() == 1 ? getString(R.string.lore_here_one) : getString(R.string.lore_here, here.size()));
        link.setVisibility(View.VISIBLE);
        link.setOnClickListener(view -> {
            if (here.size() == 1) {
                showLore(here.get(0));
                return;
            }
            String[] titles = new String[here.size()];
            for (int i = 0; i < titles.length; i++) titles[i] = here.get(i).title;
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.lore_here_title)
                    .setItems(titles, (dialog, which) -> showLore(here.get(which)))
                    .setNegativeButton(R.string.pin_close, null)
                    .show();
        });
    }

    private void showPost(BeneathLoader.Post post, boolean legend) {
        String text = post.text == null ? "" : post.text.trim();
        String excerpt = text.length() > 280 ? text.substring(0, 280) + "…" : text;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(post.title)
                .setMessage(post.tag.display(this) + (post.location == null ? "" : "\n📍 " + post.location)
                        + "\n\n" + excerpt)
                .setPositiveButton(R.string.pin_open, (dialog, item) -> startActivity(CloudGroups.address(
                        new Intent(this, ScannedArticleActivity.class),
                        CloudGroups.root().child("syncedGroups").child(post.owner).child(post.room))
                        .putExtra(CloudGroups.ARTICLE, post.id)))
                .setNegativeButton(R.string.pin_close, null)
                .show();
    }

    private int scale() {
        int id = scaleGroup.getCheckedButtonId();
        return id == R.id.scaleLocal ? Place.LOCAL : id == R.id.scaleRegion ? Place.REGION : Place.COUNTRY;
    }

    private void zoomForScale() {
        map.getController().animateTo(new GeoPoint(place.lat, place.lon), (double) ZOOM[scale()], 600L);
    }

    private void useMyLocation() {
        if (!LocationHelper.hasPermission(this)) {
            locationPermission.launch(LocationHelper.PERMISSIONS);
            return;
        }
        status.setText(R.string.map_locating);
        LocationHelper.find(this, location -> {
            if (location == null) {
                status.setText(R.string.map_location_unavailable);
                return;
            }
            scaleGroup.check(R.id.scaleLocal);
            select(location.getLatitude(), location.getLongitude(), true);
        });
    }

    /** Names the tapped point, drops the marker and loads its news. */
    private void select(double lat, double lon, boolean zoom) {
        int request = ++generation;
        showMarker(lat, lon);
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.map_finding_place);
        IO.execute(() -> {
            Place found;
            try {
                found = PlaceLookup.reverse(lat, lon);
            } catch (IOException e) {
                found = null;
            }
            Place result = found;
            runOnUiThread(() -> {
                if (isFinishing() || request != generation) return;
                if (result == null || result.name(Place.COUNTRY) == null) {
                    progress.setVisibility(View.GONE);
                    status.setText(result == null ? R.string.map_place_failed : R.string.map_no_place);
                    return;
                }
                place = result;
                if (zoom) zoomForScale();
                search();
            });
        });
    }

    private void showMarker(double lat, double lon) {
        if (marker == null) {
            marker = new Marker(map);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            map.getOverlays().add(marker);
        }
        marker.setPosition(new GeoPoint(lat, lon));
        map.invalidate();
    }

    private void search() {
        int request = ++generation;
        String name = place.name(scale());
        placeLabel.setText(getString(R.string.map_place_label, name));
        boolean events = kindGroup.getCheckedButtonId() == R.id.kindEvents;
        String query = "\"" + name.replace("\"", "") + "\"" + (events ? " AND events" : "");
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.map_loading);
        showLoreHere();
        IO.execute(() -> {
            List<Article> articles = new ArrayList<>();
            boolean failed = false;
            try {
                Set<String> urls = new HashSet<>();
                for (NewsItem item : NewsHub.shared().search(query, 50)) {
                    if (ArticleView.isArticleUrl(item.url) && urls.add(item.url)) {
                        articles.add(News_Fetcher.toArticle(item));
                    }
                }
            } catch (IOException e) {
                failed = true;
            }
            boolean error = failed;
            runOnUiThread(() -> {
                if (isFinishing() || request != generation) return;
                progress.setVisibility(View.GONE);
                adapter.submitList(articles);
                if (error) status.setText(R.string.map_news_failed);
                else if (articles.isEmpty()) status.setText(R.string.map_no_news);
                else status.setText(getString(R.string.map_stories_summary, articles.size()));
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null) {
            map.onResume();
            loadPins();
        }
    }

    @Override
    protected void onPause() {
        if (map != null) map.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        generation++;
        if (map != null) map.onDetach();
        super.onDestroy();
    }
}
