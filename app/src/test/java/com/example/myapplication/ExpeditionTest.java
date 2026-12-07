package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ExpeditionTest {
    @Test
    public void oddsAlwaysSumToOneHundred() {
        for (int weight : new int[]{0, 30, 100}) {
            double total = 0;
            for (double part : Expedition.odds(weight)) total += part;
            assertEquals(100.0, total, 1e-9);
        }
    }

    @Test
    public void theWeightLoadsTheDiceAgainstRareClues() {
        assertTrue(Expedition.odds(100)[3] < Expedition.odds(0)[3]);
        assertTrue(Expedition.odds(100)[2] < Expedition.odds(0)[2]);
    }

    @Test
    public void yieldShrinksAsTheWeightGrows() {
        int fresh = Expedition.yield(Expedition.Tier.S, 0);
        int heavy = Expedition.yield(Expedition.Tier.S, 100);
        assertEquals(35, fresh);
        assertTrue(heavy < fresh);
        assertTrue(Expedition.yield(Expedition.Tier.C, 100) >= 1);
    }

    @Test
    public void commonCluesAreMostOfWhatYouFind() {
        Random random = new Random(7);
        int common = 0;
        int sGrade = 0;
        for (int i = 0; i < 5000; i++) {
            Expedition.Tier tier = Expedition.roll(0, random);
            if (tier == Expedition.Tier.C) common++;
            if (tier == Expedition.Tier.S) sGrade++;
        }
        assertTrue(common > 2500 && common < 3500);
        assertTrue(sGrade < 250);
    }

    @Test
    public void shareCodesRoundTripAndRejectNonsense() {
        Expedition.Clue clue = Expedition.CLUES[11];
        assertEquals(clue, Expedition.parse(Expedition.code(clue).toLowerCase()));
        assertNull(Expedition.parse("HS-ZZ"));
        assertNull(Expedition.parse("hello"));
        assertNotNull(Expedition.find("A1"));
    }
}
