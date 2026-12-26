import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone runner that lints the pasteable body of every option in a LinkedIn post,
 * LinkedIn newsletter or YouTube comment draft file using the real SlopLinter.lintWiki().
 *
 * Used only by scripts/lint-drafts.sh, which compiles the repo's SlopLinter source next to
 * this file in a temp directory. Lives outside the Maven source tree on purpose, so it has
 * no Spring, Lombok or SLF4J dependency; it reports through stdout, which is its output.
 *
 * Recognised option bodies (start marker to end marker):
 *   "===== POST BODY ====="      to "===== FIRST COMMENT"   (feed post)
 *   "===== PASTEABLE BODY ====="  to "===== EDITING NOTES"   (newsletter)
 *   "===== COMMENT ====="        to "===== NOTES"           (YouTube comment)
 *
 * Exit code is 1 if any option has a BLOCK finding, a score under 80, or a newsletter body
 * over 8,000 characters; otherwise 0.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-25
 * @updated 2026-12-25
 */
public class DraftLintRunner {

    private static final int PASS_SCORE = 80;
    private static final int NEWSLETTER_MAX_CHARS = 8000;

    private static final String[][] MARKERS = {
            {"===== POST BODY =====", "===== FIRST COMMENT", "post"},
            {"===== PASTEABLE BODY =====", "===== EDITING NOTES", "newsletter"},
            {"===== COMMENT =====", "===== NOTES", "comment"}
    };

    public static void main(String[] args) throws Exception {
        SlopLinter linter = new SlopLinter(SlopLinter.DEFAULT_BANNED_PHRASES);
        boolean failed = false;
        for (String file : args) {
            String text = Files.readString(Path.of(file));
            System.out.println("== " + Path.of(file).getFileName());
            int optionsFound = 0;
            for (String[] m : MARKERS) {
                failed |= lintKind(linter, text, m[0], m[1], m[2]);
                optionsFound += countOccurrences(text, m[0]);
            }
            if (optionsFound == 0) {
                System.out.println("  NO OPTION BODIES FOUND (check the section markers)");
                failed = true;
            }
        }
        System.exit(failed ? 1 : 0);
    }

    private static boolean lintKind(SlopLinter linter, String text, String start, String end, String kind) {
        boolean failed = false;
        int from = 0;
        int n = 0;
        while (true) {
            int s = text.indexOf(start, from);
            if (s < 0) {
                break;
            }
            int e = text.indexOf(end, s);
            if (e < 0) {
                e = text.length();
            }
            String body = text.substring(s + start.length(), e).strip();
            n++;
            SlopLinter.LintResult r = linter.lintWiki(body);
            List<String> blocks = new ArrayList<>();
            List<String> warns = new ArrayList<>();
            for (SlopLinter.Finding f : r.findings()) {
                String line = f.rule() + ": " + f.detail();
                if ("BLOCK".equals(String.valueOf(f.severity()))) {
                    blocks.add(line);
                } else {
                    warns.add(line);
                }
            }
            boolean tooLong = "newsletter".equals(kind) && body.length() > NEWSLETTER_MAX_CHARS;
            boolean pass = r.score() >= PASS_SCORE && blocks.isEmpty() && !tooLong;
            System.out.println("  " + kind + " option " + n + ": score " + r.score() + " "
                    + (pass ? "PASS" : "FAIL") + " (" + body.length() + " chars)");
            for (String b : blocks) {
                System.out.println("      BLOCK " + b);
            }
            for (String w : warns) {
                System.out.println("      WARN  " + w);
            }
            if (tooLong) {
                System.out.println("      FAIL  newsletter body over " + NEWSLETTER_MAX_CHARS + " chars");
            }
            failed |= !pass;
            from = e;
        }
        return failed;
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }
}
