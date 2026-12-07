package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * "The Last Timeline": the story mode. The reader is a traveller who was handed a worldline compass
 * and must recover four fragments of the Keystone message, each hidden in a different corner of the
 * app, then decide how to send it back. Progress is kept on the device.
 */
final class Story {
    enum Fragment {
        SURFACE("WHO", "Read a real news story in the Surface world.",
                "Every collapse began as a headline someone scrolled past. The message must be sent to those who read the news, not to those who make it."),
        ARCHIVE("WHEN", "Open a legend from Old news.",
                "The first signal in 1986 was not a warning. It was a return address. Whoever sent it was already standing in 2047, reading the same archive you hold now."),
        BENEATH("WHERE", "Open a legend in any other world Beneath.",
                "The worlds do not run side by side. They lean on each other, and the weight rests on one small place: a quiet town whose name the news never prints."),
        PEER("WHAT", "Open an icon left by another traveller, or add to a story.",
                "No single traveller holds the whole message. Seven were chosen; each carries a part that makes sense only when read next to someone else's.");

        final String word;
        final String how;
        final String text;

        Fragment(String word, String how, String text) {
            this.word = word;
            this.how = how;
            this.text = text;
        }
    }

    static final String[] PROLOGUE = {
            "2047.\n\nThe Will of the World has turned on humanity. First the dead stood up. Then the missiles flew. Then the ash, and a winter that has not ended. Every disaster arrived in an order too neat to be chance, as if someone were writing it.",
            "On an ordinary street in an ordinary year, a worn-out old man in a cracked lab coat finds you and holds out a brass disc.\n\n“Dr. Satoshi Nakamoto,” he says. “I come from a future you have not lived. In my timeline the Will of the World vented its wrath: zombies, nuclear winter, disasters without end. I crossed back to stop it, and I cannot do it alone. This is a worldline compass. Take it. I am commissioning you to find a way to defeat the Will.”",
            "“Why the news? Because the news is how the Will works. Every headline is a thread of fate it is weaving, one small event at a time, toward 2047. Read them closely. Each puzzle you solve cuts a thread and spoils its design.”\n\nThe Will notices. Scholars once named its pushback Ananke's Weight: the nearer you come to the truth, the harder the dice are loaded against you.",
            "The compass shows four fragments of the Keystone, the words that, sent to the past, can undo the Will's design.\n\nThey hide in real headlines, in the worlds Beneath, and in what other travellers leave on the map. Every journey into the Otherworld begins somewhere new, and you will not know what waits at each rift until you arrive.\n\nOpen the journal \uD83D\uDCD3 to see what you have found."
    };
    /** One picture per prologue page: the broken world, the doctor, the threat of fate, and other worlds. */
    static final int[] PROLOGUE_ART = {R.drawable.story_broken, R.drawable.story_doctor, R.drawable.story_fate, R.drawable.story_worlds};

    private Story() {}

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("story_" + uid, Context.MODE_PRIVATE);
    }

    static boolean prologueSeen(Context context, String uid) {
        return prefs(context, uid).getBoolean("prologue", false);
    }

    static void markPrologueSeen(Context context, String uid) {
        prefs(context, uid).edit().putBoolean("prologue", true).apply();
    }

    static Set<String> found(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("found", new HashSet<>()));
    }

    static boolean has(Context context, String uid, Fragment fragment) {
        return found(context, uid).contains(fragment.name());
    }

    /** The Keystone can be sent once every fragment is found and enough truth is gathered. */
    static boolean complete(Context context, String uid) {
        return found(context, uid).size() >= Fragment.values().length
                && Expedition.truth(context, uid) >= Expedition.TRUTH_GOAL;
    }

    /** Records a fragment. Returns true the first time, so the caller can announce it. */
    static boolean collect(Context context, String uid, Fragment fragment) {
        if (uid == null || !prologueSeen(context, uid)) return false;
        Set<String> all = found(context, uid);
        if (!all.add(fragment.name())) return false;
        prefs(context, uid).edit().putStringSet("found", all).apply();
        return true;
    }

    static boolean bossDown(Context context, String uid) {
        return prefs(context, uid).getBoolean("boss", false);
    }

    static void setBossDown(Context context, String uid) {
        prefs(context, uid).edit().putBoolean("boss", true).apply();
    }

    static boolean howToSeen(Context context, String uid) {
        return prefs(context, uid).getBoolean("howto", false);
    }

    static void markHowToSeen(Context context, String uid) {
        prefs(context, uid).edit().putBoolean("howto", true).apply();
    }

    static String ending(Context context, String uid) {
        return prefs(context, uid).getString("ending", null);
    }

    static void setEnding(Context context, String uid, String ending) {
        prefs(context, uid).edit().putString("ending", ending).apply();
    }

    static void reset(Context context, String uid) {
        prefs(context, uid).edit().clear().apply();
    }
}
