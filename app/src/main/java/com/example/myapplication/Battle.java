package com.example.myapplication;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fights in the other world resolve by themselves, Magic Tower style: damage is attack minus
 * defence, and abilities trigger by chance. The traveller's gear sets the odds; the stronger
 * Ananke's Weight is, the tougher the monster and the likelier it is to "load the die" for a
 * double-damage blow. Pure logic, so it can be tested without a screen.
 */
final class Battle {
    static final class Stats {
        final int atk;
        final int def;
        final int crit;
        final int dodge;
        final int lifesteal;

        Stats(int atk, int def, int crit, int dodge, int lifesteal) {
            this.atk = atk;
            this.def = def;
            this.crit = crit;
            this.dodge = dodge;
            this.lifesteal = lifesteal;
        }
    }

    static final class Monster {
        final String name;
        final int hp;
        final int atk;
        final int def;
        /** Percent chance of a double-damage blow. */
        final int loaded;

        Monster(String name, int hp, int atk, int def, int loaded) {
            this.name = name;
            this.hp = hp;
            this.atk = atk;
            this.def = def;
            this.loaded = loaded;
        }
    }

    static final class Result {
        final boolean won;
        final int hpLeft;
        final List<String> log;
        final int potionsUsed;

        Result(boolean won, int hpLeft, List<String> log, int potionsUsed) {
            this.won = won;
            this.hpLeft = hpLeft;
            this.log = log;
            this.potionsUsed = potionsUsed;
        }
    }

    /** A potion is drunk automatically when a blow leaves the traveller at or below this much health. */
    static final int AUTO_DRINK_BELOW = 30;

    /** The last foe: Ananke's Weight itself, no matter how much weight the traveller carries. */
    static Monster boss() {
        return new Monster("Ananke's Weight", 150, 22, 6, 25);
    }

    static final class Forecast {
        final int winPercent;
        final int averageLoss;

        Forecast(int winPercent, int averageLoss) {
            this.winPercent = winPercent;
            this.averageLoss = averageLoss;
        }
    }

    private static final String[] LIGHT = {"Paper Wraith", "Static Hound", "Hollow Courier"};
    private static final String[] MID = {"Redacted Shade", "Lead-Dice Golem", "Clockwork Censor"};
    private static final String[] HEAVY = {"Ananke's Hound", "The Heavy Hand", "Knot-Keeper"};

    private Battle() {}

    static Monster monster(int weight, Random random) {
        String[] pool = weight < 25 ? LIGHT : weight < 60 ? MID : HEAVY;
        return new Monster(pool[random.nextInt(pool.length)],
                30 + (int) Math.round(weight * 0.7),
                8 + (int) Math.round(weight * 0.14),
                1 + weight / 10,
                weight / 4);
    }

    static Result fight(Stats you, int hp, Monster foe, Random random) {
        return fight(you, hp, foe, random, 0);
    }

    static Result fight(Stats you, int hp, Monster foe, Random random, int potions) {
        List<String> log = new ArrayList<>();
        int used = 0;
        int monsterHp = foe.hp;
        for (int round = 1; round <= 300; round++) {
            int hit = Math.max(1, you.atk - foe.def);
            boolean crit = random.nextInt(100) < you.crit;
            if (crit) hit *= 2;
            monsterHp -= hit;
            String line = "Round " + round + ": you hit for " + hit + (crit ? " (critical!)" : "");
            if (you.lifesteal > 0) {
                int heal = Math.max(1, hit * you.lifesteal / 100);
                hp = Math.min(Expedition.MAX_HP, hp + heal);
                line += ", drain " + heal;
            }
            log.add(line + ".");
            if (monsterHp <= 0) {
                log.add("The " + foe.name + " falls.");
                return new Result(true, hp, log, used);
            }
            if (random.nextInt(100) < you.dodge) {
                log.add("You dodge its blow.");
                continue;
            }
            int blow = Math.max(1, foe.atk - you.def);
            boolean loaded = random.nextInt(100) < foe.loaded;
            if (loaded) blow *= 2;
            hp -= blow;
            log.add("It hits you for " + blow + (loaded ? " (the Weight loads the die!)" : "") + ".");
            if (hp <= 0) {
                log.add("You fall.");
                return new Result(false, 0, log, used);
            }
            if (hp <= AUTO_DRINK_BELOW && potions - used > 0) {
                used++;
                hp = Math.min(Expedition.MAX_HP, hp + Expedition.POTION_HEAL);
                log.add("You drink a potion (+" + Expedition.POTION_HEAL + ").");
            }
        }
        return new Result(false, 0, log, used);
    }

    /** Runs the fight many times to show the odds before the traveller commits. */
    static Forecast forecast(Stats you, int hp, Monster foe, Random random) {
        return forecast(you, hp, foe, random, 0);
    }

    static Forecast forecast(Stats you, int hp, Monster foe, Random random, int potions) {
        int wins = 0;
        long loss = 0;
        int runs = 300;
        for (int i = 0; i < runs; i++) {
            Result result = fight(you, hp, foe, random, potions);
            if (result.won) {
                wins++;
                loss += hp - result.hpLeft;
            }
        }
        return new Forecast(wins * 100 / runs, wins == 0 ? hp : (int) (loss / wins));
    }
}
