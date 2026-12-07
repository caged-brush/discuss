package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What the player has done with each story's puzzle, plus the reward rules (the GM never sets rewards). */
final class Puzzles {
    static final int ATTEMPTS = 3;
    static final int DAILY_REWARDS = 5;

    private Puzzles() {}

    static final class Reward {
        final int energy;
        final Expedition.Found clue;
        final boolean potion;

        Reward(int energy, Expedition.Found clue, boolean potion) {
            this.energy = energy;
            this.clue = clue;
            this.potion = potion;
        }
    }

    static String idFor(String url) {
        return Integer.toHexString(url.hashCode());
    }

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("puzzle_" + uid, Context.MODE_PRIVATE);
    }

    static boolean settled(Context context, String uid, String id) {
        return prefs(context, uid).getInt("done_" + id, 0) != 0;
    }

    static boolean available(Context context, String uid, String id) {
        return open(context, uid, id);
    }

    /** True when this story can still be offered: not solved, not sealed, and today's reward cap is not reached. */
    static boolean open(Context context, String uid, String id) {
        SharedPreferences prefs = prefs(context, uid);
        return prefs.getInt("done_" + id, 0) == 0 && todayCount(prefs) < DAILY_REWARDS;
    }

    static Puzzle cached(Context context, String uid, String id) {
        return Puzzle.parse(id, prefs(context, uid).getString("p_" + id, null));
    }

    static void cache(Context context, String uid, Puzzle puzzle) {
        prefs(context, uid).edit().putString("p_" + puzzle.id, puzzle.toJson()).apply();
    }

    static java.util.List<String> weavePassage(Context context, String uid, String id) {
        String text = prefs(context, uid).getString("w_" + id, null);
        return text == null ? null : Puzzle.tokens(text);
    }

    static void cacheWeavePassage(Context context, String uid, String id, java.util.List<String> words) {
        prefs(context, uid).edit().putString("w_" + id, String.join(" ", words)).apply();
    }

    static int triesLeft(Context context, String uid, String id) {
        return ATTEMPTS - prefs(context, uid).getInt("a_" + id, 0);
    }

    /** Records a wrong answer. Returns the tries left; at zero the story is sealed for good. */
    static int miss(Context context, String uid, String id) {
        SharedPreferences prefs = prefs(context, uid);
        int used = prefs.getInt("a_" + id, 0) + 1;
        SharedPreferences.Editor edit = prefs.edit().putInt("a_" + id, used);
        if (used >= ATTEMPTS) edit.putInt("done_" + id, 2);
        edit.apply();
        return ATTEMPTS - used;
    }

    /** Marks the story solved and pays the reward for its tier. */
    static Reward solve(Context context, String uid, Puzzle puzzle, Random random) {
        settle(context, uid, puzzle.id);
        Expedition.Tier tier = puzzle.tier;
        boolean clue = tier == Expedition.Tier.A || tier == Expedition.Tier.S
                || tier == Expedition.Tier.B && random.nextBoolean();
        return pay(context, uid, tier, clue, energyFor(tier), random);
    }

    /** Settles a Word Weave (one judged sentence per story) and pays by the GM's score. */
    static Reward solveWeave(Context context, String uid, String id, int score, Random random) {
        settle(context, uid, id + "w");
        Expedition.Tier tier = score >= 95 ? Expedition.Tier.S : score >= 80 ? Expedition.Tier.A
                : score >= 60 ? Expedition.Tier.B : null;
        int energy = score >= 95 ? 130 : score >= 80 ? 90 : score >= 60 ? 70 : score >= 30 ? 40 : 10;
        boolean clue = tier != null && (tier != Expedition.Tier.B || random.nextBoolean());
        return pay(context, uid, tier, clue, energy, random);
    }

    private static void settle(Context context, String uid, String key) {
        SharedPreferences prefs = prefs(context, uid);
        prefs.edit().putInt("done_" + key, 1).putString("day", today()).putInt("count", todayCount(prefs) + 1).apply();
    }

    /** Pays a clue of the tier if one is still unseen, otherwise the energy. */
    private static Reward pay(Context context, String uid, Expedition.Tier tier, boolean clue, int energy, Random random) {
        if (clue && tier != null) {
            List<Expedition.Clue> pool = new ArrayList<>();
            java.util.Set<String> owned = Expedition.owned(context, uid);
            java.util.Set<String> carried = Expedition.carried(context, uid);
            for (Expedition.Clue candidate : Expedition.CLUES) {
                if (candidate.tier == tier && !owned.contains(candidate.id) && !carried.contains(candidate.id)) pool.add(candidate);
            }
            if (!pool.isEmpty()) {
                return new Reward(0, Expedition.take(context, uid, pool.get(random.nextInt(pool.size()))), false);
            }
        }
        Expedition.addEnergy(context, uid, energy);
        boolean potion = random.nextInt(100) < 30;
        if (potion) Expedition.addPotions(context, uid, 1);
        return new Reward(energy, null, potion);
    }

    /** Energy for a tier; a clue tier that ran out of unseen clues pays more energy instead. */
    static int energyFor(Expedition.Tier tier) {
        switch (tier) {
            case C: return 30;
            case B: return 60;
            case A: return 80;
            default: return 120;
        }
    }

    static final int DAILY_AI_CALLS = 20;

    /** Counts a call to the AI today. False once the daily cap is reached, so the offline GM takes over. */
    static boolean mayCallAi(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        int used = today().equals(prefs.getString("aiDay", "")) ? prefs.getInt("aiCalls", 0) : 0;
        if (used >= DAILY_AI_CALLS) return false;
        prefs.edit().putString("aiDay", today()).putInt("aiCalls", used + 1).apply();
        return true;
    }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
    }

    private static int todayCount(SharedPreferences prefs) {
        return today().equals(prefs.getString("day", "")) ? prefs.getInt("count", 0) : 0;
    }
}
