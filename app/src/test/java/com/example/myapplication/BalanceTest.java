package com.example.myapplication;

import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

/** Playthrough maths: the last boss needs gear, and the truth goal is reachable in a sensible number of trips. */
public class BalanceTest {
    private static double winRate(Set<String> owned, int potions, int runs) {
        Random random = new Random(42);
        Battle.Stats you = Gear.stats(owned);
        int wins = 0;
        for (int i = 0; i < runs; i++) {
            if (Battle.fight(you, Expedition.MAX_HP, Battle.boss(), random, potions).won) wins++;
        }
        return wins * 100.0 / runs;
    }

    private static Set<String> set(String... ids) {
        return new HashSet<>(Arrays.asList(ids));
    }

    @Test
    public void bossNeedsGearAndPotionsHelp() {
        Set<String> full = set("S3", "S2", "A4", "A2", "A1", "S1");
        Set<String> mid = set("B4", "B5", "B3");
        double none = winRate(set(), 0, 2000);
        double midBare = winRate(mid, 0, 2000);
        double midPotions = winRate(mid, 4, 2000);
        double fullBare = winRate(full, 0, 2000);
        System.out.println("boss win%: none=" + none + " mid=" + midBare + " mid+4potions=" + midPotions + " full=" + fullBare);
        assertTrue(none <= 2);
        assertTrue(midBare < 25);
        assertTrue(midPotions > midBare);
        assertTrue(fullBare >= 80);
    }

    /** A careful player who wins every fight: how many arrivals until the truth goal is met. */
    @Test
    public void truthGoalIsReachableInReasonableTrips() {
        Random random = new Random(7);
        int total = 0;
        int games = 400;
        int worst = 0;
        for (int g = 0; g < games; g++) {
            Set<String> owned = new HashSet<>();
            int truth = 0;
            int trips = 0;
            while (truth < Expedition.TRUTH_GOAL && trips < 500) {
                trips++;
                if (Expedition.fightHere(random)) continue; // a fight: no clue this time
                int weight = Math.min(100, truth * 100 / Expedition.TRUTH_GOAL);
                Expedition.Tier tier = Expedition.roll(weight, random);
                java.util.List<Expedition.Clue> pool = new java.util.ArrayList<>();
                for (Expedition.Clue c : Expedition.CLUES) if (c.tier == tier) pool.add(c);
                Expedition.Clue clue = pool.get(random.nextInt(pool.size()));
                if (owned.add(clue.id)) truth += Expedition.yield(tier, weight);
            }
            total += trips;
            worst = Math.max(worst, trips);
        }
        double average = total / (double) games;
        System.out.println("trips to truth goal: avg=" + average + " worst=" + worst);
        assertTrue(average >= 15 && average <= 60);
    }
}
