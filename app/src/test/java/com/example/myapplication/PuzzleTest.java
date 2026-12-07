package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;

import org.junit.Test;

public class PuzzleTest {
    private static final String GOOD = "```json\n{\"tier\":\"B\",\"question\":\"Pick who, where and how many.\","
            + "\"passage\":\"Engineers in Lisbon switched off 40 reactors on Tuesday after the grid failed again.\","
            + "\"answer\":[\"Engineers\",\"Lisbon\",\"40\"],\"hint\":\"h\",\"reveal\":\"r\"}\n```";

    @Test
    public void parsesReplyWithFencesAndMapsAnswersToWords() {
        Puzzle puzzle = Puzzle.parse("x", GOOD);
        assertNotNull(puzzle);
        assertEquals(Expedition.Tier.B, puzzle.tier);
        assertEquals(new HashSet<>(Arrays.asList(0, 2, 5)), puzzle.answer);
        assertTrue(puzzle.correct(new HashSet<>(Arrays.asList(0, 2, 5))));
        assertTrue(!puzzle.correct(new HashSet<>(Arrays.asList(0, 2))));
    }

    @Test
    public void rejectsRuleBreakingReplies() {
        assertNull(Puzzle.parse("x", "not json"));
        assertNull(Puzzle.parse("x", GOOD.replace("\"Lisbon\"", "\"Paris\"")));
        assertNull(Puzzle.parse("x", GOOD.replace("\"tier\":\"B\"", "\"tier\":\"Z\"")));
        assertNull(Puzzle.parse("x", GOOD.replace("[\"Engineers\",\"Lisbon\",\"40\"]", "[]")));
        assertNull(Puzzle.parse("x", GOOD.replace("[\"Engineers\",\"Lisbon\",\"40\"]", "[\"Lisbon\",\"Lisbon\"]")));
    }

    @Test
    public void repeatedAnswerWordCountsAtEitherSpot() {
        Puzzle puzzle = Puzzle.parse("x", "{\"tier\":\"C\",\"question\":\"q\",\"passage\":\"Agility built Digit and Agility sold Digit robots in Oregon last year\","
                + "\"answer\":[\"Agility\",\"Oregon\"]}");
        assertNotNull(puzzle);
        assertTrue(puzzle.correct(new HashSet<>(Arrays.asList(4, 9))));
        assertTrue(puzzle.correct(new HashSet<>(Arrays.asList(0, 9))));
        assertTrue(!puzzle.correct(new HashSet<>(Arrays.asList(0, 4))));
    }

    @Test
    public void cacheRoundTripKeepsThePuzzle() {
        Puzzle puzzle = Puzzle.parse("x", GOOD);
        Puzzle again = Puzzle.parse("x", puzzle.toJson());
        assertNotNull(again);
        assertEquals(puzzle.answer, again.answer);
        assertEquals(puzzle.words, again.words);
    }

    @Test
    public void offlineGmMakesSolvablePuzzleAndScalesWithWeight() {
        String title = "Engineers in Lisbon switch off 40 reactors";
        String body = "The national grid failed again on Tuesday, forcing operators to restart several plants.";
        Puzzle easy = GameMaster.offline("abc", title, body, "", 5);
        Puzzle hard = GameMaster.offline("abc", title, body, "", 90);
        assertNotNull(easy);
        assertEquals(Expedition.Tier.C, easy.tier);
        assertTrue(easy.answer.size() >= 1 && easy.answer.size() <= 2);
        assertEquals(Expedition.Tier.S, hard.tier);
        assertTrue(hard.answer.size() >= 1 && hard.answer.size() <= 4);
        // Every answer is strictly longer than every non-answer word that appears once.
        int shortest = Integer.MAX_VALUE;
        for (int i : hard.answer) shortest = Math.min(shortest, Puzzle.normalize(hard.words.get(i)).length());
        for (int i = 0; i < hard.words.size(); i++) {
            if (!hard.answer.contains(i)) assertTrue(Puzzle.normalize(hard.words.get(i)).length() < shortest
                    || java.util.Collections.frequency(hard.words, hard.words.get(i)) > 1);
        }
        assertEquals(easy.answer, GameMaster.offline("abc", title, body, "", 5).answer);
        assertNull(GameMaster.offline("abc", "Short", "", "", 5));
    }

    @Test
    public void offlinePuzzleUsesTheArticleOpeningAndFiltersBoilerplate() {
        String article = GameMaster.articleText(Arrays.asList(
                "Subscribe to our newsletter for the very latest in news and analysis delivered daily.",
                "Engineers in Lisbon switched off forty reactors on Tuesday after the national grid failed for the third time this month.",
                "short"));
        assertTrue(!article.contains("newsletter"));
        Puzzle puzzle = GameMaster.offline("z", "H", "S", article, 10);
        assertNotNull(puzzle);
        assertEquals("Engineers", puzzle.words.get(0));
    }

    @Test
    public void extractsParagraphsFromHtml() {
        String html = "<html><script>var p='<p>" + "x".repeat(80) + "</p>';</script><nav><p>" + "n".repeat(80) + "</p></nav>"
                + "<p class=\"a\">Engineers in <b>Lisbon</b> switched off forty reactors &amp; waited on Tuesday&#8217;s grid report today.</p>"
                + "<p>short</p></html>";
        java.util.List<String> got = ArticleText.paragraphs(html);
        assertEquals(1, got.size());
        assertTrue(got.get(0).startsWith("Engineers in Lisbon switched off forty reactors & waited on Tuesday"));
    }

    @Test
    public void requestIsMarkdownWithWeight() {
        String request = GameMaster.request("Head", "bbc.com", "Sum\nmary", "Body text here", 42);
        assertTrue(request.contains("- Headline: Head"));
        assertTrue(request.contains("- Summary: Sum mary"));
        assertTrue(request.contains("- Weight: 42"));
        assertTrue(request.contains("- Article text: Body text here"));
    }

    @Test
    public void weavePicksMustBeSpreadApart() {
        assertTrue(Weave.farEnough(Arrays.asList(5, 12), 8));
        assertTrue(!Weave.farEnough(Arrays.asList(5), 7));
        assertTrue(!Weave.farEnough(Arrays.asList(5), 4));
        assertTrue(Weave.farEnough(Arrays.asList(5), 8));
    }

    @Test
    public void weaveSentenceFollowsPickOrderAndTrimsPunctuation() {
        java.util.List<String> words = Arrays.asList("Engineers,", "in", "Lisbon", "switched", "off.");
        assertEquals("off Engineers Lisbon", Weave.sentence(words, Arrays.asList(4, 0, 2)));
    }

    @Test
    public void weaveJudgementParsingClampsAndRejectsJunk() {
        Weave.Judgement good = Weave.parse("```json\n{\"score\": 140, \"comment\": \"Neat.\"}\n```");
        assertNotNull(good);
        assertEquals(100, good.score);
        assertNull(Weave.parse("great sentence!"));
        assertNull(Weave.parse("{\"comment\":\"x\"}"));
        assertTrue(Weave.offline("grid failed reactors silent").score <= 60);
    }

    @Test
    public void weavePassageFallsBackToHeadlineAndSummary() {
        java.util.List<String> words = Weave.passage("", "Engineers in Lisbon switch off reactors", "The grid failed again on Tuesday, operators said, forcing many plants to restart before dawn broke over the city.");
        assertTrue(words.size() >= 20);
        assertEquals("Engineers", words.get(0));
    }
}
