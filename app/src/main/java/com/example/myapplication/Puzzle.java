package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One word puzzle made from a real news story. The Game Master (an AI or the offline fallback) writes the
 * passage and names the answer words; the app checks the player's picks and decides the reward.
 */
final class Puzzle {
    final String id;
    final Expedition.Tier tier;
    final String question;
    final List<String> words;
    final Set<Integer> answer;
    final String hint;
    final String reveal;

    Puzzle(String id, Expedition.Tier tier, String question, List<String> words, Set<Integer> answer, String hint, String reveal) {
        this.id = id;
        this.tier = tier;
        this.question = question;
        this.words = words;
        this.answer = answer;
        this.hint = hint;
        this.reveal = reveal;
    }

    /** Right when the player picked the answer words; a word that appears twice counts at either spot. */
    boolean correct(Set<Integer> picked) {
        if (picked.size() != answer.size()) return false;
        Set<String> want = new HashSet<>();
        for (int index : answer) want.add(normalize(words.get(index)));
        Set<String> got = new HashSet<>();
        for (int index : picked) got.add(normalize(words.get(index)));
        return want.equals(got) && got.size() == picked.size();
    }

    static String normalize(String word) {
        return word.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    static List<String> tokens(String passage) {
        List<String> out = new ArrayList<>();
        for (String piece : passage.trim().split("\\s+")) if (!normalize(piece).isEmpty()) out.add(piece);
        return out;
    }

    /**
     * Reads the GM's reply. Returns null when it breaks the rules in assets/gm_rules.md: bad JSON, a
     * passage of the wrong length, or answer words that are missing, repeated, or too many or few.
     */
    static Puzzle parse(String id, String reply) {
        if (reply == null) return null;
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JSONObject json = new JSONObject(reply.substring(start, end + 1));
            Expedition.Tier tier = Expedition.Tier.valueOf(json.getString("tier").trim().toUpperCase(Locale.ROOT));
            String question = json.getString("question").trim();
            List<String> words = tokens(json.getString("passage"));
            JSONArray wanted = json.getJSONArray("answer");
            if (question.isEmpty() || question.length() > 160) return null;
            if (words.size() < 8 || words.size() > 120) return null;
            if (wanted.length() < 1 || wanted.length() > 4) return null;
            Set<Integer> answer = new HashSet<>();
            for (int i = 0; i < wanted.length(); i++) {
                String target = normalize(wanted.getString(i));
                if (target.isEmpty()) return null;
                int found = -1;
                for (int w = 0; w < words.size(); w++) {
                    if (normalize(words.get(w)).equals(target) && !answer.contains(w)) {
                        found = w;
                        break;
                    }
                }
                if (found < 0) return null;
                answer.add(found);
            }
            return new Puzzle(id, tier, question, words, answer,
                    clip(json.optString("hint", ""), 120), clip(json.optString("reveal", ""), 200));
        } catch (JSONException | IllegalArgumentException e) {
            return null;
        }
    }

    private static String clip(String text, int max) {
        text = text.trim();
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** For the on-device cache: the same shape the GM writes, with the passage rebuilt from the tokens. */
    String toJson() {
        try {
            JSONObject json = new JSONObject();
            json.put("tier", tier.letter);
            json.put("question", question);
            json.put("passage", String.join(" ", words));
            JSONArray picks = new JSONArray();
            List<Integer> order = new ArrayList<>(answer);
            java.util.Collections.sort(order);
            for (int index : order) picks.put(words.get(index));
            json.put("answer", picks);
            json.put("hint", hint);
            json.put("reveal", reveal);
            return json.toString();
        } catch (JSONException e) {
            return "";
        }
    }
}
