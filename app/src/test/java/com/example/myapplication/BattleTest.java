package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class BattleTest {
    private static Set<String> owned(String... ids) {
        Set<String> set = new HashSet<>();
        for (String id : ids) set.add(id);
        return set;
    }

    @Test
    public void theWeightMakesMonstersToughAndMean() {
        Battle.Monster light = Battle.monster(0, new Random(1));
        Battle.Monster heavy = Battle.monster(100, new Random(1));
        assertEquals(30, light.hp);
        assertEquals(100, heavy.hp);
        assertTrue(heavy.atk > light.atk && heavy.def > light.def && heavy.loaded > light.loaded);
    }

    @Test
    public void bareHandedTravellersBeatTheEarlyMonsters() {
        Battle.Forecast forecast = Battle.forecast(Gear.stats(owned()), 100, Battle.monster(0, new Random(2)), new Random(3));
        assertTrue(forecast.winPercent >= 95);
    }

    @Test
    public void gearIsWhatBeatsTheHeavyMonsters() {
        Battle.Monster heavy = new Battle.Monster("Test", 100, 22, 11, 25);
        int bare = Battle.forecast(Gear.stats(owned()), 100, heavy, new Random(4)).winPercent;
        int geared = Battle.forecast(Gear.stats(owned("S1", "A3", "B3", "A1")), 100, heavy, new Random(4)).winPercent;
        assertTrue(bare < 10);
        assertTrue(geared > bare + 30);
    }

    @Test
    public void damageNeverDropsBelowOne() {
        Battle.Result result = Battle.fight(new Battle.Stats(1, 0, 0, 0, 0), 100,
                new Battle.Monster("Wall", 5, 1, 50, 0), new Random(5));
        assertTrue(result.won);
        assertFalse(result.log.isEmpty());
    }

    @Test
    public void onlyTheBestItemInASlotIsWorn() {
        assertEquals(2, Gear.equipped(owned("B1", "A1", "B2")).size());
        assertEquals(Gear.BASE_ATK + 8, Gear.stats(owned("B1", "A1")).atk);
    }
}
