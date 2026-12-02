package com.example.myapplication;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Just enough Markdown for AI replies: **bold**, "# headings" and "- bullets". It returns the
 * cleaned text and where the bold ranges are, so the UI can apply spans.
 */
final class SimpleMarkdown {
    private static final Pattern HEADING = Pattern.compile("^\\s{0,3}#{1,6}\\s+(.*)$");
    private static final Pattern BULLET = Pattern.compile("^(\\s*)[-*•]\\s+(.*)$");

    static final class Result {
        final String text;
        /** Pairs of start (inclusive) and end (exclusive) offsets into {@link #text}. */
        final List<int[]> bold;

        Result(String text, List<int[]> bold) {
            this.text = text;
            this.bold = bold;
        }
    }

    private SimpleMarkdown() { }

    static Result parse(String markdown) {
        StringBuilder out = new StringBuilder();
        List<int[]> bold = new ArrayList<>();
        String[] lines = markdown.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean heading = false;
            Matcher headingMatch = HEADING.matcher(line);
            if (headingMatch.matches()) {
                line = headingMatch.group(1);
                heading = true;
            } else {
                Matcher bulletMatch = BULLET.matcher(line);
                if (bulletMatch.matches()) {
                    line = bulletMatch.group(1) + "• " + bulletMatch.group(2);
                }
            }
            int lineStart = out.length();
            appendWithBold(out, bold, line);
            if (heading) {
                bold.add(new int[]{lineStart, out.length()});
            }
            if (i < lines.length - 1) {
                out.append('\n');
            }
        }
        return new Result(out.toString(), bold);
    }

    private static void appendWithBold(StringBuilder out, List<int[]> bold, String line) {
        int index = 0;
        while (true) {
            int open = line.indexOf("**", index);
            int close = open < 0 ? -1 : line.indexOf("**", open + 2);
            if (open < 0 || close < 0) {
                // No complete pair left: keep the rest as it is
                out.append(line, index, line.length());
                return;
            }
            out.append(line, index, open);
            int start = out.length();
            out.append(line, open + 2, close);
            if (out.length() > start) {
                bold.add(new int[]{start, out.length()});
            }
            index = close + 2;
        }
    }
}
