package com.example.myapplication;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Equipment dropped by clues. A clue that carries an item makes you stronger once it is banked in the
 * real world; the best item in each slot is worn automatically.
 */
final class Gear {
    enum Slot { WEAPON, ARMOR, CHARM }

    static final class Item {
        final String clueId;
        final String name;
        final Slot slot;
        final int atk;
        final int def;
        final int crit;
        final int dodge;
        final int lifesteal;

        Item(String clueId, String name, Slot slot, int atk, int def, int crit, int dodge, int lifesteal) {
            this.clueId = clueId;
            this.name = name;
            this.slot = slot;
            this.atk = atk;
            this.def = def;
            this.crit = crit;
            this.dodge = dodge;
            this.lifesteal = lifesteal;
        }

        int power() {
            return atk * 2 + def * 2 + crit + dodge + lifesteal;
        }

        String describe() {
            StringBuilder out = new StringBuilder();
            if (atk > 0) out.append("ATK +").append(atk).append("  ");
            if (def > 0) out.append("DEF +").append(def).append("  ");
            if (crit > 0) out.append("Crit +").append(crit).append("%  ");
            if (dodge > 0) out.append("Dodge +").append(dodge).append("%  ");
            if (lifesteal > 0) out.append("Lifesteal ").append(lifesteal).append("%  ");
            return out.toString().trim();
        }
    }

    private static final Item[] ITEMS = {
            new Item("C1", "Stopped-Watch Plate", Slot.ARMOR, 0, 1, 0, 0, 0),
            new Item("C2", "Grey Scarf", Slot.CHARM, 0, 0, 0, 5, 0),
            new Item("B1", "Censor's Marker", Slot.WEAPON, 4, 0, 0, 0, 0),
            new Item("B2", "Funeral Coat", Slot.ARMOR, 0, 3, 0, 0, 0),
            new Item("B3", "Lead Die", Slot.CHARM, 0, 0, 12, 0, 0),
            new Item("A1", "Delphi Pen", Slot.WEAPON, 8, 0, 0, 0, 0),
            new Item("A2", "Compass Lid", Slot.CHARM, 0, 0, 0, 15, 0),
            new Item("A3", "Seven-Signature Cloak", Slot.ARMOR, 0, 7, 0, 0, 0),
            new Item("S1", "The Quiet Edge", Slot.WEAPON, 14, 0, 8, 0, 0),
            new Item("C3", "Cold Mug", Slot.CHARM, 0, 0, 0, 3, 0),
            new Item("C4", "Rain Slicker", Slot.ARMOR, 0, 2, 0, 0, 0),
            new Item("C5", "Lamplighter's Lens", Slot.CHARM, 0, 0, 4, 0, 0),
            new Item("B4", "Letter Opener", Slot.WEAPON, 6, 0, 0, 0, 0),
            new Item("B5", "Frozen Reel Vest", Slot.ARMOR, 0, 4, 0, 0, 0),
            new Item("B6", "Lifeboat Oar", Slot.WEAPON, 5, 0, 0, 0, 6),
            new Item("A4", "Keystone Draft Plate", Slot.ARMOR, 0, 9, 0, 0, 0),
            new Item("S3", "Ananke's Splinter", Slot.WEAPON, 18, 0, 10, 0, 10),
            new Item("S2", "Carrier Wave", Slot.CHARM, 0, 0, 5, 0, 20),
    };

    static final int BASE_ATK = 10;
    static final int BASE_DEF = 2;

    private Gear() {}

    static Item forClue(String clueId) {
        for (Item item : ITEMS) if (item.clueId.equals(clueId)) return item;
        return null;
    }

    /** The best owned item in each slot. */
    static List<Item> equipped(Set<String> owned) {
        List<Item> worn = new ArrayList<>();
        for (Slot slot : Slot.values()) {
            Item best = null;
            for (Item item : ITEMS) {
                if (item.slot != slot || !owned.contains(item.clueId)) continue;
                if (best == null || item.power() > best.power()) best = item;
            }
            if (best != null) worn.add(best);
        }
        return worn;
    }

    /** The item worn in a slot, or null. */
    static Item wornIn(Set<String> owned, Slot slot) {
        for (Item item : equipped(owned)) if (item.slot == slot) return item;
        return null;
    }

    /** Owned items that are not worn: weaker than what is worn in their slot. */
    static List<Item> bag(Set<String> owned) {
        List<Item> worn = equipped(owned);
        List<Item> spare = new ArrayList<>();
        for (Item item : ITEMS) if (owned.contains(item.clueId) && !worn.contains(item)) spare.add(item);
        return spare;
    }

    static Battle.Stats stats(Set<String> owned) {
        Battle.Stats stats = new Battle.Stats(BASE_ATK, BASE_DEF, 0, 0, 0);
        for (Item item : equipped(owned)) {
            stats = new Battle.Stats(stats.atk + item.atk, stats.def + item.def, stats.crit + item.crit,
                    stats.dodge + item.dodge, stats.lifesteal + item.lifesteal);
        }
        return stats;
    }
}
