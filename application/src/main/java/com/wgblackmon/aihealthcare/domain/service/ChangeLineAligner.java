package com.wgblackmon.aihealthcare.domain.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Prepares removed and added lines of a page change for reading (VC-1).
 *
 * <p>Pairs each removed line with the added line that most resembles it (an edited sentence shows
 * up as one removed plus one added line), marks the words that differ between the two, and detects
 * list items such as "a. ..." or a bullet so the page can indent them under their heading. Pure
 * presentation logic over strings: it does not read or store anything, and it never alters the
 * recorded lines.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
public final class ChangeLineAligner {

    /** A run of words; {@code changed} is true when the words differ from the paired line. */
    public record Segment(String text, boolean changed) {}

    /** One line ready to display: its word segments and list indent (0 = normal, 1 = list item). */
    public record DisplayLine(String text, List<Segment> segments, int indent) {}

    /** Removed and added lines, each with word highlighting against its counterpart. */
    public record Aligned(List<DisplayLine> removed, List<DisplayLine> added) {}

    /** Minimum share of shared words for two lines to count as the same edited line. */
    static final double MIN_SIMILARITY = 0.5;

    private static final Pattern LIST_MARKER =
            Pattern.compile("^(?:\\(?(?:[a-zA-Z]|[0-9]{1,2})[.)]|[•▪◦*]|[-–—])\\s+\\S.*$");

    private ChangeLineAligner() {
    }

    /**
     * Aligns the removed and added lines of one change.
     *
     * @param removed removed lines (null treated as empty)
     * @param added   added lines (null treated as empty)
     * @return both sides as display lines, in the original order
     */
    public static Aligned align(List<String> removed, List<String> added) {
        List<String> rem = removed == null ? List.of() : removed;
        List<String> add = added == null ? List.of() : added;

        int[] pairOfRemoved = new int[rem.size()];
        boolean[] addedTaken = new boolean[add.size()];
        java.util.Arrays.fill(pairOfRemoved, -1);

        for (int i = 0; i < rem.size(); i++) {
            String[] left = words(rem.get(i));
            double best = MIN_SIMILARITY;
            int bestJ = -1;
            for (int j = 0; j < add.size(); j++) {
                if (addedTaken[j]) {
                    continue;
                }
                String[] right = words(add.get(j));
                double similarity = (double) lcsLength(left, right) / Math.max(left.length, right.length);
                if (similarity >= best) {
                    best = similarity;
                    bestJ = j;
                }
            }
            if (bestJ >= 0) {
                pairOfRemoved[i] = bestJ;
                addedTaken[bestJ] = true;
            }
        }

        List<DisplayLine> removedOut = new ArrayList<>();
        List<DisplayLine> addedOut = new ArrayList<>(add.size());
        for (int j = 0; j < add.size(); j++) {
            addedOut.add(null);
        }
        for (int i = 0; i < rem.size(); i++) {
            int j = pairOfRemoved[i];
            if (j < 0) {
                removedOut.add(plain(rem.get(i)));
            } else {
                boolean[][] changed = changedWords(words(rem.get(i)), words(add.get(j)));
                removedOut.add(highlighted(rem.get(i), changed[0]));
                addedOut.set(j, highlighted(add.get(j), changed[1]));
            }
        }
        for (int j = 0; j < add.size(); j++) {
            if (addedOut.get(j) == null) {
                addedOut.set(j, plain(add.get(j)));
            }
        }
        return new Aligned(removedOut, addedOut);
    }

    /** True for a line that starts like a list item ("a. text", "1) text", "• text"). */
    static boolean isListItem(String line) {
        return line != null && LIST_MARKER.matcher(line).matches();
    }

    private static DisplayLine plain(String line) {
        return new DisplayLine(line, List.of(new Segment(line, false)), isListItem(line) ? 1 : 0);
    }

    private static DisplayLine highlighted(String line, boolean[] changedFlags) {
        String[] raw = rawWords(line);
        List<Segment> segments = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        boolean runChanged = false;
        for (int i = 0; i < raw.length; i++) {
            boolean c = changedFlags[i];
            if (run.length() > 0 && c != runChanged) {
                segments.add(new Segment(run.toString(), runChanged));
                run.setLength(0);
            }
            runChanged = c;
            run.append(raw[i]).append(i < raw.length - 1 ? " " : "");
        }
        if (run.length() > 0) {
            segments.add(new Segment(run.toString(), runChanged));
        }
        if (segments.isEmpty()) {
            segments.add(new Segment(line, false));
        }
        return new DisplayLine(line, segments, isListItem(line) ? 1 : 0);
    }

    private static String[] rawWords(String line) {
        String trimmed = line == null ? "" : line.trim();
        return trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
    }

    /** Comparison words: same folding as the differ, so quote and dash variants are not "changes". */
    private static String[] words(String line) {
        String[] raw = rawWords(line);
        String[] keyed = new String[raw.length];
        for (int i = 0; i < raw.length; i++) {
            keyed[i] = PageChangeDiffer.key(raw[i]);
        }
        return keyed;
    }

    private static int lcsLength(String[] a, String[] b) {
        int[][] t = lcsTable(a, b);
        return t[a.length][b.length];
    }

    private static int[][] lcsTable(String[] a, String[] b) {
        int[][] t = new int[a.length + 1][b.length + 1];
        for (int i = 1; i <= a.length; i++) {
            for (int j = 1; j <= b.length; j++) {
                t[i][j] = a[i - 1].equals(b[j - 1])
                        ? t[i - 1][j - 1] + 1
                        : Math.max(t[i - 1][j], t[i][j - 1]);
            }
        }
        return t;
    }

    /** Per-word flags for both lines: true where the word is not part of the longest common run of words. */
    private static boolean[][] changedWords(String[] a, String[] b) {
        int[][] t = lcsTable(a, b);
        boolean[] ca = new boolean[a.length];
        boolean[] cb = new boolean[b.length];
        java.util.Arrays.fill(ca, true);
        java.util.Arrays.fill(cb, true);
        int i = a.length;
        int j = b.length;
        while (i > 0 && j > 0) {
            if (a[i - 1].equals(b[j - 1])) {
                ca[i - 1] = false;
                cb[j - 1] = false;
                i--;
                j--;
            } else if (t[i - 1][j] >= t[i][j - 1]) {
                i--;
            } else {
                j--;
            }
        }
        return new boolean[][] {ca, cb};
    }
}
