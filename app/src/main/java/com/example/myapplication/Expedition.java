package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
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
    static final int MAX_HP = 100;
    /** Energy comes back in full over 24 hours. */
    static final float PER_HOUR = MAX_ENERGY / 24f;
    /** Truth needed before the Keystone can be sent. */
    static final int TRUTH_GOAL = 40;
    /** Chance that a new place holds a fight rather than a clue. */
    static final int FIGHT_PERCENT = 40;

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
            new Clue("B1", Tier.B, "Redacted twice", "A report on the first signal of 1986 was redacted by two agencies, each blacking out the paragraph the other left readable."),
            new Clue("B2", Tier.B, "The early obituary", "An obituary for Dr. Nakamoto is dated 2031. It describes a funeral held in snow."),
            new Clue("B3", Tier.B, "Dice in the drawer", "A drawer in the abandoned Delphi lab holds twelve lead-weighted dice, all resting on the date of the first outbreak."),
            new Clue("B4", Tier.B, "Unsent letters", "Forty letters addressed to “the next traveller” were never posted. Every envelope is already stamped with your handwriting."),
            new Clue("A1", Tier.A, "The founding paper", "The Delphi Institute's founding paper names the pushback Ananke's Weight: “The nearer a mind comes to the knot, the heavier the necessity that draws it away.”"),
            new Clue("A2", Tier.A, "Inside the lid", "Engraved inside the compass lid: “It does not point north. It points to the traveller who has not yet been told no.”"),
            new Clue("A3", Tier.A, "Seven signatures", "The Keystone message carries seven signatures. Six are travellers on the map. The seventh is yours."),
            new Clue("C5", Tier.C, "The lamplighter's ledger", "A lamplighter's ledger lists every street he lit in the last winter. The final entry is dated tomorrow."),
            new Clue("C6", Tier.C, "Two moons", "Three separate night-sky photographs from 2046 show a second moon, each time the same size, each time cropped out of the published version."),
            new Clue("B5", Tier.B, "The frozen broadcast", "A radio station has repeated one weather report for nine days. The listener hotline's only caller always asks for you by name."),
            new Clue("B6", Tier.B, "The empty lifeboat", "A lifeboat drifts ashore with a full log and no crew. Every entry ends mid-word, and every word would have been 'Weight'."),
            new Clue("A4", Tier.A, "The Keystone draft", "A draft of the Keystone message, in Dr. Nakamoto's hand, has one sentence struck out forty times. Under the ink: 'It is not an enemy. It is a reader.'"),
            new Clue("S1", Tier.S, "The Quiet One", "The Quiet One is not a person. It is the moment the Weight becomes aware of being pushed back, and it has waited sixty-one years for a traveller stubborn enough to wake it."),
            new Clue("S3", Tier.S, "The first reader", "The Weight was the first reader of the 1986 signal. It has been pushing back ever since, not to hide the message, but to be sure someone worthy would carry it."),
            new Clue("S2", Tier.S, "The carrier signal", "The 1986 signal's carrier wave matches your compass heartbeat. The sender was a traveller who succeeded, and was erased for it. Send the Keystone anyway.")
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
        if (!journeyActive(context, uid) || have < TRAVEL_COST) return false;
        prefs(context, uid).edit()
                .putFloat("energy", have - TRAVEL_COST)
                .putLong("energyAt", System.currentTimeMillis())
                .putString("place", place)
                .apply();
        return true;
    }

    /** Travel time: 300 ms per km, never under 20 s or over 15 min, so a trip is a wait but not a chore. */
    static final long MS_PER_KM = 300;
    static final long MIN_TRIP_MS = 20_000;
    static final long MAX_TRIP_MS = 15 * 60_000;

    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    static long tripMillis(double km) {
        if (demo) return 3_000;
        return Math.max(MIN_TRIP_MS, Math.min(MAX_TRIP_MS, Math.round(km * MS_PER_KM)));
    }

    /** Where the traveller stands, as {lat, lon}, or null before the first step of a journey. */
    static double[] position(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        if (!prefs.contains("posLat")) return null;
        double[] at = {Double.parseDouble(prefs.getString("posLat", "0")), Double.parseDouble(prefs.getString("posLon", "0"))};
        if (!tripActive(context, uid)) return at;
        double f = tripProgress(context, uid);
        double toLat = Double.parseDouble(prefs.getString("tripLat", "0"));
        double toLon = Double.parseDouble(prefs.getString("tripLon", "0"));
        return new double[]{at[0] + (toLat - at[0]) * f, at[1] + (toLon - at[1]) * f};
    }

    static void setPosition(Context context, String uid, double lat, double lon) {
        prefs(context, uid).edit().putString("posLat", Double.toString(lat)).putString("posLon", Double.toString(lon)).apply();
    }

    static boolean tripActive(Context context, String uid) {
        return prefs(context, uid).contains("tripEnd");
    }

    static String tripPlace(Context context, String uid) {
        return prefs(context, uid).getString("tripPlace", null);
    }

    static long tripRemaining(Context context, String uid) {
        return Math.max(0, prefs(context, uid).getLong("tripEnd", 0) - System.currentTimeMillis());
    }

    static double tripProgress(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        long start = prefs.getLong("tripStart", 0);
        long end = prefs.getLong("tripEnd", 0);
        if (end <= start) return 1;
        return Math.max(0, Math.min(1, (System.currentTimeMillis() - start) / (double) (end - start)));
    }

    static double[] tripTarget(Context context, String uid) {
        if (!tripActive(context, uid)) return null;
        SharedPreferences prefs = prefs(context, uid);
        return new double[]{Double.parseDouble(prefs.getString("tripLat", "0")), Double.parseDouble(prefs.getString("tripLon", "0"))};
    }

    /** Spends the energy and sets out; the trip ends by itself after its travel time. False if it cannot start. */
    static boolean startTrip(Context context, String uid, String place, double lat, double lon) {
        if (demo) prefs(context, uid).edit().putFloat("energy", MAX_ENERGY).putLong("energyAt", System.currentTimeMillis()).apply();
        int have = energy(context, uid);
        if (!journeyActive(context, uid) || tripActive(context, uid) || have < TRAVEL_COST) return false;
        SharedPreferences prefs = prefs(context, uid);
        double fromLat = Double.parseDouble(prefs.getString("posLat", Double.toString(lat)));
        double fromLon = Double.parseDouble(prefs.getString("posLon", Double.toString(lon)));
        long now = System.currentTimeMillis();
        prefs.edit().putFloat("energy", have - TRAVEL_COST).putLong("energyAt", now)
                .putString("posLat", Double.toString(fromLat)).putString("posLon", Double.toString(fromLon))
                .putString("tripPlace", place).putString("tripLat", Double.toString(lat)).putString("tripLon", Double.toString(lon))
                .putLong("tripStart", now).putLong("tripEnd", now + tripMillis(distanceKm(fromLat, fromLon, lat, lon)))
                .apply();
        Notifier.scheduleArrival(context, uid, place, prefs.getLong("tripEnd", now));
        Notifier.rescheduleFull(context, uid);
        return true;
    }

    /** Lands the traveller if the trip's time is up. Returns the place reached, or null if still on the way. */
    static String arrive(Context context, String uid) {
        if (!tripActive(context, uid) || tripRemaining(context, uid) > 0) return null;
        SharedPreferences prefs = prefs(context, uid);
        String place = prefs.getString("tripPlace", null);
        char event = rollEvent(new Random());
        List<Node> left = nodes(context, uid);
        double tLat = Double.parseDouble(prefs.getString("tripLat", "0"));
        double tLon = Double.parseDouble(prefs.getString("tripLon", "0"));
        for (Node node : new ArrayList<>(left)) {
            if (distanceKm(node.lat, node.lon, tLat, tLon) < 2) {
                event = node.type;
                left.remove(node);
            }
        }
        saveNodes(context, uid, left);
        prefs = prefs(context, uid);
        prefs.edit().putString("event", String.valueOf(event)).putString("posLat", prefs.getString("tripLat", "0")).putString("posLon", prefs.getString("tripLon", "0"))
                .putString("place", place).remove("tripPlace").remove("tripLat").remove("tripLon")
                .remove("tripStart").remove("tripEnd").apply();
        return place == null ? "" : place;
    }

    /** Adds energy, never past the maximum. */
    static final int POTION_HEAL = 40;

    static int potions(Context context, String uid) {
        return prefs(context, uid).getInt("potions", 0);
    }

    static void addPotions(Context context, String uid, int count) {
        prefs(context, uid).edit().putInt("potions", potions(context, uid) + count).apply();
    }

    /** Drinks one potion, healing up to the maximum. False when there is none or the traveller is already whole. */
    static boolean drinkPotion(Context context, String uid) {
        if (potions(context, uid) <= 0 || hp(context, uid) >= MAX_HP) return false;
        prefs(context, uid).edit().putInt("potions", potions(context, uid) - 1).apply();
        setHp(context, uid, hp(context, uid) + POTION_HEAL);
        return true;
    }

    static void spendPotions(Context context, String uid, int count) {
        if (count > 0) prefs(context, uid).edit().putInt("potions", Math.max(0, potions(context, uid) - count)).apply();
    }

    static void addEnergy(Context context, String uid, int amount) {
        int have = energy(context, uid);
        prefs(context, uid).edit().putFloat("energy", Math.min(MAX_ENERGY, have + amount))
                .putLong("energyAt", System.currentTimeMillis()).apply();
        Notifier.rescheduleFull(context, uid);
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

    /**
     * Adds a clue. During a journey it is only carried: it counts once the traveller is back in the
     * real world, and is lost if they fall. Outside a journey (a shared code) it counts at once.
     */
    static Found take(Context context, String uid, Clue clue) {
        boolean journey = journeyActive(context, uid);
        Set<String> owned = owned(context, uid);
        Set<String> carried = carried(context, uid);
        if (owned.contains(clue.id) || carried.contains(clue.id)) return new Found(clue, 0, clue.tier.truth, true);
        int gained = yield(clue.tier, weight(context, uid));
        SharedPreferences.Editor edit = prefs(context, uid).edit();
        if (journey) {
            carried.add(clue.id);
            edit.putStringSet("carried", carried).putInt("carriedTruth", carriedTruth(context, uid) + gained);
        } else {
            owned.add(clue.id);
            edit.putStringSet("clues", owned).putInt("truth", truth(context, uid) + gained);
        }
        edit.apply();
        return new Found(clue, gained, clue.tier.truth, false);
    }

    static boolean journeyActive(Context context, String uid) {
        return prefs(context, uid).getBoolean("journey", false);
    }

    static int hp(Context context, String uid) {
        return prefs(context, uid).getInt("hp", MAX_HP);
    }

    static void setHp(Context context, String uid, int hp) {
        // Demo mode: health never drops.
        if (demo) hp = MAX_HP;
        prefs(context, uid).edit().putInt("hp", Math.max(0, Math.min(MAX_HP, hp))).apply();
    }

    static Set<String> carried(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("carried", new HashSet<>()));
    }

    static int carriedTruth(Context context, String uid) {
        return prefs(context, uid).getInt("carriedTruth", 0);
    }

    /** A random starting place for each run: real cities, so the Otherworld always opens somewhere different. */
    static final Object[][] SPAWNS = {
            {"Lisbon", 38.72, -9.14}, {"Cairo", 30.04, 31.24}, {"Nairobi", -1.29, 36.82}, {"Lagos", 6.52, 3.38},
            {"Mumbai", 19.08, 72.88}, {"Bangkok", 13.76, 100.50}, {"Tokyo", 35.68, 139.69}, {"Seoul", 37.57, 126.98},
            {"Sydney", -33.87, 151.21}, {"Auckland", -36.85, 174.76}, {"Vancouver", 49.28, -123.12}, {"Denver", 39.74, -104.99},
            {"Chicago", 41.88, -87.63}, {"Mexico City", 19.43, -99.13}, {"Lima", -12.05, -77.04}, {"Buenos Aires", -34.60, -58.38},
            {"Sao Paulo", -23.55, -46.63}, {"Reykjavik", 64.15, -21.94}, {"London", 51.51, -0.13}, {"Prague", 50.08, 14.44},
            {"Istanbul", 41.01, 28.98}, {"Moscow", 55.76, 37.62}, {"Tehran", 35.69, 51.39}, {"Delhi", 28.61, 77.21},
            {"Jakarta", -6.21, 106.85}, {"Cape Town", -33.92, 18.42}, {"Anchorage", 61.22, -149.90}, {"New York", 40.71, -74.01}
    };
    static final String[] NODE_NAMES = {"Ash Rift", "Pale Gate", "Drowned Chapel", "Static Field", "Lantern Ruins", "Salt Bell",
            "Hollow Station", "Glass Orchard", "Quiet Pier", "Thread Market", "Cold Archive", "Last Lighthouse"};
    static final int NODE_COUNT = 6;
    /** Demo mode (a Settings switch): trips take three seconds and energy never runs out, so the whole loop can be shown quickly. */
    static volatile boolean demo;

    /** A marked place on the map. Its event is hidden until you arrive: C clue, F fight, S shrine. */
    static final class Node {
        final String name;
        final double lat;
        final double lon;
        final char type;

        Node(String name, double lat, double lon, char type) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
            this.type = type;
        }
    }

    static List<Node> nodes(Context context, String uid) {
        List<Node> list = new ArrayList<>();
        String raw = prefs(context, uid).getString("nodes", "");
        if (raw.isEmpty()) return list;
        for (String row : raw.split(";")) {
            String[] part = row.split("\\|");
            if (part.length == 4) list.add(new Node(part[0], Double.parseDouble(part[1]), Double.parseDouble(part[2]), part[3].charAt(0)));
        }
        return list;
    }

    private static void saveNodes(Context context, String uid, List<Node> list) {
        StringBuilder out = new StringBuilder();
        for (Node node : list) {
            if (out.length() > 0) out.append(';');
            out.append(node.name).append('|').append(node.lat).append('|').append(node.lon).append('|').append(node.type);
        }
        prefs(context, uid).edit().putString("nodes", out.toString()).apply();
    }

    /** Six random places 80 to 600 km around the start: two clues, two fights and two shrines, shuffled. */
    static List<Node> rollNodes(double lat, double lon, Random random) {
        List<String> names = new ArrayList<>(java.util.Arrays.asList(NODE_NAMES));
        java.util.Collections.shuffle(names, random);
        char[] types = {'C', 'C', 'F', 'F', 'S', 'S'};
        List<Node> list = new ArrayList<>();
        for (int i = 0; i < NODE_COUNT; i++) {
            double km = 80 + random.nextDouble() * 520;
            double bearing = random.nextDouble() * Math.PI * 2;
            double nodeLat = Math.max(-70, Math.min(70, lat + km / 111.0 * Math.cos(bearing)));
            double nodeLon = lon + km / (111.0 * Math.max(0.2, Math.cos(Math.toRadians(nodeLat)))) * Math.sin(bearing);
            list.add(new Node(names.get(i), nodeLat, nodeLon, types[i]));
        }
        java.util.Collections.shuffle(list, random);
        return list;
    }

    /** Entering the other world starts a journey somewhere random, with full health, nothing carried and fresh nodes. */
    static void startJourney(Context context, String uid) {
        startJourney(context, uid, new Random());
    }

    static void startJourney(Context context, String uid, Random random) {
        if (journeyActive(context, uid)) return;
        Object[] spawn = SPAWNS[random.nextInt(SPAWNS.length)];
        double lat = (Double) spawn[1];
        double lon = (Double) spawn[2];
        prefs(context, uid).edit().putBoolean("journey", true).putInt("hp", MAX_HP)
                .remove("carried").remove("carriedTruth").remove("place").remove("buffs").remove("event")
                .remove("tripPlace").remove("tripLat").remove("tripLon").remove("tripStart").remove("tripEnd")
                .putString("posLat", Double.toString(lat)).putString("posLon", Double.toString(lon))
                .putString("spawn", (String) spawn[0]).putBoolean("pickBuff", true).apply();
        saveNodes(context, uid, rollNodes(lat, lon, random));
    }

    static void setJourneyWorld(Context context, String uid, String world) {
        prefs(context, uid).edit().putString("world", world).apply();
    }

    static String journeyWorld(Context context, String uid) {
        return prefs(context, uid).getString("world", null);
    }

    static String spawnName(Context context, String uid) {
        return prefs(context, uid).getString("spawn", "");
    }

    /** True once per journey: the opening boon has not been picked yet. */
    static boolean takePendingBuff(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        if (!prefs.getBoolean("pickBuff", false)) return false;
        prefs.edit().remove("pickBuff").apply();
        return true;
    }

    static Set<String> buffs(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("buffs", new HashSet<>()));
    }

    /** Applies a chosen boon: instant ones act at once, stat ones last until the journey ends. */
    static void takeBuff(Context context, String uid, Buffs.Buff buff) {
        if (buff.instant()) {
            if (buff.heal > 0) setHp(context, uid, hp(context, uid) + buff.heal);
            if (buff.potions > 0) addPotions(context, uid, buff.potions);
            if (buff.energy > 0) addEnergy(context, uid, buff.energy);
            return;
        }
        Set<String> taken = buffs(context, uid);
        taken.add(buff.id);
        prefs(context, uid).edit().putStringSet("buffs", taken).apply();
    }

    /** The event at a place just reached: C, F or S. A marked node keeps its own; anywhere else is rolled. */
    static char takeEvent(Context context, String uid) {
        SharedPreferences prefs = prefs(context, uid);
        String event = prefs.getString("event", "C");
        prefs.edit().remove("event").apply();
        return event.charAt(0);
    }

    static char rollEvent(Random random) {
        int pick = random.nextInt(100);
        return pick < 35 ? 'F' : pick < 50 ? 'S' : 'C';
    }

    /** What a safe return brought home: how many clues and how much truth. */
    static int[] returnHome(Context context, String uid) {
        if (!journeyActive(context, uid)) return new int[]{0, 0};
        Set<String> owned = owned(context, uid);
        Set<String> carried = carried(context, uid);
        int count = 0;
        for (String id : carried) if (owned.add(id)) count++;
        int truth = carriedTruth(context, uid);
        prefs(context, uid).edit().putStringSet("clues", owned).putInt("truth", truth(context, uid) + truth)
                .putBoolean("journey", false).putInt("hp", MAX_HP)
                .remove("carried").remove("carriedTruth").remove("place").remove("posLat").remove("posLon")
                .remove("buffs").remove("nodes").remove("event").remove("pickBuff").remove("tripPlace").remove("tripLat").remove("tripLon").remove("tripStart").remove("tripEnd").apply();
        return new int[]{count, truth};
    }

    /** Falling in battle ends the journey and loses everything carried. */
    static int[] fall(Context context, String uid) {
        int[] lost = {carried(context, uid).size(), carriedTruth(context, uid)};
        prefs(context, uid).edit().putBoolean("journey", false).putInt("hp", MAX_HP)
                .remove("carried").remove("carriedTruth").remove("place").remove("posLat").remove("posLon")
                .remove("buffs").remove("nodes").remove("event").remove("pickBuff").remove("tripPlace").remove("tripLat").remove("tripLon").remove("tripStart").remove("tripEnd").apply();
        return lost;
    }

    /** What waits at a new place: a clue or a fight, evenly. */
    static boolean fightHere(Random random) {
        return random.nextInt(100) < FIGHT_PERCENT;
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
