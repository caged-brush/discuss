package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

public class RunTest {
    @Test
    public void offerGivesThreeDifferentBoons() {
        for (int seed = 0; seed < 50; seed++) {
            List<Buffs.Buff> offer = Buffs.offer(new Random(seed), new HashSet<>());
            Set<String> ids = new HashSet<>();
            for (Buffs.Buff buff : offer) ids.add(buff.id);
            assertEquals(3, ids.size());
        }
    }

    @Test
    public void takenStatBoonsAreNotOfferedAgain() {
        Set<String> taken = new HashSet<>(java.util.Arrays.asList("EDGE", "PLATE", "DICE", "STEP", "LEECH"));
        for (int seed = 0; seed < 30; seed++) {
            for (Buffs.Buff buff : Buffs.offer(new Random(seed), taken)) assertTrue(buff.instant());
        }
    }

    @Test
    public void boonsAddToStats() {
        Battle.Stats base = new Battle.Stats(5, 2, 0, 0, 0);
        Battle.Stats boosted = Buffs.apply(base, new HashSet<>(java.util.Arrays.asList("EDGE", "DICE")));
        assertEquals(8, boosted.atk);
        assertEquals(12, boosted.crit);
    }

    @Test
    public void nodesAreSixRandomPlacesWithEachEventTwice() {
        List<Expedition.Node> a = Expedition.rollNodes(40, -100, new Random(1));
        List<Expedition.Node> b = Expedition.rollNodes(40, -100, new Random(2));
        assertEquals(6, a.size());
        int clue = 0, fight = 0, shrine = 0;
        for (Expedition.Node node : a) {
            double km = Expedition.distanceKm(40, -100, node.lat, node.lon);
            assertTrue(km >= 70 && km <= 620);
            if (node.type == 'C') clue++;
            else if (node.type == 'F') fight++;
            else shrine++;
        }
        assertEquals(2, clue);
        assertEquals(2, fight);
        assertEquals(2, shrine);
        assertTrue(a.get(0).lat != b.get(0).lat);
    }
}
