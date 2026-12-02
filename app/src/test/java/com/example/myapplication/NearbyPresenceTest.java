package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class NearbyPresenceTest {
    @Test
    public void townKeyIsLowercaseAndDatabaseSafe() {
        Place place = new Place(0, 0, "Canada", "British Columbia", "St. John's/West");
        assertEquals("st_ john's_west, british columbia, canada", NearbyPresence.townKey(place));
    }

    @Test
    public void noPlaceMeansNoKey() {
        assertNull(NearbyPresence.townKey(null));
        assertNull(NearbyPresence.townKey(new Place(0, 0, null, null, null)));
    }
}
