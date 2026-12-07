package com.example.myapplication;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Roguelite boons: one is chosen from three at the start of every journey and at every shrine. Stat boons last for the run. */
final class Buffs {
    static final class Buff {
        final String id;
        final String name;
        final String text;
        final int atk;
        final int def;
        final int crit;
        final int dodge;
        final int lifesteal;
        /** Instant effects, used once when picked. */
        final int heal;
        final int potions;
        final int energy;

        Buff(String id, String name, String text, int atk, int def, int crit, int dodge, int lifesteal, int heal, int potions, int energy) {
            this.id = id;
            this.name = name;
            this.text = text;
            this.atk = atk;
            this.def = def;
            this.crit = crit;
            this.dodge = dodge;
            this.lifesteal = lifesteal;
            this.heal = heal;
            this.potions = potions;
            this.energy = energy;
        }

        boolean instant() {
            return heal > 0 || potions > 0 || energy > 0;
        }
    }

    static final Buff[] ALL = {
            new Buff("EDGE", "Whetted Edge", "+3 attack for this journey.", 3, 0, 0, 0, 0, 0, 0, 0),
            new Buff("PLATE", "Borrowed Plate", "+3 defense for this journey.", 0, 3, 0, 0, 0, 0, 0, 0),
            new Buff("DICE", "Loaded Dice", "+12% critical chance for this journey.", 0, 0, 12, 0, 0, 0, 0, 0),
            new Buff("STEP", "Light Step", "+12% dodge for this journey.", 0, 0, 0, 12, 0, 0, 0, 0),
            new Buff("LEECH", "Hungry Blade", "Heal 8% of damage dealt for this journey.", 0, 0, 0, 0, 8, 0, 0, 0),
            new Buff("MEAL", "Hot Meal", "Restore 50 HP now.", 0, 0, 0, 0, 0, 50, 0, 0),
            new Buff("POUCH", "Medic's Pouch", "Gain 2 potions now.", 0, 0, 0, 0, 0, 0, 2, 0),
            new Buff("WIND", "Second Wind", "Gain 40 energy now.", 0, 0, 0, 0, 0, 0, 0, 40)
    };

    private Buffs() {}

    static Buff find(String id) {
        for (Buff buff : ALL) if (buff.id.equals(id)) return buff;
        return null;
    }

    /** Three different boons; stat boons already taken this run are left out. */
    static List<Buff> offer(Random random, Set<String> taken) {
        List<Buff> pool = new ArrayList<>();
        for (Buff buff : ALL) if (buff.instant() || !taken.contains(buff.id)) pool.add(buff);
        Collections.shuffle(pool, random);
        return new ArrayList<>(pool.subList(0, Math.min(3, pool.size())));
    }

    static Battle.Stats apply(Battle.Stats stats, Set<String> taken) {
        int atk = stats.atk, def = stats.def, crit = stats.crit, dodge = stats.dodge, lifesteal = stats.lifesteal;
        for (String id : taken) {
            Buff buff = find(id);
            if (buff == null) continue;
            atk += buff.atk;
            def += buff.def;
            crit += buff.crit;
            dodge += buff.dodge;
            lifesteal += buff.lifesteal;
        }
        return new Battle.Stats(atk, def, crit, dodge, lifesteal);
    }
}
