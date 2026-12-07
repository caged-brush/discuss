package com.example.myapplication;

/**
 * A worldview for Beneath: the rules a story or a map icon belongs to. Each world has its own
 * colour, emblem and set of icons to drop on the map.
 */
enum World {
    SCP("scp", "🗄️", "SCP-style files", "Containment, protocols and redacted truths", 0xFF8B6CE0, true,
            "@microscope", "@biohazard", "@tubes", "@eye", "@torch", "@vhs", "@cctv", "@doors"),
    JUON("juon", "👻", "Grudge universe", "Sorrow stays in the rooms where it happened", 0xFFC2465A, true,
            "@ghost", "@mirror", "@doors", "@blood", "@candle", "@phone", "@shrine", "@evileyes"),
    PIRATE("pirate", "🏴‍☠️", "Pirate Age", "Fan-made tales of tides, bounties and treasure", 0xFFE9774F, true,
            "@galleon", "@flag", "@anchor", "@map", "@compass", "@chest", "@pskull", "@octopus", "@parrot"),
    CONSPIRACY("conspiracy", "🕵️", "Conspiracy universe", "Everything is connected. Nothing is checked.", 0xFF5C7AEA, true,
            "@spy", "@ufo", "@allseeing", "@radar", "@lens", "@eagle", "@alien", "@clip"),
    PARALLEL("parallel", "🌀", "Parallel universes", "The same city, a few degrees off", 0xFF3DC9C4, true,
            "@portal", "@mirror", "@cycle", "@moon", "@galaxy", "@dna", "@planet", "@infinity"),
    HISTORY("history", "📜", "Old news", "Nothing under the sun is new", 0xFFD4A84B, false,
            "@scroll", "@temple", "@swords", "@news", "@hourglass", "@key", "@scales", "@trumpet");

    final String id;
    final String emoji;
    final String title;
    final String tagline;
    final int color;
    /** Legends of this world glow after dark; old news glows in daylight instead. */
    final boolean glowsAtNight;
    final String[] icons;

    World(String id, String emoji, String title, String tagline, int color, boolean glowsAtNight, String... icons) {
        this.id = id;
        this.emoji = emoji;
        this.title = title;
        this.tagline = tagline;
        this.color = color;
        this.glowsAtNight = glowsAtNight;
        this.icons = icons;
    }

    static World find(String id) {
        for (World world : values()) if (world.id.equals(id)) return world;
        return null;
    }
}
