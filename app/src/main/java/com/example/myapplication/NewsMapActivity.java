package com.example.myapplication;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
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
    private HaloOverlay halo;
    private RouteOverlay routeOverlay;
    private final List<com.google.firebase.database.DataSnapshot> routeData = new ArrayList<>();
    private boolean editRoutes;
    private boolean deleting;
    private final java.util.Map<String, Marker> iconByKey = new java.util.HashMap<>();
    private com.google.firebase.database.DataSnapshot linkingFrom;
    /** Null shows every world; otherwise only legends and icons of this world. */
    private World worldFilter;
    private final List<Marker> iconPins = new ArrayList<>();
    private final List<com.google.firebase.database.DataSnapshot> iconData = new ArrayList<>();
    /** Set while the reader is choosing where to drop an emoji. */
    private String placingEmoji;
    private World placingWorld;
    private String placingNote;
    private String placingCircle;
    private final java.util.Map<String, String> circles = new java.util.LinkedHashMap<>();
    private java.util.Set<String> reportedIcons = new java.util.HashSet<>();
    private int knownUnlocked = -1;
    /** Name tags show once the map is zoomed in enough for them not to pile up. */
    private boolean labels;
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
        map.setTileSource(MapTiles.source(this));
        map.getOverlays().add(new org.osmdroid.views.overlay.CopyrightOverlay(this));
        map.setMultiTouchControls(true);
        map.setMinZoomLevel(2.0);
        map.getController().setZoom(3.0);
        map.getController().setCenter(new GeoPoint(30.0, 0.0));
        map.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint point) {
                org.osmdroid.views.overlay.infowindow.InfoWindow.closeAllInfoWindowsOn(map);
                if (placingEmoji != null) {
                    dropIcon(point);
                    return true;
                }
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

        map.addMapListener(new org.osmdroid.events.MapListener() {
            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                boolean show = event.getZoomLevel() >= 4.5;
                if (show != labels && layerGroup != null) {
                    labels = show;
                    showPins();
                }
                return false;
            }
        });
        layerGroup = findViewById(R.id.mapLayers);
        layerGroup.check(R.id.layerReal);
        // The Both layer is hidden for now, so the menu below follows the group's width.
        layerGroup.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            View menu = findViewById(R.id.mapWorldMenu);
            if (menu != null && r - l > 0 && menu.getLayoutParams().width != r - l) {
                menu.getLayoutParams().width = r - l;
                menu.requestLayout();
            }
        });
        layerGroup.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) {
                applyBaseMap();
                showPins();
                showLoreHere();
            }
        });
        setUpWorlds();
        setUpTools();
        CloudSave.restoreIfFresh(this, currentUid, () -> runOnUiThread(() -> showMessage(getString(R.string.cloud_restored))));
        Expedition.demo = getSharedPreferences(SignedInActivity.PREFS_NOTICES, MODE_PRIVATE).getBoolean("demo", false);
        Notifier.rescheduleFull(this, currentUid);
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
            int savedLayer = state.getInt("layer", R.id.layerReal);
            layerGroup.check(savedLayer == R.id.layerBoth ? R.id.layerReal : savedLayer);
            scaleGroup.check(state.getInt("scale", R.id.scaleCountry));
            kindGroup.check(state.getInt("kind", R.id.kindNews));
            if (state.containsKey("placeLat")) {
                select(state.getDouble("placeLat"), state.getDouble("placeLon"), false);
            }
        } else if (LocationHelper.hasPermission(this) && !Expedition.journeyActive(this, currentUid)) {
            useMyLocation();
        }
        resumeJourney(savedInstanceState == null);
    }

    /** A journey survives the app closing: put the world, layer, position and any unpicked boon back. */
    private void resumeJourney(boolean recenter) {
        if (!Story.prologueSeen(this, currentUid) || !Expedition.journeyActive(this, currentUid)) return;
        World world = World.find(Expedition.journeyWorld(this, currentUid));
        if (world != null && world != worldFilter) {
            worldFilter = world;
            setUpWorlds();
        }
        layerGroup.check(R.id.layerLegends);
        double[] at = Expedition.position(this, currentUid);
        if (recenter && at != null) {
            map.getController().setZoom(6.0);
            map.getController().setCenter(new GeoPoint(at[0], at[1]));
        }
        updatePlayer();
        if (Expedition.takePendingBuff(this, currentUid)) {
            StoryUi.chooseBuff(this, currentUid, getString(R.string.exp_journey_title, Expedition.spawnName(this, currentUid)),
                    getString(R.string.exp_journey_begin), this::updatePlayer);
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
        loadIcons();
    }

    /** Legends wear the full dusk veil, Both half of it; Real shows the plain map unless Beneath is chosen. */
    /** Swaps the base map when the style setting, layer or worldview calls for a different one. */
    /** The Start journey button: pick a world, then begin a run somewhere random. Viewing other maps never needs this. */
    private void chooseJourneyWorld() {
        if (!Story.prologueSeen(this, currentUid) || Expedition.journeyActive(this, currentUid)) return;
        World[] all = World.values();
        String[] names = new String[all.length];
        int[] picked = {0};
        for (int i = 0; i < all.length; i++) {
            names[i] = all[i].emoji + " " + all[i].title;
            if (all[i] == worldFilter) picked[0] = i;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle(R.string.start_title)
                .setSingleChoiceItems(names, picked[0], (d, which) -> picked[0] = which)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.start_go, (d, w) -> startJourney(all[picked[0]])).show();
    }

    private void startJourney(World world) {
        Notifier.askPermission(this);
        Expedition.startJourney(this, currentUid);
        Expedition.setJourneyWorld(this, currentUid, world.id);
        worldFilter = world;
        setUpWorlds();
        if (layerGroup.getCheckedButtonId() == R.id.layerLegends) {
            applyBaseMap();
            showPins();
        } else {
            layerGroup.check(R.id.layerLegends);
        }
        double[] start = Expedition.position(this, currentUid);
        map.getController().setZoom(6.0);
        map.getController().setCenter(new GeoPoint(start[0], start[1]));
        Sfx.play(this, R.raw.sfx_door);
        updatePlayer();
        Runnable pick = () -> {
            if (Expedition.takePendingBuff(this, currentUid)) {
                StoryUi.chooseBuff(this, currentUid, getString(R.string.exp_journey_title, Expedition.spawnName(this, currentUid)),
                        getString(R.string.exp_journey_begin), this::updatePlayer);
            }
        };
        if (world == World.PIRATE) {
            // Each world can open with its own cover picture.
            StoryUi.picture(this, R.drawable.story_viking, getString(R.string.cover_pirate))
                    .setTitle(world.title).setCancelable(false)
                    .setPositiveButton(R.string.cover_go, (d, w) -> pick.run()).show();
        } else {
            pick.run();
        }
    }

    /** Returning home banks the haul. Called from the Journal, and on launch since a journey cannot outlive the screen. */
    private void endJourney() {
        if (currentUid == null || !Story.prologueSeen(this, currentUid) || !Expedition.journeyActive(this, currentUid)) return;
        int[] back = Expedition.returnHome(this, currentUid);
        showMessage(getString(R.string.exp_returned, back[0], back[1]));
        updatePlayer();
    }

    /** Tapping a pin opens two buttons beside it: View (the story) or Travel (set out for it on a journey). */
    private boolean pinTapped(Marker marker, String name, Runnable view) {
        org.osmdroid.views.overlay.infowindow.InfoWindow.closeAllInfoWindowsOn(map);
        if (linkingFrom != null || placingEmoji != null) {
            view.run();
            return true;
        }
        GeoPoint at = marker.getPosition();
        marker.setInfoWindow(new PinActions(map, view, () -> {
            if (!Expedition.journeyActive(this, currentUid)) {
                showMessage(getString(R.string.pin_need_journey));
                return;
            }
            StoryUi.confirmTravel(this, currentUid, name, at.getLatitude(), at.getLongitude(), this::updatePlayer);
        }));
        marker.showInfoWindow();
        return true;
    }

    private void applyBaseMap() {
        boolean legends = layerGroup != null && layerGroup.getCheckedButtonId() != R.id.layerReal;
        org.osmdroid.tileprovider.tilesource.ITileSource wanted = MapTiles.source(this, legends, worldFilter);
        if (!wanted.name().equals(map.getTileProvider().getTileSource().name())) map.setTileSource(wanted);
        // The scanned antique map has no detail past about zoom 7; stop there and open on the Caribbean.
        boolean antique = wanted.name().startsWith("Allmaps");
        map.setMaxZoomLevel(antique ? 7.0 : (double) wanted.getMaximumZoomLevel());
        if (antique && map.getZoomLevelDouble() > 7.0) {
            map.getController().setZoom(5.0);
            map.getController().setCenter(new GeoPoint(18.0, -75.0));
        }
    }

    private void applyVeil(int layer) {
        float strength = layer == R.id.layerLegends ? 1f : layer == R.id.layerBoth ? 0.5f : 0f;
        if (Realm.beneath(this)) strength = Math.max(strength, 0.35f);
        // A Mapbox style already carries its own look, so the purple veil is only for OpenStreetMap.
        if (!map.getTileProvider().getTileSource().name().equals(
                org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK.name())) strength = 0f;
        map.getOverlayManager().getTilesOverlay().setColorFilter(Realm.mapTint(strength));
    }

    private static String city(String location) {
        if (location == null || location.trim().isEmpty()) return null;
        int comma = location.indexOf(',');
        return (comma < 0 ? location : location.substring(0, comma)).trim();
    }

    private boolean worldShown(World world) {
        return worldFilter == null || worldFilter == world;
    }

    private void showPins() {
        if (map == null) return;
        map.getOverlays().removeAll(pins);
        pins.clear();
        map.getOverlays().removeAll(iconPins);
        iconPins.clear();
        iconByKey.clear();
        if (halo != null) map.getOverlays().remove(halo);
        halo = null;
        if (routeOverlay != null) map.getOverlays().remove(routeOverlay);
        routeOverlay = null;
        int layer = layerGroup.getCheckedButtonId();
        applyVeil(layer);
        labels = map.getZoomLevelDouble() >= 4.5;
        boolean night = Night.isNight(this);
        List<Marker> markers = new ArrayList<>();
        List<GeoPoint> glowPoints = new ArrayList<>();
        List<GeoPoint> realPoints = new ArrayList<>();
        for (BeneathLoader.Post post : posts) {
            if (post.lat == null || post.lon == null) continue;
            boolean legend = post.tag.beneath;
            if (layer == R.id.layerReal && legend || layer == R.id.layerLegends && !legend) continue;
            if (legend && !worldShown(post.world)) continue;
            Marker pin = new Marker(map);
            GeoPoint point = new GeoPoint(post.lat, post.lon);
            pin.setPosition(point);
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            String name = city(post.location);
            String label = labels ? (name == null ? post.title : name) : null;
            if (legend) {
                boolean glow = post.world.glowsAtNight == night;
                pin.setIcon(PinStyle.legend(this, post.world, label, false));
                pin.setAlpha(glow ? 1f : 0.5f);
                if (glow) glowPoints.add(point);
            } else {
                pin.setIcon(PinStyle.pin(this, false, label));
                realPoints.add(point);
            }
            pin.setOnMarkerClickListener((marker, view) -> pinTapped(marker, name == null ? post.title : name, () -> showPost(post, legend)));
            markers.add(pin);
        }
        if (layer != R.id.layerReal) {
            for (Lore lore : Lore.ALL) {
                if (!worldShown(lore.world)) continue;
                boolean open = Unlocks.has(this, currentUid, lore);
                boolean glow = open && lore.world.glowsAtNight == night;
                Marker pin = new Marker(map);
                GeoPoint point = new GeoPoint(lore.lat, lore.lon);
                pin.setPosition(point);
                pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                String label = !labels ? null : open ? lore.city() : getString(R.string.sealed_label);
                pin.setIcon(PinStyle.legend(this, lore.world, label, !open));
                pin.setAlpha(!open ? 0.7f : glow ? 1f : 0.5f);
                pin.setOnMarkerClickListener((marker, view) -> pinTapped(marker, open ? lore.city() : getString(R.string.sealed_label), () -> showLore(lore)));
                markers.add(pin);
                if (glow) glowPoints.add(point);
            }
            // Icons that readers placed to build out a worldview.
            for (com.google.firebase.database.DataSnapshot icon : iconData) {
                World world = World.find(icon.child("world").getValue(String.class));
                Double lat = icon.child("lat").getValue(Double.class);
                Double lon = icon.child("lon").getValue(Double.class);
                String emoji = icon.child("emoji").getValue(String.class);
                String circle = icon.child("circle").getValue(String.class);
                if (world == null || lat == null || lon == null || emoji == null || !worldShown(world)) continue;
                if (reportedIcons.contains(icon.getKey())) continue;
                if (circle != null && !circles.containsKey(circle)) continue;
                Marker sticker = new Marker(map);
                sticker.setPosition(new GeoPoint(lat, lon));
                sticker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                Double scale = icon.child("size").getValue(Double.class);
                sticker.setIcon(PinStyle.sticker(this, world, emoji, scale == null ? 1f : scale.floatValue(), deleting));
                boolean mine = currentUid.equals(icon.child("author").getValue(String.class));
                // In edit mode your own icons can be long-pressed and dragged to a new spot.
                sticker.setDraggable(editRoutes && mine);
                sticker.setOnMarkerDragListener(new Marker.OnMarkerDragListener() {
                    @Override
                    public void onMarkerDrag(Marker marker) {}

                    @Override
                    public void onMarkerDragStart(Marker marker) {}

                    @Override
                    public void onMarkerDragEnd(Marker marker) {
                        java.util.Map<String, Object> move = new java.util.HashMap<>();
                        move.put("lat", Math.round(marker.getPosition().getLatitude() * 1000) / 1000.0);
                        move.put("lon", Math.round(marker.getPosition().getLongitude() * 1000) / 1000.0);
                        MapIcons.root().child(icon.getKey()).updateChildren(move, (error, ref) -> {
                            if (error != null) showMessage(error.getMessage());
                            loadIcons();
                        });
                    }
                });
                sticker.setOnMarkerClickListener((marker, view) -> {
                    if (deleting) confirmDelete(icon);
                    else if (linkingFrom != null) finishLink(icon, world);
                    else showIcon(icon, world);
                    return true;
                });
                iconPins.add(sticker);
                iconByKey.put(icon.getKey(), sticker);
            }
            buildRoutes();
        }
        // Underneath the pins, the Both layer joins glowing legends to nearby real stories and ripples around them.
        if (layer == R.id.layerBoth || layer == R.id.layerLegends) {
            halo = new HaloOverlay(this, glowPoints, layer == R.id.layerBoth ? realPoints : new ArrayList<>());
            map.getOverlays().add(halo);
        }
        pins.addAll(markers);
        map.getOverlays().addAll(markers);
        map.getOverlays().addAll(iconPins);
        // Routes are drawn last, above the icons.
        if (routeOverlay != null) map.getOverlays().add(routeOverlay);
        map.invalidate();
    }

    /** Worldview picker: a collapsed drop-down by default, or chips when Settings asks for them. */
    private void setUpWorlds() {
        boolean menu = Realm.worldMenu(this);
        View scroll = findViewById(R.id.mapWorldScroll);
        View menuBox = findViewById(R.id.mapWorldMenu);
        scroll.setVisibility(menu ? View.GONE : View.VISIBLE);
        menuBox.setVisibility(menu ? View.VISIBLE : View.GONE);
        World[] all = World.values();
        if (menu) {
            List<String> labels = new ArrayList<>();
            labels.add("");
            for (World world : all) labels.add(world.emoji + " " + world.title);
            com.google.android.material.textfield.MaterialAutoCompleteTextView text = findViewById(R.id.mapWorldMenuText);
            text.setAdapter(new android.widget.ArrayAdapter<String>(NewsMapActivity.this,
                    android.R.layout.simple_dropdown_item_1line, labels) {
                @Override
                public View getView(int position, View convert, ViewGroup parent) {
                    TextView row = (TextView) super.getView(position, convert, parent);
                    if (position == 0) {
                        // The first entry is the whole map, shown as a globe instead of words.
                        Drawable globe = androidx.core.content.ContextCompat.getDrawable(NewsMapActivity.this, R.drawable.ic_globe);
                        row.setCompoundDrawablesRelativeWithIntrinsicBounds(globe, null, null, null);
                        row.setContentDescription(getString(R.string.world_all));
                    } else {
                        row.setCompoundDrawablesRelative(null, null, null, null);
                        row.setContentDescription(null);
                    }
                    return row;
                }

                @Override
                public android.widget.Filter getFilter() {
                    // Every world stays listed, whatever the field currently shows.
                    return new android.widget.Filter() {
                        @Override
                        protected FilterResults performFiltering(CharSequence constraint) {
                            FilterResults all = new FilterResults();
                            all.values = labels;
                            all.count = labels.size();
                            return all;
                        }

                        @Override
                        protected void publishResults(CharSequence constraint, FilterResults results) {
                            notifyDataSetChanged();
                        }
                    };
                }
            });
            text.setDropDownWidth((int) (300 * getResources().getDisplayMetrics().density));
            text.setSingleLine(true);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            // The field is narrow, so it shows the world's name without the bracketed note.
            text.setText(worldFilter == null ? "" : worldFilter.emoji + " " + worldFilter.title.split(" \\(")[0], false);
            text.setOnItemClickListener((parent, item, position, id) -> {
                worldFilter = position == 0 ? null : all[position - 1];
                applyBaseMap();
                text.setText(worldFilter == null ? "" : worldFilter.emoji + " " + worldFilter.title.split(" \\(")[0], false);
                showPins();
                showLoreHere();
            });
            return;
        }
        com.google.android.material.chip.ChipGroup group = findViewById(R.id.mapWorlds);
        group.removeAllViews();
        for (int i = -1; i < all.length; i++) {
            World world = i < 0 ? null : all[i];
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
            chip.setId(View.generateViewId());
            if (world == null) {
                chip.setChipIcon(androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_globe));
                chip.setChipIconVisible(true);
                chip.setContentDescription(getString(R.string.world_all));
            } else {
                chip.setText(world.emoji + " " + world.title);
            }
            chip.setCheckable(true);
            int surface = com.google.android.material.color.MaterialColors.getColor(chip,
                    com.google.android.material.R.attr.colorSurface);
            int picked = com.google.android.material.color.MaterialColors.getColor(chip,
                    com.google.android.material.R.attr.colorSecondaryContainer);
            chip.setChipBackgroundColor(new android.content.res.ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{picked, (surface & 0x00FFFFFF) | 0xE6000000}));
            chip.setOnClickListener(view -> {
                worldFilter = world;
                applyBaseMap();
                showPins();
                showLoreHere();
            });
            group.addView(chip);
            if (world == worldFilter) group.check(chip.getId());
        }
    }

    private void setUpTools() {
        // Placing icons by hand is switched off: the journey supplies the map's places.
        findViewById(R.id.mapAddIcon).setVisibility(View.GONE);
        findViewById(R.id.mapEditRoutes).setVisibility(View.GONE);
        findViewById(R.id.mapAddIcon).setOnClickListener(view -> chooseIcon());
        findViewById(R.id.mapPlacing).setOnClickListener(view -> stopPlacing());
        findViewById(R.id.mapEditRoutes).setOnClickListener(view -> {
            editRoutes = !editRoutes;
            if (!editRoutes) deleting = false;
            findViewById(R.id.mapDelete).setVisibility(editRoutes ? View.VISIBLE : View.GONE);
            findViewById(R.id.mapDelete).setAlpha(0.6f);
            if (routeOverlay != null) routeOverlay.editing = editRoutes;
            showPins();
            ((com.google.android.material.button.MaterialButton) view).setAlpha(editRoutes ? 1f : 0.6f);
            showMessage(getString(editRoutes ? R.string.route_edit_on : R.string.route_edit_off));
            map.invalidate();
        });
        findViewById(R.id.mapEditRoutes).setAlpha(0.6f);
        findViewById(R.id.mapDelete).setOnClickListener(view -> {
            deleting = !deleting;
            view.setAlpha(deleting ? 1f : 0.6f);
            showPins();
            showMessage(getString(deleting ? R.string.icon_delete_on : R.string.icon_delete_off));
            map.invalidate();
        });
        findViewById(R.id.mapHistory).setOnClickListener(view -> showHistory());
        findViewById(R.id.mapStory).setOnClickListener(view -> StoryUi.journal(this, currentUid, place, this::endJourney, null));
        findViewById(R.id.mapStart).setOnClickListener(view -> chooseJourneyWorld());
        findViewById(R.id.mapHud).setOnClickListener(view -> findViewById(R.id.mapStory).performClick());
        if (!Story.prologueSeen(this, currentUid)) StoryUi.prologue(this, currentUid, 0, null);
        reportedIcons = IconSocial.hidden(this, currentUid);
        loadCircles();
    }

    /** A sheet to pick a world, an emoji and an optional note; then the next tap on the map places it. */
    private void chooseIcon() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(this);
        title.setText(R.string.place_title);
        title.setTextAppearance(R.style.TextAppearance_Discuss_Heading);
        box.addView(title);

        World[] worlds = World.values();
        World[] chosen = {worldFilter == null ? World.PARALLEL : worldFilter};
        String[] emoji = {chosen[0].icons[0]};
        TextView tagline = new TextView(this);
        tagline.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        com.google.android.material.chip.ChipGroup worldGroup = new com.google.android.material.chip.ChipGroup(this);
        worldGroup.setSingleSelection(true);
        worldGroup.setSelectionRequired(true);
        com.google.android.material.chip.ChipGroup iconGroup = new com.google.android.material.chip.ChipGroup(this);
        iconGroup.setSingleSelection(true);
        iconGroup.setSelectionRequired(true);
        Runnable fillIcons = () -> {
            iconGroup.removeAllViews();
            tagline.setText(chosen[0].tagline);
            for (String icon : chosen[0].icons) {
                com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
                chip.setId(View.generateViewId());
                Drawable glyph = Glyphs.drawable(this, icon);
                if (glyph != null) {
                    glyph.setTint(com.google.android.material.color.MaterialColors.getColor(chip,
                            com.google.android.material.R.attr.colorOnSurface));
                    chip.setChipIcon(glyph);
                    chip.setChipIconVisible(true);
                    chip.setChipIconSize(28 * getResources().getDisplayMetrics().density);
                    chip.setText(" ");
                } else {
                    chip.setText(icon);
                    chip.setTextSize(24);
                }
                chip.setCheckable(true);
                chip.setOnClickListener(v -> emoji[0] = icon);
                iconGroup.addView(chip);
                if (icon.equals(emoji[0])) iconGroup.check(chip.getId());
            }
            if (iconGroup.getCheckedChipId() == View.NO_ID) {
                emoji[0] = chosen[0].icons[0];
                iconGroup.check(iconGroup.getChildAt(0).getId());
            }
        };
        for (World world : worlds) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(world.emoji + " " + world.title);
            chip.setCheckable(true);
            chip.setOnClickListener(v -> {
                chosen[0] = world;
                emoji[0] = world.icons[0];
                fillIcons.run();
            });
            worldGroup.addView(chip);
            if (world == chosen[0]) worldGroup.check(chip.getId());
        }
        box.addView(worldGroup);
        box.addView(tagline);
        box.addView(iconGroup);
        fillIcons.run();

        com.google.android.material.textfield.TextInputLayout noteBox = new com.google.android.material.textfield.TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        noteBox.setHint(getString(R.string.place_note_hint));
        com.google.android.material.textfield.TextInputEditText note = new com.google.android.material.textfield.TextInputEditText(noteBox.getContext());
        note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MapIcons.NOTE_LIMIT)});
        noteBox.addView(note);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = pad / 2;
        box.addView(noteBox, noteParams);

        final String[] circleChoice = {null};
        if (!circles.isEmpty()) {
            TextView visibleTo = new TextView(this);
            visibleTo.setText(R.string.place_visible_to);
            visibleTo.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
            visibleTo.setPadding(0, pad / 2, 0, 0);
            box.addView(visibleTo);
            com.google.android.material.chip.ChipGroup who = new com.google.android.material.chip.ChipGroup(this);
            who.setSingleSelection(true);
            who.setSelectionRequired(true);
            com.google.android.material.chip.Chip everyone = new com.google.android.material.chip.Chip(this);
            everyone.setId(View.generateViewId());
            everyone.setText(R.string.place_everyone);
            everyone.setCheckable(true);
            everyone.setOnClickListener(v -> circleChoice[0] = null);
            who.addView(everyone);
            who.check(everyone.getId());
            for (java.util.Map.Entry<String, String> circle : circles.entrySet()) {
                com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
                chip.setId(View.generateViewId());
                chip.setText("\uD83D\uDD12 " + circle.getValue());
                chip.setCheckable(true);
                chip.setOnClickListener(v -> circleChoice[0] = circle.getKey());
                who.addView(chip);
            }
            box.addView(who);
        }

        com.google.android.material.button.MaterialButton go = new com.google.android.material.button.MaterialButton(this);
        go.setText(R.string.place_action);
        go.setOnClickListener(v -> {
            placingEmoji = emoji[0];
            placingWorld = chosen[0];
            placingNote = note.getText() == null ? "" : note.getText().toString();
            placingCircle = circleChoice[0];
            dialog.dismiss();
            showPlacingBanner();
        });
        LinearLayout.LayoutParams goParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goParams.topMargin = pad / 2;
        box.addView(go, goParams);
        dialog.setContentView(box);
        dialog.show();
    }

    private void showPlacingBanner() {
        TextView banner = findViewById(R.id.mapPlacing);
        banner.setText(getString(R.string.place_banner, Glyphs.text(placingEmoji, placingWorld)));
        banner.setVisibility(View.VISIBLE);
        sheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
    }

    private void stopPlacing() {
        placingEmoji = null;
        placingWorld = null;
        placingCircle = null;
        linkingFrom = null;
        findViewById(R.id.mapPlacing).setVisibility(View.GONE);
    }

    private void dropIcon(GeoPoint point) {
        MapIcons.root().push().setValue(MapIcons.entry(currentUid, placingEmoji, placingWorld,
                point.getLatitude(), point.getLongitude(), placingNote, placingCircle), (error, ref) -> {
            if (error != null) showMessage(error.getMessage());
            else {
                showMessage(getString(R.string.place_done));
                loadIcons();
            }
        });
        stopPlacing();
    }

    private void loadIcons() {
        MapIcons.root().orderByChild("createdAt").limitToLast(300).get().addOnCompleteListener(task -> {
            if (isFinishing() || !task.isSuccessful() || task.getResult() == null) return;
            iconData.clear();
            for (com.google.firebase.database.DataSnapshot icon : task.getResult().getChildren()) iconData.add(icon);
            MapIcons.routes().orderByChild("createdAt").limitToLast(300).get().addOnCompleteListener(routes -> {
                if (isFinishing()) return;
                routeData.clear();
                if (routes.isSuccessful() && routes.getResult() != null) {
                    for (com.google.firebase.database.DataSnapshot route : routes.getResult().getChildren()) routeData.add(route);
                }
                showPins();
            });
        });
    }

    private void buildRoutes() {
        java.util.Map<String, GeoPoint> spots = new java.util.HashMap<>();
        for (com.google.firebase.database.DataSnapshot icon : iconData) {
            Double lat = icon.child("lat").getValue(Double.class);
            Double lon = icon.child("lon").getValue(Double.class);
            if (lat != null && lon != null && World.PIRATE.id.equals(icon.child("world").getValue(String.class))) {
                spots.put(icon.getKey(), new GeoPoint(lat, lon));
            }
        }
        List<RouteOverlay.Route> routes = new ArrayList<>();
        if (worldShown(World.PIRATE)) {
            for (com.google.firebase.database.DataSnapshot data : routeData) {
                GeoPoint from = spots.get(data.child("from").getValue(String.class));
                GeoPoint to = spots.get(data.child("to").getValue(String.class));
                if (from == null || to == null) continue;
                RouteOverlay.Route route = new RouteOverlay.Route();
                route.id = data.getKey();
                route.from = from;
                route.to = to;
                Double cx = data.child("cx").getValue(Double.class);
                Double cy = data.child("cy").getValue(Double.class);
                if (cx != null && cy != null) route.control = new GeoPoint(cx, cy);
                route.own = currentUid.equals(data.child("author").getValue(String.class));
                routes.add(route);
            }
        }
        if (routes.isEmpty()) return;
        routeOverlay = new RouteOverlay(this, routes, new RouteOverlay.Listener() {
            @Override
            public void bent(RouteOverlay.Route route, GeoPoint control) {
                java.util.Map<String, Object> update = new java.util.HashMap<>();
                update.put("cx", Math.round(control.getLatitude() * 10000) / 10000.0);
                update.put("cy", Math.round(control.getLongitude() * 10000) / 10000.0);
                MapIcons.routes().child(route.id).updateChildren(update, (error, ref) -> {
                    if (error != null) showMessage(error.getMessage());
                    loadIcons();
                });
                route.control = control;
            }

            @Override
            public void tapped(RouteOverlay.Route route) {
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(NewsMapActivity.this)
                        .setTitle(R.string.route_remove_title)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.icon_delete, (d, which) ->
                                MapIcons.routes().child(route.id).removeValue((error, ref) -> loadIcons()))
                        .show();
            }
        });
        routeOverlay.editing = editRoutes;
    }

    private void startLink(com.google.android.material.bottomsheet.BottomSheetDialog from,
                           com.google.firebase.database.DataSnapshot icon) {
        from.dismiss();
        linkingFrom = icon;
        TextView banner = findViewById(R.id.mapPlacing);
        banner.setText(R.string.route_banner);
        banner.setVisibility(View.VISIBLE);
        sheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
    }

    private void finishLink(com.google.firebase.database.DataSnapshot icon, World world) {
        com.google.firebase.database.DataSnapshot first = linkingFrom;
        if (world != World.PIRATE) {
            showMessage(getString(R.string.route_need_pirate));
            return;
        }
        if (icon.getKey() != null && icon.getKey().equals(first.getKey())) {
            showMessage(getString(R.string.route_same));
            return;
        }
        stopPlacing();
        MapIcons.routes().push().setValue(MapIcons.route(currentUid, first.getKey(), icon.getKey()), (error, ref) -> {
            if (error != null) showMessage(error.getMessage());
            else {
                showMessage(getString(R.string.route_done));
                loadIcons();
            }
        });
    }

    private void writeStory(com.google.firebase.database.DataSnapshot icon) {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(pad, pad / 2, pad, 0);
        com.google.android.material.textfield.TextInputLayout titleBox = new com.google.android.material.textfield.TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        titleBox.setHint(getString(R.string.icon_story_title_hint));
        com.google.android.material.textfield.TextInputEditText title = new com.google.android.material.textfield.TextInputEditText(titleBox.getContext());
        title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MapIcons.STORY_TITLE_LIMIT)});
        title.setText(icon.child("title").getValue(String.class));
        titleBox.addView(title);
        form.addView(titleBox);
        com.google.android.material.textfield.TextInputLayout textBox = new com.google.android.material.textfield.TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        textBox.setHint(getString(R.string.icon_story_text_hint));
        com.google.android.material.textfield.TextInputEditText text = new com.google.android.material.textfield.TextInputEditText(textBox.getContext());
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MapIcons.STORY_LIMIT)});
        text.setMinLines(4);
        text.setGravity(android.view.Gravity.TOP);
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setText(icon.child("story").getValue(String.class));
        textBox.addView(text);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = pad / 2;
        form.addView(textBox, params);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.icon_story_write)
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_done, (d, which) -> {
                    java.util.Map<String, Object> update = new java.util.HashMap<>();
                    String t = title.getText() == null ? "" : title.getText().toString().trim();
                    String body = text.getText() == null ? "" : text.getText().toString().trim();
                    update.put("title", t.isEmpty() ? null : t);
                    update.put("story", body.isEmpty() ? null : body);
                    MapIcons.root().child(icon.getKey()).updateChildren(update, (error, ref) -> {
                        if (error != null) showMessage(error.getMessage());
                        else loadIcons();
                    });
                })
                .show();
    }

    private void showIcon(com.google.firebase.database.DataSnapshot icon, World world) {
        String note = icon.child("note").getValue(String.class);
        String storyTitle = icon.child("title").getValue(String.class);
        String story = icon.child("story").getValue(String.class);
        boolean own = currentUid.equals(icon.child("author").getValue(String.class));
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        TextView kicker = new TextView(this);
        String circleKey = icon.child("circle").getValue(String.class);
        kicker.setText(Glyphs.text(icon.child("emoji").getValue(String.class), world) + "  " + world.title
                + (circleKey != null && circles.containsKey(circleKey) ? "  \uD83D\uDD12 " + circles.get(circleKey) : ""));
        kicker.setTextAppearance(R.style.TextAppearance_Discuss_Kicker);
        box.addView(kicker);
        TextView head = new TextView(this);
        head.setText(story == null ? (note == null || note.isEmpty() ? world.tagline : note) : (storyTitle == null ? world.tagline : storyTitle));
        head.setTextAppearance(R.style.TextAppearance_Discuss_Heading);
        box.addView(head);
        if (story != null) {
            TextView body = new TextView(this);
            body.setText(story);
            body.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
            body.setTextSize(16);
            body.setPadding(0, pad / 2, 0, 0);
            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            scroll.addView(body);
            box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (world == World.PIRATE) addHunt(box, icon, own, pad);
        if (own && editRoutes) {
            TextView sizeLabel = new TextView(this);
            sizeLabel.setText(R.string.icon_size);
            sizeLabel.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
            sizeLabel.setPadding(0, pad / 2, 0, 0);
            box.addView(sizeLabel);
            Double current = icon.child("size").getValue(Double.class);
            com.google.android.material.slider.Slider slider = new com.google.android.material.slider.Slider(this);
            slider.setValueFrom(MapIcons.SIZE_MIN);
            slider.setValueTo(MapIcons.SIZE_MAX);
            slider.setStepSize(0.1f);
            slider.setValue(current == null ? 1f : Math.max(MapIcons.SIZE_MIN, Math.min(MapIcons.SIZE_MAX, current.floatValue())));
            slider.addOnChangeListener((s, value, fromUser) -> {
                // Preview the new size on the map while the slider moves.
                Marker live = iconByKey.get(icon.getKey());
                String glyph = icon.child("emoji").getValue(String.class);
                if (live != null && glyph != null) {
                    live.setIcon(PinStyle.sticker(this, world, glyph, value));
                    map.invalidate();
                }
            });
            slider.addOnSliderTouchListener(new com.google.android.material.slider.Slider.OnSliderTouchListener() {
                @Override
                public void onStartTrackingTouch(com.google.android.material.slider.Slider s) {}

                @Override
                public void onStopTrackingTouch(com.google.android.material.slider.Slider s) {
                    java.util.Map<String, Object> resize = new java.util.HashMap<>();
                    resize.put("size", Math.round(s.getValue() * 10) / 10.0);
                    MapIcons.root().child(icon.getKey()).updateChildren(resize, (error, ref) -> {
                        if (error != null) showMessage(error.getMessage());
                        else loadIcons();
                    });
                }
            });
            box.addView(slider);
        }
        if (!own) StoryUi.collect(this, Story.Fragment.PEER);
        IconSocial.attach(this, box, icon, currentUid, own, new IconSocial.Host() {
            @Override
            public void continued() {
                StoryUi.collect(NewsMapActivity.this, Story.Fragment.PEER);
            }

            @Override
            public void message(String text) {
                showMessage(text);
            }

            @Override
            public void reload() {
                reportedIcons = IconSocial.hidden(NewsMapActivity.this, currentUid);
                showPins();
            }
        }, dialog::dismiss);
        TextView by = new TextView(this);
        by.setText(own ? R.string.icon_own : R.string.icon_other);
        by.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        by.setPadding(0, pad / 2, 0, pad / 2);
        box.addView(by);
        if (own) box.addView(sheetButton(own && story != null ? R.string.icon_story_edit : R.string.icon_story_write,
                v -> {
                    dialog.dismiss();
                    writeStory(icon);
                }));
        if (world == World.PIRATE) box.addView(sheetButton(R.string.route_link, v -> startLink(dialog, icon)));
        if (own) box.addView(sheetButton(R.string.icon_delete, v -> {
            dialog.dismiss();
            removeIcon(icon);
        }));
        dialog.setContentView(box);
        dialog.show();
    }

    /** Pirate marks can carry a riddle; routes decide the order in which marks are found. */
    private void addHunt(LinearLayout box, com.google.firebase.database.DataSnapshot icon, boolean own, int pad) {
        String key = icon.getKey();
        java.util.Set<String> leadsHere = new java.util.HashSet<>();
        for (com.google.firebase.database.DataSnapshot route : routeData) {
            if (key.equals(route.child("to").getValue(String.class))) {
                String from = route.child("from").getValue(String.class);
                if (from != null) leadsHere.add(from);
            }
        }
        String clue = icon.child("clue").getValue(String.class);
        boolean chest = Hunt.isChest(icon.child("emoji").getValue(String.class));
        if (clue == null && leadsHere.isEmpty() && !chest && !own) return;
        boolean open = Hunt.open(this, currentUid, own, leadsHere);
        TextView line = new TextView(this);
        line.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        line.setTextSize(16);
        line.setPadding(0, pad / 2, 0, 0);
        if (!open) {
            line.setText(R.string.hunt_sealed);
            box.addView(line);
            return;
        }
        if (!own) Hunt.add(this, currentUid, key);
        StringBuilder text = new StringBuilder();
        if (clue != null) text.append("\uD83E\uDDED ").append(clue);
        if (chest && !own && !leadsHere.isEmpty()) {
            if (text.length() > 0) text.append("\n\n");
            text.append(getString(R.string.hunt_treasure));
        }
        if (text.length() > 0) {
            line.setText(text);
            box.addView(line);
        }
        if (own) box.addView(sheetButton(clue == null ? R.string.hunt_write : R.string.hunt_edit,
                v -> IconSocial.ask(this, R.string.hunt_write, Hunt.CLUE_LIMIT, clue == null ? "" : clue, value -> {
                    java.util.Map<String, Object> update = new java.util.HashMap<>();
                    update.put("clue", value);
                    MapIcons.root().child(key).updateChildren(update, (error, ref) -> {
                        if (error != null) showMessage(error.getMessage());
                        else loadIcons();
                    });
                })));
    }

    /** Circles (groups) this reader belongs to, for icons shared with just one. */
    private void loadCircles() {
        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("groupDirectory").child(currentUid)
                .get().addOnSuccessListener(snapshot -> {
                    if (isFinishing()) return;
                    circles.clear();
                    for (com.google.firebase.database.DataSnapshot owner : snapshot.getChildren()) {
                        for (com.google.firebase.database.DataSnapshot group : owner.getChildren()) {
                            String title = group.getValue(String.class);
                            if (title != null) circles.put(owner.getKey() + "/" + group.getKey(), title);
                        }
                    }
                    showPins();
                });
    }

    private void showHistory() {
        GeoPoint center = (GeoPoint) map.getMapCenter();
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        TextView head = new TextView(this);
        head.setText(R.string.history_title);
        head.setTextAppearance(R.style.TextAppearance_Discuss_Heading);
        box.addView(head);
        TextView note = new TextView(this);
        note.setText(R.string.history_loading);
        note.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        note.setPadding(0, pad / 2, 0, 0);
        box.addView(note);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.show();
        IO.execute(() -> {
            java.util.List<HistoryNearby.Entry> entries;
            try {
                entries = HistoryNearby.around(center.getLatitude(), center.getLongitude());
            } catch (java.io.IOException e) {
                runOnUiThread(() -> note.setText(R.string.history_failed));
                return;
            }
            java.util.List<HistoryNearby.Entry> shown = entries;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                note.setText(shown.isEmpty() ? getString(R.string.history_none) : getString(R.string.history_hint));
                for (HistoryNearby.Entry entry : shown) {
                    TextView row = new TextView(this);
                    row.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
                    row.setTextSize(15);
                    row.setPadding(0, pad / 2, 0, pad / 2);
                    android.text.SpannableString line = new android.text.SpannableString(
                            entry.title + (entry.summary.isEmpty() ? "" : "\n" + entry.summary));
                    line.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0,
                            entry.title.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    row.setText(line);
                    row.setOnClickListener(v -> startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(entry.url()))));
                    box.addView(row);
                }
            });
        });
    }

    private com.google.android.material.button.MaterialButton sheetButton(int label, View.OnClickListener click) {
        com.google.android.material.button.MaterialButton button = new com.google.android.material.button.MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label);
        button.setOnClickListener(click);
        return button;
    }

    private void confirmDelete(com.google.firebase.database.DataSnapshot icon) {
        String title = icon.child("title").getValue(String.class);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(title == null || title.isEmpty() ? getString(R.string.icon_delete_mode) : title)
                .setMessage(R.string.icon_delete_confirm)
                .setPositiveButton(R.string.action_remove, (d, w) -> removeIcon(icon))
                .setNegativeButton(R.string.action_cancel, null).show();
    }

    private void removeIcon(com.google.firebase.database.DataSnapshot icon) {
        // Routes that end at this icon would dangle, so they go with it.
        for (com.google.firebase.database.DataSnapshot route : routeData) {
            if (icon.getKey().equals(route.child("from").getValue(String.class))
                    || icon.getKey().equals(route.child("to").getValue(String.class))) {
                if (currentUid.equals(route.child("author").getValue(String.class))) {
                    MapIcons.routes().child(route.getKey()).removeValue();
                }
            }
        }
        MapIcons.root().child(icon.getKey()).removeValue((error, ref) -> loadIcons());
    }

    private void showLore(Lore lore) {
        ReaderSheet.Spec spec = new ReaderSheet.Spec();
        boolean open = Unlocks.has(this, currentUid, lore);
        spec.newsCity = lore.city();
        spec.unlockPlace = lore.city();
        if (!open) {
            // A sealed legend: reading something real from this place is the key.
            spec.kicker = getString(R.string.sealed_kicker);
            spec.title = getString(R.string.sealed_title, lore.city());
            spec.place = "📍 " + lore.place;
            spec.text = getString(R.string.sealed_body);
            spec.autoNews = true;
        } else {
            spec.kicker = lore.world.emoji + " " + lore.world.title + (lore.year == null ? "" : " · " + lore.year)
                    + " · " + getString(R.string.lore_archive_label);
            spec.title = lore.title;
            spec.place = "📍 " + lore.place;
            spec.text = lore.text;
            spec.echo = lore.echo;
            spec.autoNews = layerGroup.getCheckedButtonId() == R.id.layerBoth;
        }
        if (open) {
            if (lore.world == World.HISTORY) StoryUi.collect(this, Story.Fragment.ARCHIVE);
            else StoryUi.collect(this, Story.Fragment.BENEATH);
        }
        ReaderSheet.show(this, spec);
    }

    /** Under the real headlines, point at the archive's legends that belong to the same place. */
    private void showLoreHere() {
        TextView link = findViewById(R.id.mapLoreLink);
        List<Lore> here = new ArrayList<>();
        if (place != null && layerGroup.getCheckedButtonId() != R.id.layerReal) {
            for (Lore lore : Lore.ALL) if (worldShown(lore.world) && lore.near(place, scale())) here.add(lore);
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
            for (int i = 0; i < titles.length; i++) {
                Lore lore = here.get(i);
                titles[i] = Unlocks.has(this, currentUid, lore)
                        ? lore.world.emoji + " " + lore.title : "🔒 " + getString(R.string.sealed_title, lore.city());
            }
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.lore_here_title)
                    .setItems(titles, (dialog, which) -> showLore(here.get(which)))
                    .setNegativeButton(R.string.pin_close, null)
                    .show();
        });
    }

    private void showPost(BeneathLoader.Post post, boolean legend) {
        ReaderSheet.Spec spec = new ReaderSheet.Spec();
        spec.kicker = legend ? post.world.emoji + " " + post.world.title + " · " + post.tag.display(this) : post.tag.display(this);
        spec.title = post.title;
        spec.place = post.location == null || post.location.isEmpty() ? null : "📍 " + post.location;
        spec.text = post.text == null ? "" : post.text.trim();
        spec.newsCity = city(post.location);
        spec.unlockPlace = spec.newsCity;
        spec.autoNews = layerGroup.getCheckedButtonId() == R.id.layerBoth;
        spec.image = CloudGroups.root().child("syncedGroups").child(post.owner).child(post.room)
                .child("images").child(post.id);
        spec.open = () -> startActivity(CloudGroups.address(
                new Intent(this, ScannedArticleActivity.class),
                CloudGroups.root().child("syncedGroups").child(post.owner).child(post.room))
                .putExtra(CloudGroups.ARTICLE, post.id));
        ReaderSheet.show(this, spec);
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
        adapter.setUnlockPlace(name);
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
            applyBaseMap();
            setUpWorlds();
            int unlocked = Unlocks.count(this, currentUid, Lore.ALL);
            if (knownUnlocked >= 0 && unlocked > knownUnlocked) {
                showMessage(getString(R.string.unlocked_message));
            }
            knownUnlocked = unlocked;
            loadPins();
            ticker.removeCallbacks(tick);
            ticker.post(tick);
        }
    }

    private Marker playerMarker;
    private final java.util.List<Marker> nodeMarkers = new java.util.ArrayList<>();
    private String nodesKey = "";
    private org.osmdroid.views.overlay.Polyline tripLine;
    private final android.os.Handler ticker = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updatePlayer();
            ticker.postDelayed(this, 1000);
        }
    };

    /** The traveller's own icon: a gold compass disc, so players can see where they stand in the other world. */
    /** Shows the journey's marked places as "?" rifts, and redraws them only when the set changes. */
    private void syncNodes(boolean journey) {
        java.util.List<Expedition.Node> nodes = journey ? Expedition.nodes(this, currentUid) : new java.util.ArrayList<>();
        StringBuilder key = new StringBuilder();
        for (Expedition.Node node : nodes) key.append(node.name).append(node.lat);
        if (key.toString().equals(nodesKey)) return;
        nodesKey = key.toString();
        for (Marker marker : nodeMarkers) map.getOverlays().remove(marker);
        nodeMarkers.clear();
        for (Expedition.Node node : nodes) {
            Marker marker = new Marker(map);
            marker.setIcon(nodeIcon(node.type));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            marker.setPosition(new GeoPoint(node.lat, node.lon));
            marker.setTitle(node.name);
            marker.setOnMarkerClickListener((m, view) -> {
                StoryUi.visitNode(this, currentUid, node, this::updatePlayer);
                return true;
            });
            map.getOverlays().add(marker);
            nodeMarkers.add(marker);
        }
        map.invalidate();
    }

    /** A journey place, drawn by what waits there: clue chest, fight swords or shrine. */
    private android.graphics.drawable.Drawable nodeIcon(char type) {
        float d = getResources().getDisplayMetrics().density;
        int size = Math.round(38 * d);
        int accent = type == 'F' ? 0xFFE0564F : type == 'S' ? 0xFF4FC9B8 : 0xFFF2C46D;
        String glyph = type == 'F' ? "@swords" : type == 'S' ? "@shrine" : "@chest";
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float c = size / 2f;
        paint.setColor((accent & 0xFFFFFF) | 0x55000000);
        canvas.drawCircle(c, c, c, paint);
        paint.setColor(0xFF1E1230);
        canvas.drawCircle(c, c, c * 0.74f, paint);
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        paint.setStrokeWidth(2f * d);
        paint.setColor(accent);
        canvas.drawCircle(c, c, c * 0.74f, paint);
        android.graphics.drawable.Drawable icon = Glyphs.drawable(this, glyph);
        if (icon != null) {
            int inset = Math.round(c * 0.4f);
            icon.setBounds(inset, inset, size - inset, size - inset);
            icon.setTint(accent);
            icon.draw(canvas);
        }
        return new android.graphics.drawable.BitmapDrawable(getResources(), bitmap);
    }

    private android.graphics.drawable.Drawable playerIcon() {
        float d = getResources().getDisplayMetrics().density;
        int size = Math.round(40 * d);
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float c = size / 2f;
        paint.setColor(0x55F2C46D);
        canvas.drawCircle(c, c, c, paint);
        paint.setColor(0xFFF2C46D);
        canvas.drawCircle(c, c, c * 0.62f, paint);
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * d);
        paint.setColor(0xFF3B1F0B);
        canvas.drawCircle(c, c, c * 0.62f, paint);
        paint.setStyle(android.graphics.Paint.Style.FILL);
        android.graphics.Path needle = new android.graphics.Path();
        needle.moveTo(c, c - c * 0.42f);
        needle.lineTo(c + c * 0.16f, c);
        needle.lineTo(c, c + c * 0.42f);
        needle.lineTo(c - c * 0.16f, c);
        needle.close();
        paint.setColor(0xFFA3261A);
        canvas.drawPath(needle, paint);
        paint.setColor(0xFF3B1F0B);
        canvas.drawCircle(c, c, 2.5f * d, paint);
        return new android.graphics.drawable.BitmapDrawable(getResources(), bitmap);
    }

    /** Moves the traveller's icon along its trip and lands the trip when its time is up. */
    private void updateHud() {
        View hud = findViewById(R.id.mapHud);
        if (hud == null || currentUid == null) return;
        View start = findViewById(R.id.mapStart);
        if (!Story.prologueSeen(this, currentUid)) {
            hud.setVisibility(View.GONE);
            start.setVisibility(View.GONE);
            return;
        }
        start.setVisibility(Expedition.journeyActive(this, currentUid) ? View.GONE : View.VISIBLE);
        hud.setVisibility(View.VISIBLE);
        int energy = Expedition.energy(this, currentUid);
        ((TextView) findViewById(R.id.hudEnergy)).setText(getString(R.string.hud_energy, energy, Expedition.MAX_ENERGY));
        com.google.android.material.progressindicator.LinearProgressIndicator bar = findViewById(R.id.hudEnergyBar);
        bar.setMax(Expedition.MAX_ENERGY);
        bar.setProgress(energy);
        boolean journey = Expedition.journeyActive(this, currentUid);
        findViewById(R.id.hudJourney).setVisibility(journey ? View.VISIBLE : View.GONE);
        if (!journey) return;
        int weight = Expedition.weight(this, currentUid);
        ((TextView) findViewById(R.id.hudWeight)).setText(getString(R.string.hud_weight, weight));
        com.google.android.material.progressindicator.LinearProgressIndicator weightBar = findViewById(R.id.hudWeightBar);
        weightBar.setMax(100);
        weightBar.setProgress(weight);
        int hp = Expedition.hp(this, currentUid);
        ((TextView) findViewById(R.id.hudHp)).setText(getString(R.string.hud_hp, hp, Expedition.MAX_HP));
        com.google.android.material.progressindicator.LinearProgressIndicator hpBar = findViewById(R.id.hudHpBar);
        hpBar.setMax(Expedition.MAX_HP);
        hpBar.setProgress(hp);
    }

    private void updatePlayer() {
        if (map == null || currentUid == null) return;
        updateHud();
        boolean journey = Expedition.journeyActive(this, currentUid);
        double[] at = journey ? Expedition.position(this, currentUid) : null;
        syncNodes(journey);
        if (at == null) {
            if (playerMarker != null) map.getOverlays().remove(playerMarker);
            if (tripLine != null) map.getOverlays().remove(tripLine);
            playerMarker = null;
            tripLine = null;
            map.invalidate();
            return;
        }
        if (playerMarker == null) {
            playerMarker = new Marker(map);
            playerMarker.setIcon(playerIcon());
            playerMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            playerMarker.setTitle(getString(R.string.exp_you));
            map.getOverlays().add(playerMarker);
        }
        playerMarker.setPosition(new GeoPoint(at[0], at[1]));
        double[] target = Expedition.tripTarget(this, currentUid);
        if (target != null) {
            if (tripLine == null) {
                tripLine = new org.osmdroid.views.overlay.Polyline();
                tripLine.getOutlinePaint().setColor(0xCCF2C46D);
                tripLine.getOutlinePaint().setStrokeWidth(5f);
                tripLine.getOutlinePaint().setPathEffect(new android.graphics.DashPathEffect(new float[]{18f, 14f}, 0));
                map.getOverlays().add(map.getOverlays().indexOf(playerMarker), tripLine);
            }
            tripLine.setPoints(java.util.Arrays.asList(new GeoPoint(at[0], at[1]), new GeoPoint(target[0], target[1])));
        } else if (tripLine != null) {
            map.getOverlays().remove(tripLine);
            tripLine = null;
        }
        map.invalidate();
        StoryUi.arrive(this, currentUid, () -> { });
    }

    @Override
    protected void onPause() {
        ticker.removeCallbacks(tick);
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
