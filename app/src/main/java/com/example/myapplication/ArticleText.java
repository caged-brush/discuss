package com.example.myapplication;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls the readable paragraphs out of a news page so the Game Master can build a riddle from the real text.
 * It fetches the page itself and reads the {@code <p>} tags; nothing is run, so the article WebView can keep
 * JavaScript switched off. Pages that need scripts or sit behind a paywall simply give few paragraphs.
 */
final class ArticleText {
    private static final int MAX_BYTES = 1_500_000;
    private static final Pattern NOISE = Pattern.compile("(?is)<(script|style|noscript|svg|nav|footer|aside)\\b.*?</\\1>");
    private static final Pattern PARAGRAPH = Pattern.compile("(?is)<p\\b[^>]*>(.*?)</p>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]*>");
    private static final Pattern ENTITY = Pattern.compile("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);");

    private ArticleText() {}

    /** Blocking; call off the main thread. Returns an empty list when the page cannot be read. */
    static List<String> fetch(String address) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(address);
            if (!url.getProtocol().equals("https") && !url.getProtocol().equals("http")) return new ArrayList<>();
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Mobile");
            connection.setRequestProperty("Accept", "text/html");
            if (connection.getResponseCode() >= 400) return new ArrayList<>();
            String type = connection.getContentType();
            if (type != null && !type.toLowerCase(java.util.Locale.ROOT).contains("html")) return new ArrayList<>();
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1 && out.size() < MAX_BYTES) out.write(buffer, 0, read);
                return paragraphs(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            return new ArrayList<>();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** The text of each long-enough paragraph in the HTML, tags and entities removed. */
    static List<String> paragraphs(String html) {
        List<String> out = new ArrayList<>();
        String body = NOISE.matcher(html).replaceAll(" ");
        Matcher matcher = PARAGRAPH.matcher(body);
        while (matcher.find() && out.size() < 60) {
            String text = decode(TAG.matcher(matcher.group(1)).replaceAll("")).replaceAll("\\s+", " ").trim();
            if (text.length() >= 60 && !out.contains(text)) out.add(text);
        }
        return out;
    }

    static String decode(String text) {
        Matcher matcher = ENTITY.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            String value;
            if (name.startsWith("#")) {
                try {
                    int code = name.startsWith("#x") || name.startsWith("#X")
                            ? Integer.parseInt(name.substring(2), 16) : Integer.parseInt(name.substring(1));
                    value = new String(Character.toChars(code));
                } catch (IllegalArgumentException e) {
                    value = " ";
                }
            } else {
                switch (name) {
                    case "amp": value = "&"; break;
                    case "lt": value = "<"; break;
                    case "gt": value = ">"; break;
                    case "quot": value = "\""; break;
                    case "apos": value = "'"; break;
                    case "nbsp": value = " "; break;
                    case "rsquo": case "lsquo": value = "'"; break;
                    case "rdquo": case "ldquo": value = "\""; break;
                    case "mdash": case "ndash": value = "-"; break;
                    default: value = " ";
                }
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
