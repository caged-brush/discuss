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
                "The 1986 telegram was not a warning. It was a return address. Whoever sent it was already standing in 2047, reading the same archive you hold now."),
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
            "2047.\n\nEvery screen on Earth is showing the same headline:\n\n“NO ONE LEFT TO READ THIS.”\n\nFirst the outbreak. Then the missiles. Then the ash, and a winter that has not ended. The last working newsroom is a ruin called Hearsay.",
            "In its archive lies a clipping nobody can explain.\n\n3 March 1986. A telegram reaches eleven newspapers on four continents:\n\n“THE QUIET ONE WAKES IN 2047. ASK THE LONG-DEAD.”\n\nNo sender. No trace of the wire it travelled on. It is still the oldest unsolved mystery in the archive.",
            "A woman in a cracked lab coat finds you in the snow.\n\n“Dr. Okoye,” she says. “No time. This compass moves you between worldlines. I gave one to you and to six others, all as lost as you are.”\n\nShe presses a brass disc into your palm. When you look up, she is gone.",
            "The Delphi Institute spent decades on a puzzle in the archive. Every researcher who came close to an answer met a run of absurd bad luck: lost files, stalled trains, a lamp that fell at the wrong second.\n\nThe Institute's scholars gave the pushback a name, borrowed from the Greek goddess of necessity: Ananke's Weight. The nearer you come to the truth, the harder the dice are loaded against you.",
            "The compass shows four fragments of the Keystone message, the words that must reach the past before the telegram is sent.\n\nThey hide in real headlines, in old news, in the worlds Beneath, and in what other travellers leave on the map.\n\nOpen the journal 📓 to see what you have found."
    };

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
