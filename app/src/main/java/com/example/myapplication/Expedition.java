package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Energy, travel and clue-hunting for The Last Timeline. Travelling to a new place costs energy; each
 * arrival allows one search, which turns up a clue graded C, B, A or S. Every clue carries a hidden
 * amount of truth, but the closer a traveller gets to the truth the harder Ananke's Weight pushes
 * back: the weight grows with the truth already found, shrinking what the next clue yields and
 * loading the dice against the rarer grades.
 */
final class Expedition {
    static final int MAX_ENERGY = 240;
    static final int TRAVEL_COST = 40;
    /** Energy comes back in full over 24 hours. */
    static final float PER_HOUR = MAX_ENERGY / 24f;
    /** Truth needed before the Keystone can be sent. */
    static final int TRUTH_GOAL = 60;

    enum Tier {
        C("C", 4, 60), B("B", 9, 28), A("A", 18, 10), S("S", 35, 2);

        final String letter;
        final int truth;
        final int odds;

        Tier(String letter, int truth, int odds) {
            this.letter = letter;
            this.truth = truth;
            this.odds = odds;
        }
    }

    static final class Clue {
        final String id;
        final Tier tier;
        final String title;
        final String text;

        Clue(String id, Tier tier, String title, String text) {
            this.id = id;
            this.tier = tier;
            this.title = title;
            this.text = text;
        }
    }

    static final Clue[] CLUES = {
            new Clue("C1", Tier.C, "A stopped clock", "The clock on the oldest building in town stopped at 11:46 in every timeline you have visited. Locals say it was never repaired because it was never broken."),
            new Clue("C2", Tier.C, "The grey coat", "A man in a grey coat stands in the background of unrelated photographs taken decades apart. He is always looking away from the camera."),
            new Clue("C3", Tier.C, "Cold coffee", "The newsroom's coffee machine logs one purchase at 3:03 every morning. Nobody on the night shift will admit to it."),
            new Clue("C4", Tier.C, "Nine minutes of rain", "A weather station recorded exactly nine minutes of rain before every disaster in the archive. Never eight, never ten."),
            new Clue("B1", Tier.B, "Redacted twice", "A report on the 1986 telegram was redacted by two agencies, each blacking out the paragraph the other left readable."),
            new Clue("B2", Tier.B, "The early obituary", "An obituary for Dr. Okoye is dated 2031. It describes a funeral held in snow."),
            new Clue("B3", Tier.B, "Dice in the drawer", "A drawer in the abandoned Delphi lab holds twelve lead-weighted dice, all resting on the date of the first outbreak."),
            new Clue("B4", Tier.B, "Unsent letters", "Forty letters addressed to “the next traveller” were never posted. Every envelope is already stamped with your handwriting."),
            new Clue("A1", Tier.A, "The founding paper", "The Delphi Institute's founding paper names the pushback Ananke's Weight: “The nearer a mind comes to the knot, the heavier the necessity that draws it away.”"),
            new Clue("A2", Tier.A, "Inside the lid", "Engraved inside the compass lid: “It does not point north. It points to the traveller who has not yet been told no.”"),
            new Clue("A3", Tier.A, "Seven signatures", "The Keystone message carries seven signatures. Six are travellers on the map. The seventh is yours."),
            new Clue("S1", Tier.S, "The Quiet One", "The Quiet One is not a person. It is the moment the Weight becomes aware of being pushed back, and it has waited sixty-one years for a traveller stubborn enough to wake it."),
            new Clue("S2", Tier.S, "The carrier signal", "The 1986 telegram's carrier signal matches your compass heartbeat. The sender was a traveller who succeeded, and was erased for it. Send the Keystone anyway.")
    };

