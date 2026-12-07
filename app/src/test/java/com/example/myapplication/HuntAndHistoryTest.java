package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class HuntAndHistoryTest {
    @Test
    public void historyEntriesFollowTheApiRanking() throws Exception {
        String body = "{\"query\":{\"pages\":{\"2\":{\"pageid\":2,\"title\":\"Far fort\",\"index\":2,\"extract\":\"Old.\"},"
                + "\"1\":{\"pageid\":1,\"title\":\"Near harbour\",\"index\":1}}}}";
        List<HistoryNearby.Entry> entries = HistoryNearby.parse(body);
        assertEquals(2, entries.size());
        assertEquals("Near harbour", entries.get(0).title);
        assertEquals("", entries.get(0).summary);
        assertEquals("https://en.wikipedia.org/?curid=2", entries.get(1).url());
    }

    @Test
    public void emptyHistoryResponseGivesNoEntries() throws Exception {
        assertTrue(HistoryNearby.parse("{\"batchcomplete\":\"\"}").isEmpty());
    }

    @Test
    public void chestsAreTheTreasure() {
        assertTrue(Hunt.isChest("@chest"));
        assertTrue(Hunt.isChest("💰"));
        assertFalse(Hunt.isChest("@flag"));
    }
}
