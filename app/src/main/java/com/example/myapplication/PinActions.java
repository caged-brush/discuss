package com.example.myapplication;

import android.view.View;

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.infowindow.InfoWindow;

/** The two buttons that pop up beside a tapped pin: read what is there, or travel to it. */
final class PinActions extends InfoWindow {
    private final Runnable view;
    private final Runnable travel;

    PinActions(MapView map, Runnable view, Runnable travel) {
        super(R.layout.pin_actions, map);
        this.view = view;
        this.travel = travel;
    }

    @Override
    public void onOpen(Object item) {
        getView().findViewById(R.id.pinView).setOnClickListener((View v) -> {
            close();
            view.run();
        });
        getView().findViewById(R.id.pinTravel).setOnClickListener((View v) -> {
            close();
            travel.run();
        });
    }

    @Override
    public void onClose() {}
}
