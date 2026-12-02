package com.example.myapplication;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SimpleMarkdownTest {
    @Test
    public void boldMarkersAreRemovedAndRangesReported() {
        SimpleMarkdown.Result result = SimpleMarkdown.parse("a **b** c **de**");
        assertEquals("a b c de", result.text);
        assertEquals(2, result.bold.size());
        assertArrayEquals(new int[]{2, 3}, result.bold.get(0));
        assertArrayEquals(new int[]{6, 8}, result.bold.get(1));
    }

    @Test
    public void bulletsBecomeDotsAndKeepTheirIndent() {
        assertEquals("• one\n• two\n  • sub",
                SimpleMarkdown.parse("- one\n* two\n  - sub").text);
    }

    @Test
    public void headingsAreBold() {
        SimpleMarkdown.Result result = SimpleMarkdown.parse("## Title\nbody");
        assertEquals("Title\nbody", result.text);
        assertEquals(1, result.bold.size());
        assertArrayEquals(new int[]{0, 5}, result.bold.get(0));
    }

    @Test
    public void unmatchedMarkersStayAsTyped() {
        SimpleMarkdown.Result result = SimpleMarkdown.parse("a ** b");
        assertEquals("a ** b", result.text);
        assertTrue(result.bold.isEmpty());
    }

    @Test
    public void boldInsideABulletHasTheRightOffsets() {
        SimpleMarkdown.Result result = SimpleMarkdown.parse("first\n- **Key** point");
        assertEquals("first\n• Key point", result.text);
        assertArrayEquals(new int[]{8, 11}, result.bold.get(0));
    }
}