    private Expedition() {}

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("expedition_" + uid, Context.MODE_PRIVATE);
    }

    static int energy(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        float stored = prefs.getFloat("energy", MAX_ENERGY);
        long at = prefs.getLong("energyAt", System.currentTimeMillis());
        float now = stored + (System.currentTimeMillis() - at) / 3_600_000f * PER_HOUR;
        return (int) Math.min(MAX_ENERGY, Math.max(0, now));
    }

    /** Whole hours until the bar is full again, rounded up. */
    static int hoursToFull(Context context, String uid) {
        int missing = MAX_ENERGY - energy(context, uid);
        return (int) Math.ceil(missing / PER_HOUR);
    }

    static int truth(Context context, String uid) {
        return prefs(context, uid).getInt("truth", 0);
    }

    /** Ananke's Weight, 0 to 100: it climbs with the truth found. */
    static int weight(Context context, String uid) {
        return Math.min(100, truth(context, uid) * 100 / TRUTH_GOAL);
    }

    static String lastPlace(Context context, String uid) {
        return prefs(context, uid).getString("place", null);
    }

    static boolean canSearch(Context context, String uid) {
        return prefs(context, uid).getBoolean("canSearch", false);
    }

    static Set<String> owned(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("clues", new HashSet<>()));
    }

    static Clue find(String id) {
        for (Clue clue : CLUES) if (clue.id.equals(id)) return clue;
        return null;
    }

    /** Spends the travel cost and moves to a place. Returns false when there is not enough energy. */
    static boolean travel(Context context, String uid, String place) {
        int have = energy(context, uid);
        if (have < TRAVEL_COST) return false;
        prefs(context, uid).edit()
                .putFloat("energy", have - TRAVEL_COST)
                .putLong("energyAt", System.currentTimeMillis())
                .putString("place", place)
                .putBoolean("canSearch", true)
                .apply();
        return true;
    }

    static final class Found {
        final Clue clue;
        final int gained;
        final int base;
        final boolean duplicate;

        Found(Clue clue, int gained, int base, boolean duplicate) {
            this.clue = clue;
            this.gained = gained;
            this.base = base;
            this.duplicate = duplicate;
        }
    }

    /** Odds for each tier at a given weight: the dice are loaded against A and S as the weight grows. */
    static double[] odds(int weight) {
        double factor = 50.0 / (50.0 + weight);
        double s = Tier.S.odds * factor;
        double a = Tier.A.odds * factor;
        double b = Tier.B.odds;
        double c = 100 - s - a - b;
        return new double[]{c, b, a, s};
    }

    static Tier roll(int weight, Random random) {
        double[] odds = odds(weight);
        double pick = random.nextDouble() * 100;
        double edge = odds[0];
        if (pick < edge) return Tier.C;
        edge += odds[1];
        if (pick < edge) return Tier.B;
        edge += odds[2];
        return pick < edge ? Tier.A : Tier.S;
    }

    /** What a clue is worth at a given weight: inversely proportional to the push of the Weight. */
    static int yield(Tier tier, int weight) {
        return Math.max(1, (int) Math.round(tier.truth * 50.0 / (50.0 + weight)));
    }

    /** One search at the current place. Returns null when there is nothing to search. */
    static Found search(Context context, String uid, Random random) {
        if (!canSearch(context, uid)) return null;
        Tier tier = roll(weight(context, uid), random);
        java.util.List<Clue> pool = new java.util.ArrayList<>();
        for (Clue clue : CLUES) if (clue.tier == tier) pool.add(clue);
        Clue clue = pool.get(random.nextInt(pool.size()));
        prefs(context, uid).edit().putBoolean("canSearch", false).apply();
        return take(context, uid, clue);
    }

    /** Adds a clue to the reader's collection and its truth, scaled by the current weight. */
    static Found take(Context context, String uid, Clue clue) {
        Set<String> owned = owned(context, uid);
        if (owned.contains(clue.id)) return new Found(clue, 0, clue.tier.truth, true);
        int gained = yield(clue.tier, weight(context, uid));
        owned.add(clue.id);
        prefs(context, uid).edit()
                .putStringSet("clues", owned)
                .putInt("truth", truth(context, uid) + gained)
                .apply();
        return new Found(clue, gained, clue.tier.truth, false);
    }

    static String code(Clue clue) {
        return "HS-" + clue.id;
    }

    /** Reads a shared code such as "HS-A2"; null when it is not one. */
    static Clue parse(String code) {
        if (code == null) return null;
        String text = code.trim().toUpperCase(Locale.ROOT);
        return text.startsWith("HS-") ? find(text.substring(3)) : null;
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    static boolean canShareToday(Context context, String uid) {
        return !today().equals(prefs(context, uid).getString("sharedOn", null));
    }

    static void markShared(Context context, String uid) {
        prefs(context, uid).edit().putString("sharedOn", today()).apply();
    }
}
