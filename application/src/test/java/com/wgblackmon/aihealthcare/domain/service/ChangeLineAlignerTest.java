package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChangeLineAlignerTest {

    @Test
    void editedLine_marksOnlyTheChangedWords() {
        ChangeLineAligner.Aligned a = ChangeLineAligner.align(
                List.of("Do not collect personal data without consent"),
                List.of("Do not collect personal information without consent"));

        assertThat(a.removed().get(0).segments())
                .anySatisfy(s -> assertThat(s.changed() && s.text().contains("data")).isTrue())
                .anySatisfy(s -> assertThat(!s.changed() && s.text().contains("Do not collect")).isTrue());
        assertThat(a.added().get(0).segments())
                .anySatisfy(s -> assertThat(s.changed() && s.text().contains("information")).isTrue());
    }

    @Test
    void unrelatedLines_stayUnpaired() {
        ChangeLineAligner.Aligned a = ChangeLineAligner.align(
                List.of("Old heading"), List.of("Completely different new paragraph here"));

        assertThat(a.removed().get(0).segments()).hasSize(1);
        assertThat(a.removed().get(0).segments().get(0).changed()).isFalse();
        assertThat(a.added().get(0).segments().get(0).changed()).isFalse();
    }

    @Test
    void listItems_getIndent_andHeadingsDoNot() {
        ChangeLineAligner.Aligned a = ChangeLineAligner.align(List.of(), List.of(
                "Don't compromise the privacy of others, including:",
                "a. Collecting personal data",
                "1) Another item",
                "• A bullet",
                "Inc. The company said so"));

        assertThat(a.added()).extracting(ChangeLineAligner.DisplayLine::indent)
                .containsExactly(0, 1, 1, 1, 0);
    }

    @Test
    void addedOrderIsKept_whenPairedOutOfOrder() {
        ChangeLineAligner.Aligned a = ChangeLineAligner.align(
                List.of("Alpha beta gamma delta"),
                List.of("Brand new unrelated line", "Alpha beta gamma epsilon"));

        assertThat(a.added().get(0).text()).isEqualTo("Brand new unrelated line");
        assertThat(a.added().get(1).segments()).anySatisfy(s -> assertThat(s.changed()).isTrue());
    }
}
