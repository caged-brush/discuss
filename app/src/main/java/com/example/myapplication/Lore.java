package com.example.myapplication;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The Hearsay archive: short in-world stories that ship with the app and sit on the map's Legends
 * layer, so the Beneath is never empty. All of it is invented; places are real, the tales are not.
 */
final class Lore {
    final String title;
    final ArticleTag tag;
    final String place;
    final double lat;
    final double lon;
    final String text;
    World world = World.PARALLEL;
    /** For old news: the year, and how today's headlines repeat it. */
    String year;
    String echo;

    Lore in(World world) {
        this.world = world;
        return this;
    }

    Lore old(String year, String echo) {
        this.world = World.HISTORY;
        this.year = year;
        this.echo = echo;
        return this;
    }

    Lore(String title, ArticleTag tag, String place, double lat, double lon, String text) {
        this.title = title;
        this.tag = tag;
        this.place = place;
        this.lat = lat;
        this.lon = lon;
        this.text = text;
    }

    /** The city part of the place, used to look up real news from the same town. */
    String city() {
        int comma = place.indexOf(',');
        return comma < 0 ? place : place.substring(0, comma);
    }

    /** True when this story belongs to the place the reader is looking at on the map. */
    boolean near(Place at, int scale) {
        String name = at.name(scale);
        if (name != null && place.toLowerCase(java.util.Locale.ROOT).contains(name.toLowerCase(java.util.Locale.ROOT))) {
            return true;
        }
        double limitKm = scale == Place.LOCAL ? 60 : scale == Place.REGION ? 300 : 0;
        if (limitKm == 0) return false;
        double dLat = Math.toRadians(lat - at.lat);
        double dLon = Math.toRadians(lon - at.lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(at.lat))
                * Math.cos(Math.toRadians(lat)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371 * 2 * Math.asin(Math.sqrt(a)) <= limitKm;
    }

    private static final List<Lore> CORE = Arrays.asList(
            new Lore("The Lantern of Gastown", ArticleTag.URBAN_LEGEND, "Vancouver, Canada", 49.2827, -123.1207,
                    "They say a lantern walks Water Street every foggy midnight, and the steam clock stops for one minute to let it pass. "
                            + "Nobody has seen who carries it. Those who follow the light home never remember the walk, only that their keys were already in their hand."),
            new Lore("The Last Train Announcer", ArticleTag.URBAN_LEGEND, "Tokyo, Japan", 35.6762, 139.6503,
                    "On the final loop line at 00:47 a calm voice announces a station that is not on any map. "
                            + "If you are the only passenger, the doors open anyway. The platform is clean, warm and empty, and the clock there runs one hour behind every other clock in the city."),
            new Lore("The Quiet Neighbours' Rent", ArticleTag.FOLKLORE, "Reykjavik, Iceland", 64.1466, -21.9426,
                    "Old families still leave a heel of rye bread on the lava rock at the first frost. "
                            + "The bread is always gone by morning, and in its place lies one smooth black pebble. "
                            + "Keep seven of them in a jar and your house will never be cold, but you will never again win an argument."),
            new Lore("The Ninth Hour Sundial", ArticleTag.MYTH, "Cairo, Egypt", 30.0444, 31.2357,
                    "One rooftop sundial in the old quarter is said to carry a ninth hour that no clock names. "
                            + "It falls between sunset and the call of the first star, and lasts exactly as long as someone is waiting for good news. "
                            + "When the news arrives, the hour closes like a hand."),
            new Lore("The Market That Sells Tomorrow", ArticleTag.STRANGE, "Mexico City, Mexico", 19.4326, -99.1332,
                    "A stall appears behind the flower sellers only on rainy Thursdays. It sells small paper bags, each marked with a date. "
                            + "Buyers say the bag holds exactly one ordinary afternoon, and that you must eat it before you wake. Nobody has ever been able to describe the taste."),
            new Lore("File HX-114: The Unlisted Platform", ArticleTag.SCP_FILE, "London, United Kingdom", 51.5074, -0.1278,
                    "Item: a platform of unknown length reached through a tiled corridor that is not present on surveys. "
                            + "Containment: none required; the corridor closes on its own at dawn. Note: seven staff have returned with identical umbrellas and no memory of owning them. Do not open the umbrellas indoors."),
            new Lore("Two Radios on the Third Mainland Bridge", ArticleTag.ROMANCE, "Lagos, Nigeria", 6.5244, 3.3792,
                    "Every evening in the traffic two strangers in neighbouring cars tune to the same station and sing the chorus at the red tail lights. "
                            + "They have never spoken. Last month one of them left a note under the other's wiper: only the word 'again'."),
            new Lore("The Tea Stall at Mile Zero", ArticleTag.STRANGE, "Mumbai, India", 19.0760, 72.8777,
                    "The chai there is always the right sweetness for whoever is drinking, even when you did not say. "
                            + "Regulars claim the owner has been seventy for forty years. Ask him what he is waiting for and he smiles and refills your glass."),
            new Lore("The Harbour Counts Its Own", ArticleTag.FOLKLORE, "Sydney, Australia", -33.8688, 151.2093,
                    "Ferry crews say that on the stillest nights the water beneath the Quay taps a number against the hulls. "
                            + "If the count matches the number aboard, the crossing is smooth. If it is one more, nobody counts again until morning."),
            new Lore("How the Mountain Learned to Lie Down", ArticleTag.MYTH, "Rio de Janeiro, Brazil", -22.9068, -43.1729,
                    "Once the great granite stood upright and blocked the sea from the sun. The sea asked politely for eleven years, "
                            + "then sang. The mountain, ashamed of its own stubbornness, bent forward and lay down, and that is why the whole bay is warm."),
            new Lore("Letters in the Cistern", ArticleTag.ROMANCE, "Istanbul, Turkey", 41.0082, 28.9784,
                    "Beneath the old city there is a stone pillar with an ear carved into it. People whisper letters to it and the water carries them. "
                            + "Two lovers living on opposite shores swear that each reply arrives on a boat of light, a minute before the question is asked."),
            new Lore("The Tablecloth Remembers", ArticleTag.URBAN_LEGEND, "Cape Town, South Africa", -33.9249, 18.4241,
                    "When the cloud spills over the mountain it is said to be laying a table for someone who is late. "
                            + "Hikers who sit at the edge hear cutlery and a chair being pulled out. Leave a seat free; the last person who did not got lost for a day and came back politer."),
            new Lore("The Bell That Rings Backward", ArticleTag.FOLKLORE, "Kathmandu, Nepal", 27.7172, 85.3240,
                    "One small bell in a courtyard is said to ring the previous hour instead of the current one. "
                            + "Shopkeepers set their mood by it: if it rings a happy hour twice, the day will repay the favour."),
            new Lore("Midnight Kiosk, Last Tango", ArticleTag.ROMANCE, "Buenos Aires, Argentina", -34.6037, -58.3816,
                    "At the corner kiosk a radio plays one tango per night, always the one you most needed to hear, and always cutting off before the final note. "
                            + "Couples who finish it by humming together are said never to need a second night."),
            new Lore("File HX-203: The 25th Hour Convenience Store", ArticleTag.SCP_FILE, "Seoul, South Korea", 37.5665, 126.9780,
                    "Item: a convenience store open between 24:00 and 01:00 by a clock that has been verified as correct. "
                            + "Stock is ordinary. Receipts, however, list purchases made by the customer on days they have not yet lived. Staff are cordial and request that you do not read ahead."),
            new Lore("The Closes Keep Count", ArticleTag.FOLKLORE, "Edinburgh, United Kingdom", 55.9533, -3.1883,
                    "The narrow stairways off the High Street are said to hold one more step than they show. "
                            + "Count them going down, and again coming up. If the numbers match, you were alone."),
            new Lore("The Express That Skips Tuesday", ArticleTag.URBAN_LEGEND, "New York, United States", 40.7128, -74.0060,
                    "Conductors whisper about a late express that does not stop at any station and does not run on Tuesdays. "
                            + "Riders say it is very quiet, and that someone always offers you their seat, and that the offer is the whole trip."),
            new Lore("The Aurora Switchboard", ArticleTag.STRANGE, "Whitehorse, Canada", 60.7212, -135.0568,
                    "Old trappers say the northern lights are a switchboard, and the green ribbon is a line being held open. "
                            + "If you stand still on the ice and say a name aloud, the sky flickers once in answer. Some names flicker twice."),
            new Lore("The Storyteller's Debt", ArticleTag.MYTH, "Marrakech, Morocco", 31.6295, -7.9811,
                    "A storyteller in the square once promised the moon an ending and never delivered. "
                            + "Each night since, a thin sliver of the moon goes missing until he finishes a tale, which is why the stories here never quite end."),
            new Lore("The Night Garden on the Roof", ArticleTag.STRANGE, "Singapore", 1.3521, 103.8198,
                    "On the roof of a certain car park, a garden blooms only between the last bus and the first. "
                            + "The flowers face downward, toward the lit windows, and are said to take one small worry from each home and keep it."),
            new Lore("The Volcano Keeps Hours", ArticleTag.FOLKLORE, "Auckland, New Zealand", -36.8485, 174.7633,
                    "Hill walkers swear the old cones are only asleep and keep strict hours: asleep by nine, a dream at midnight, awake for five minutes before sunrise. "
                            + "Be gone by then. Politeness is the whole of the law."),
            new Lore("The Matatu Poet", ArticleTag.STRANGE, "Nairobi, Kenya", -1.2921, 36.8219,
                    "A painted bus appears on the late routes with a driver who recites one line of a poem per stop. "
                            + "Passengers who stay to the end hear the whole thing and step off with a rhyme they cannot stop humming for a week."),
            new Lore("The Garua Weaver", ArticleTag.MYTH, "Lima, Peru", -12.0464, -77.0428,
                    "The grey winter mist is said to be spun by a patient weaver who works the sea into a blanket for the dry hills. "
                            + "She hums when it is nearly done. On that day, children are allowed to name the clouds."),
            new Lore("Lanterns Under the Willows", ArticleTag.ROMANCE, "Hanoi, Vietnam", 21.0285, 105.8542,
                    "A girl lit a lantern for a boy who never came, and left it on the lake. It drifted until it met another lantern lit for a girl who never came. "
                            + "The two floated together until morning, and that is the reason two lanterns are always sold side by side."),
            new Lore("The Foghorn's Seventh Note", ArticleTag.STRANGE, "San Francisco, United States", 37.7749, -122.4194,
                    "The bay's old foghorns sound six notes. Sailors insist there is a seventh that only the fog can hear, "
                            + "and that when it plays, the ships that were lost take one slow lap of the Golden Gate to say they are fine."),
            new Lore("File HX-311: The Lullaby in Server Room B", ArticleTag.SCP_FILE, "Mountain View, United States", 37.3861, -122.0839,
                    "Item: a data hall in which the cooling fans, at 03:12 each night, resolve into a lullaby of seventeen bars. "
                            + "Engineers report calm and a strong desire to log off. Uptime is perfect. Do not ask the system what it dreams about; it will tell you.")
    );

    static final List<Lore> ALL = build();

    private static List<Lore> build() {
        java.util.ArrayList<Lore> all = new java.util.ArrayList<>(CORE);
        for (Lore lore : CORE) {
            if (lore.tag == ArticleTag.SCP_FILE) lore.world = World.SCP;
        }
        for (String title : new String[]{"The Lantern of Gastown", "The Last Train Announcer", "The Closes Keep Count"}) {
            for (Lore lore : CORE) if (lore.title.equals(title)) lore.world = World.JUON;
        }
        for (String title : new String[]{"The Ninth Hour Sundial", "Two Radios on the Third Mainland Bridge", "The Tablecloth Remembers"}) {
            for (Lore lore : CORE) if (lore.title.equals(title)) lore.world = World.CONSPIRACY;
        }
        all.addAll(LoreWorlds.MORE);
        return Collections.unmodifiableList(all);
    }
}
