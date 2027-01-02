package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.PageDiff;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure line-level comparison of two versions of a page's extracted text.
 *
 * <p>Each non-blank line is trimmed, then compared as a multiset: a line counts as added when
 * the new text has more copies of it than the old text, and as removed in the opposite case.
 * Reordering and whitespace-only edits therefore produce no difference, while an edited line
 * shows as one removed line plus one added line. The output is capped so a wholesale rewrite
 * cannot store a page in full: at most {@link #MAX_LINES} lines per side, each at most
 * {@link #MAX_LINE_CHARS} characters. The returned counts are the totals before capping. Page-furniture
 * lines (leaked markup, glued language pickers, bare stubs such as "English") are ignored.
 *
 * <p>No framework dependencies. Does not fetch pages or persist anything.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public final class PageChangeDiffer {

    /** Maximum number of added lines, and of removed lines, kept per change. */
    public static final int MAX_LINES = 50;

    /** Maximum length of one kept line; longer lines are cut and end with an ellipsis. */
    public static final int MAX_LINE_CHARS = 500;

    private static final Pattern ATTRIBUTE_PAIR = Pattern.compile("[A-Za-z][\\w:-]*=\"");

    private static final Pattern GLUED_WORDS = Pattern.compile("[a-z)][A-Z]");

    private static final java.util.Set<String> STUBS =
            java.util.Set.of("english", "select language", "privacy & terms", "openai");

    private static final String QUOTES_SINGLE = "\u2018\u2019\u201B";
    private static final String QUOTES_DOUBLE = "\u201C\u201D";
    private static final String DASHES = "\u2010-\u2015\u2212";
    private static final String ELLIPSIS = "\u2026";
    private static final Pattern WHITESPACE = Pattern.compile("[\\s\u00A0\u2000-\u200B\u202F\u205F\u3000]+");

    private PageChangeDiffer() {
    }

    /**
     * Compares two versions of a page.
     *
     * @param oldText the earlier extracted text (null is treated as empty)
     * @param newText the later extracted text (null is treated as empty)
     * @return the capped added and removed lines with their uncapped counts
     */
    public static PageDiff diff(String oldText, String newText) {
        List<String> oldLines = lines(oldText);
        List<String> newLines = lines(newText);

        List<String> added   = unmatched(newLines, counts(oldLines));
        List<String> removed = unmatched(oldLines, counts(newLines));

        return new PageDiff(cap(added), cap(removed), added.size(), removed.size());
    }

    private static List<String> lines(String text) {
        List<String> result = new ArrayList<>();
        if (text == null) {
            return result;
        }
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (!line.isEmpty() && !isNoise(line)) {
                result.add(line);
            }
        }
        return result;
    }

    /**
     * True for a line that is page furniture rather than wording: leaked HTML markup, a language
     * picker run together without spaces, or a bare stub such as "English" or "...". Such lines are
     * ignored so they never appear as changes.
     */
    static boolean isNoise(String line) {
        return looksLikeMarkup(line) || looksLikeLanguagePicker(line) || isStub(line);
    }

    /** Two or more {@code name="value"} pairs, or a fragment such as {@code p:only-of-type]:mb-0">}. */
    static boolean looksLikeMarkup(String line) {
        if (line.contains("\">") || line.contains("]:") || line.contains("</")) {
            return true;
        }
        Matcher matcher = ATTRIBUTE_PAIR.matcher(line);
        int pairs = 0;
        while (matcher.find()) {
            pairs++;
            if (pairs >= 2) {
                return true;
            }
        }
        return false;
    }

    /** Language names glued together ("English (US)Spanish (Spain)Bulgarian...") or its screen-reader caption. */
    static boolean looksLikeLanguagePicker(String line) {
        if (line.toLowerCase().contains("drop down list to change the language")) {
            return true;
        }
        Matcher matcher = GLUED_WORDS.matcher(line);
        int joins = 0;
        while (matcher.find()) {
            joins++;
            if (joins >= 5) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStub(String line) {
        boolean hasLetterOrDigit = false;
        for (int i = 0; i < line.length(); i++) {
            if (Character.isLetterOrDigit(line.charAt(i))) {
                hasLetterOrDigit = true;
                break;
            }
        }
        return !hasLetterOrDigit || STUBS.contains(line.toLowerCase());
    }

    /**
     * Comparison key for a line: typographic variants (curly quotes, dash types, non-breaking and
     * other unusual spaces) are folded to plain forms and runs of whitespace collapse to one space,
     * so an edit that only changes those does not count as a change. The original line is what is
     * stored and shown.
     */
    public static String key(String line) {
        String k = line
                .replaceAll("[" + QUOTES_SINGLE + "]", "'")
                .replaceAll("[" + QUOTES_DOUBLE + "]", "\"")
                .replaceAll("[" + DASHES + "]", "-")
                .replace(ELLIPSIS, ".");
        return WHITESPACE.matcher(k).replaceAll(" ").trim();
    }

    private static Map<String, Integer> counts(List<String> lines) {
        Map<String, Integer> counts = new HashMap<>();
        for (String line : lines) {
            counts.merge(key(line), 1, Integer::sum);
        }
        return counts;
    }

    /** Lines of {@code source} that have no remaining match in {@code otherCounts}, in source order. */
    private static List<String> unmatched(List<String> source, Map<String, Integer> otherCounts) {
        Map<String, Integer> remaining = new HashMap<>(otherCounts);
        List<String> result = new ArrayList<>();
        for (String line : source) {
            String key = key(line);
            int left = remaining.getOrDefault(key, 0);
            if (left > 0) {
                remaining.put(key, left - 1);
            } else {
                result.add(line);
            }
        }
        return result;
    }

    private static List<String> cap(List<String> lines) {
        List<String> capped = new ArrayList<>();
        for (String line : lines) {
            if (capped.size() == MAX_LINES) {
                break;
            }
            capped.add(line.length() > MAX_LINE_CHARS
                    ? line.substring(0, MAX_LINE_CHARS - 1) + "…"
                    : line);
        }
        return capped;
    }
}
