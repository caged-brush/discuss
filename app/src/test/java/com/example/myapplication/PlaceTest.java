package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PlaceTest {
    @Test
    public void parsesCountryRegionAndLocal() throws Exception {
        String body = "{\"address\":{\"town\":\"Kamloops\",\"state\":\"British Columbia\",\"country\":\"Canada\"}}";
        Place place = PlaceLookup.parse(50.67, -120.33, body);
        assertEquals("Canada", place.name(Place.COUNTRY));
        assertEquals("British Columbia", place.name(Place.REGION));
        assertEquals("Kamloops", place.name(Place.LOCAL));
        assertEquals("Kamloops, British Columbia, Canada", place.fullLabel());
    }

    @Test
    public void fallsBackToWiderNameWhenScaleIsMissing() throws Exception {
        Place place = PlaceLookup.parse(0, 0, "{\"address\":{\"country\":\"Iceland\"}}");
        assertEquals("Iceland", place.name(Place.LOCAL));
        assertEquals("Iceland", place.fullLabel());
    }

    @Test
    public void oceanHasNoCountry() throws Exception {
        Place place = PlaceLookup.parse(0, 0, "{\"error\":\"Unable to geocode\"}");
        assertNull(place.name(Place.COUNTRY));
        assertEquals("", place.fullLabel());
    }

    @Test(expected = java.io.IOException.class)
    public void rejectsBrokenJson() throws Exception {
        PlaceLookup.parse(0, 0, "not json");
    }
}
