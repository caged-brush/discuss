package com.example.myapplication;

import java.util.Arrays;
import java.util.List;

/**
 * More of the Hearsay archive, grouped by worldview. The tales are invented. The old-news entries
 * are real history, told briefly and paired with a modern headline shape they repeat.
 */
final class LoreWorlds {
    private LoreWorlds() {}

    static final List<Lore> MORE = Arrays.asList(
            // Grudge universe: sorrow clings to rooms and spreads to whoever enters.
            new Lore("The Fourth Floor Does Not Exist", ArticleTag.URBAN_LEGEND, "Osaka, Japan", 34.6937, 135.5023,
                    "The lift buttons read 1, 2, 3, 5. On nights when the building is empty, the lift stops at a floor with no number, and the doors open onto a corridor that smells of wet cloth. "
                            + "Tenants leave a bowl of rice outside the lift. In the morning it is always empty, and the chopsticks are laid down neatly.").in(World.JUON),
            new Lore("Wet Footprints on Platform 3", ArticleTag.URBAN_LEGEND, "Kyoto, Japan", 35.0116, 135.7681,
                    "Last-train staff mop the same footprints every night, small and bare, walking toward the edge and never away from it. "
                            + "The grudge, they say, is not angry. It is simply still waiting for a train that was cancelled long ago.").in(World.JUON),
            new Lore("Room 312 Keeps Its Hair", ArticleTag.URBAN_LEGEND, "Sapporo, Japan", 43.0618, 141.3545,
                    "Housekeeping removes long black hair from the drain of Room 312 and finds more by evening. The hotel does not rent it any more, but the key is always missing from its hook at midnight. "
                            + "Guests in the next room report being politely asked, through the wall, whether they have seen a comb.").in(World.JUON),
            new Lore("The Counting Behind the Wall", ArticleTag.URBAN_LEGEND, "Nagoya, Japan", 35.1815, 136.9066,
                    "A child's voice counts slowly from one to ten inside the wall of a flat whose last tenants left in a hurry. "
                            + "Nobody has heard what happens at ten. Everyone who has reached nine agrees to move out before the voice does.").in(World.JUON),

            // Pirate Age: fan-made tales in a sea-and-bounty world.
            new Lore("The Compass That Points at the Next Island", ArticleTag.STRANGE, "Nassau, Bahamas", 25.0443, -77.3504,
                    "A harbour pilot keeps a compass that ignores the north. It points at whatever island you are destined to reach next, and sulks when you choose another. "
                            + "Crews say a good captain argues with it, and a great one thanks it for the warning.").in(World.PIRATE),
            new Lore("A Fruit That Tastes of the Sea", ArticleTag.MYTH, "Port-au-Prince, Haiti", 18.5944, -72.3074,
                    "A market woman sells a strange fruit, swirled like a shell, for exactly one coin. Whoever eats it can no longer swim and is never again afraid of the deep. "
                            + "Both facts, she explains, are the price and the prize.").in(World.PIRATE),
            new Lore("The Republic Nobody Could Find", ArticleTag.MYTH, "Toamasina, Madagascar", -18.1443, 49.3958,
                    "Old sailors tell of Libertalia, a free harbour where every flag was welcome and every crew voted on the course. Historians doubt it ever existed. "
                            + "Pirates answer that the best proof of a free place is that no map will admit to it.").in(World.PIRATE),
            new Lore("Wanted: The Sea Itself", ArticleTag.STRANGE, "Kingston, Jamaica", 17.9712, -76.7936,
                    "A bounty poster nailed to the old dock offers a fortune for the capture of the sea, dead or alive. "
                            + "Every crew that has tried reports the same thing: it was last seen leaving, and it took their anchor as a souvenir.").in(World.PIRATE),

            // Conspiracy universe: satire, with no real person or group accused.
            new Lore("The Pigeons Update on Tuesdays", ArticleTag.STRANGE, "Lisbon, Portugal", 38.7223, -9.1393,
                    "Every Tuesday at dawn the pigeons of the Alfama all face east for exactly nine seconds. Locals call it a software patch. "
                            + "A pastry-shop owner insists the birds are only checking whether her custard tarts are ready.").in(World.CONSPIRACY),
            new Lore("The Airport That Is Always Almost Finished", ArticleTag.STRANGE, "Denver, United States", 39.8561, -104.6737,
                    "Rumour holds that the terminal is under permanent construction so that the real terminal, beneath it, can stay unfinished in peace. "
                            + "Staff deny everything, cheerfully, while repainting a wall that was painted yesterday.").in(World.CONSPIRACY),
            new Lore("The Lighting Was Slightly Better", ArticleTag.STRANGE, "Houston, United States", 29.7604, -95.3698,
                    "A forum thread proves the moon landing was staged because the shadows are too photogenic. "
                            + "The replies point out that a thing can be real and still well lit. The thread has been pinned for eleven years.").in(World.CONSPIRACY),
            new Lore("The Swans Report to One Pond", ArticleTag.STRANGE, "Bruges, Belgium", 51.2093, 3.2247,
                    "Tourists notice that the swans of the canals never leave the town centre. Conspiracy walkers say they all report to a single pond at night. "
                            + "The pond, when visited, is empty except for a notice that says: staff meeting in progress.").in(World.CONSPIRACY),

            // Parallel universes: the same city, a few degrees off.
            new Lore("In the Other Toronto the Tower Leans", ArticleTag.STRANGE, "Toronto, Canada", 43.6532, -79.3832,
                    "Cross the right bridge at the right minute and the city is almost the same. The tower leans a few degrees toward the lake, and everyone politely pretends it has always done so. "
                            + "The coffee is better. That is how visitors know they should not stay.").in(World.PARALLEL),
            new Lore("The Berlin That Never Divided", ArticleTag.STRANGE, "Berlin, Germany", 52.5200, 13.4050,
                    "In the neighbouring universe the wall was never built, and the old checkpoint is a roundabout with a fountain. "
                            + "Sometimes the two cities overlap at dusk, and a tram arrives with passengers who do not know what the red line on the pavement is for.").in(World.PARALLEL),
            new Lore("The Second Moon Over Wellington", ArticleTag.STRANGE, "Wellington, New Zealand", -41.2866, 174.7756,
                    "On clear winter nights harbour watchers sometimes count two moons, one a little smaller and a little kinder. "
                            + "Astronomers say it is a trick of the water. The smaller moon says nothing, but waves back.").in(World.PARALLEL),
            new Lore("The Bridge That Exists on Odd Days", ArticleTag.STRANGE, "Prague, Czechia", 50.0755, 14.4378,
                    "A narrow footbridge appears downriver on odd-numbered days and leads to a square that is not on any map. "
                            + "Those who cross on the thirty-first never return, because there is no thirty-first on the other side.").in(World.PARALLEL),

            // Old news: real history, paired with the modern headline it rhymes with.
            new Lore("Tulip Mania", ArticleTag.STRANGE, "Amsterdam, Netherlands", 52.3676, 4.9041,
                    "In the winter of 1636 and 1637, contracts for tulip bulbs changed hands at prices said to equal a canal house, then collapsed within weeks. "
                            + "Historians now think the legend grew larger than the losses, but the shape was real: a thing everyone agrees is priceless, until Tuesday.")
                    .old("1637", "Every cycle of hot tokens, meme stocks and AI valuations: people buying the story of a price rather than the thing itself."),
            new Lore("The South Sea Bubble", ArticleTag.STRANGE, "London, United Kingdom", 51.5074, -0.1278,
                    "In 1720 shares in the South Sea Company soared on promises of trade wealth. Among the offers that year was a company 'for carrying on an undertaking of great advantage, but nobody to know what it is'. "
                            + "Thousands bought in. By autumn the price had collapsed and the courts were full.")
                    .old("1720", "Start-ups with a vague pitch and an enormous valuation, and investors who are afraid of being the one who did not buy."),
            new Lore("The Great Moon Hoax", ArticleTag.STRANGE, "New York, United States", 40.7128, -74.0060,
                    "In August 1835 the New York Sun ran a series claiming a famous astronomer had seen bat-winged people and unicorns on the moon through a giant telescope. "
                            + "Readers loved it, sales soared, and the paper never really apologised. Many people believed it for days.")
                    .old("1835", "Viral fabricated images and invented quotes: a story that is too good to check travels faster than its correction."),
            new Lore("The Night the Radio Invaded", ArticleTag.STRANGE, "New York, United States", 40.7580, -73.9855,
                    "On 30 October 1938 a radio drama about a Martian landing was said to have sent America into panic. Later research suggests the panic was smaller than the newspapers claimed, "
                            + "which may be the more interesting part: the press loved a story about gullible people.")
                    .old("1938", "A scandal about misinformation that was itself a little overstated, and a media rush to report on the public's reaction."),
            new Lore("The Frame-Breakers of Nottingham", ArticleTag.STRANGE, "Nottingham, United Kingdom", 52.9548, -1.1581,
                    "Between 1811 and 1816, skilled weavers in the East Midlands smashed the wide frames that made cloth with fewer workers. They were not against machines; they were against how the gains were shared. "
                            + "The authorities answered with troops and a hanging law.")
                    .old("1811", "Debates about automation and AI: not whether the machine works, but who is paid when it does."),
            new Lore("The Village That Shut Its Own Door", ArticleTag.STRANGE, "Eyam, United Kingdom", 53.2795, -1.6742,
                    "When plague reached the Derbyshire village of Eyam in 1665, its people agreed to isolate themselves rather than spread it. Supplies were left at the village boundary and payment was dropped into vinegar. "
                            + "Roughly a third survived. Neighbouring towns largely escaped.")
                    .old("1665", "Lockdowns and local quarantine: a community choosing a hard rule for the sake of strangers, and arguing about its cost for centuries."),
            new Lore("The Great Fear", ArticleTag.STRANGE, "Paris, France", 48.8566, 2.3522,
                    "In the summer of 1789 a rumour raced across rural France that hired brigands were coming to burn the harvest. Villages armed themselves against an enemy that was never there. "
                            + "The rumour moved faster than any rider could carry the truth.")
                    .old("1789", "Panics spread through group chats and feeds: an invisible threat, a fast rumour, and a whole town reacting at once."),
            new Lore("Black Thursday on Wall Street", ArticleTag.STRANGE, "New York, United States", 40.7069, -74.0113,
                    "In October 1929 stock prices fell sharply after a decade of ordinary people buying shares with borrowed money. "
                            + "Brokers called in loans, forcing more selling, which pushed prices lower still. The slide fed itself.")
                    .old("1929", "Leveraged retail trading, margin calls and apps that make speculation feel like a game.")
    );
}
