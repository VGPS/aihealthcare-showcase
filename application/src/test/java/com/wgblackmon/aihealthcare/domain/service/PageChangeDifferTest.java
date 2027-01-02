package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.PageDiff;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PageChangeDiffer}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
class PageChangeDifferTest {

    @Test
    void identicalText_producesEmptyDiff() {
        PageDiff diff = PageChangeDiffer.diff("A\n\nB", "A\n\nB");

        assertThat(diff.isEmpty()).isTrue();
    }

    @Test
    void addedLine_isReportedAsAdded() {
        PageDiff diff = PageChangeDiffer.diff("A\nB", "A\nB\nC");

        assertThat(diff.added()).containsExactly("C");
        assertThat(diff.removed()).isEmpty();
        assertThat(diff.addedCount()).isEqualTo(1);
    }

    @Test
    void removedLine_isReportedAsRemoved() {
        PageDiff diff = PageChangeDiffer.diff("A\nB\nC", "A\nC");

        assertThat(diff.removed()).containsExactly("B");
        assertThat(diff.added()).isEmpty();
    }

    @Test
    void editedLine_showsAsOneRemovedAndOneAdded() {
        PageDiff diff = PageChangeDiffer.diff(
                "Not for medical advice.\nOther text.",
                "For informational use only.\nOther text.");

        assertThat(diff.removed()).containsExactly("Not for medical advice.");
        assertThat(diff.added()).containsExactly("For informational use only.");
    }

    @Test
    void reorderingAndWhitespaceOnly_produceNoDiff() {
        PageDiff diff = PageChangeDiffer.diff("A\nB\nC", "  C \n\n\nA\n B");

        assertThat(diff.isEmpty()).isTrue();
    }

    @Test
    void duplicateLines_areCountedAsAMultiset() {
        PageDiff diff = PageChangeDiffer.diff("A\nA", "A\nA\nA");

        assertThat(diff.added()).containsExactly("A");
        assertThat(diff.removed()).isEmpty();
    }

    @Test
    void nullInputs_areTreatedAsEmpty() {
        PageDiff diff = PageChangeDiffer.diff(null, "A");

        assertThat(diff.added()).containsExactly("A");
        assertThat(PageChangeDiffer.diff(null, null).isEmpty()).isTrue();
    }

    @Test
    void windowsLineBreaks_areSplit() {
        PageDiff diff = PageChangeDiffer.diff("A\r\nB", "A\r\nB\r\nC");

        assertThat(diff.added()).containsExactly("C");
    }

    @Test
    void manyAddedLines_areCappedButCountedInFull() {
        StringBuilder sb = new StringBuilder();
        int total = PageChangeDiffer.MAX_LINES + 20;
        for (int i = 0; i < total; i++) {
            sb.append("line ").append(i).append('\n');
        }

        PageDiff diff = PageChangeDiffer.diff("", sb.toString());

        assertThat(diff.added()).hasSize(PageChangeDiffer.MAX_LINES);
        assertThat(diff.addedCount()).isEqualTo(total);
    }

    @Test
    void longLine_isCutWithEllipsis() {
        String longLine = "x".repeat(PageChangeDiffer.MAX_LINE_CHARS + 100);

        PageDiff diff = PageChangeDiffer.diff("", longLine);

        assertThat(diff.added().get(0)).hasSize(PageChangeDiffer.MAX_LINE_CHARS).endsWith("…");
    }

    @Test
    void leakedAttributeMarkupLines_areIgnored() {
        String leak = "alt=\"a card\" loading=\"lazy\" src=\"/x.png\"";

        PageDiff diff = PageChangeDiffer.diff("Real line", "Real line\n" + leak);

        assertThat(diff.isEmpty()).isTrue();
    }

    @Test
    void lineWithOneQuotedPair_isKeptAsWording() {
        PageDiff diff = PageChangeDiffer.diff("", "We said title=\"safe\" once");

        assertThat(diff.added()).hasSize(1);
    }

    @Test
    void gluedLanguagePicker_isIgnored() {
        String picker = "English (US)Spanish (Spain)Spanish (LatAm)JapaneseArabicAmharicBulgarianBengali";

        assertThat(PageChangeDiffer.diff("Real line", "Real line\n" + picker).isEmpty()).isTrue();
    }

    @Test
    void markupFragmentAndStubs_areIgnored() {
        String added = "p:only-of-type]:mb-0\">\nEnglish\n…\nSelect language";

        assertThat(PageChangeDiffer.diff("Real line", "Real line\n" + added).isEmpty()).isTrue();
    }

    @Test
    void normalSentenceWithCamelCaseBrand_isKept() {
        PageDiff diff = PageChangeDiffer.diff("", "OpenAI and ChatGPT updated the policy on Nov 20.");

        assertThat(diff.added()).hasSize(1);
    }

    @Test
    void typographicVariants_doNotCountAsChanges() {
        String before = "Don’t use it — “ever”";
        String after = "Don't use it - \"ever\"";

        assertThat(PageChangeDiffer.diff(before, after).isEmpty()).isTrue();
    }
}
