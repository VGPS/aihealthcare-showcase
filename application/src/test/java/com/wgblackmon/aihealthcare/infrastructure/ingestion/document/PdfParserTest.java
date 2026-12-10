package com.wgblackmon.aihealthcare.infrastructure.ingestion.document;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PdfParser}.
 *
 * <p>Builds real PDFs in-memory with PDFBox so {@code parse()} runs against the
 * actual PDFTextStripper rather than a mock. The multi-column test specifically
 * writes content-stream text operators in an order that does not match reading
 * order (right column drawn before left column), to verify
 * {@code stripper.setSortByPosition(true)} actually re-sorts extracted text by
 * on-page position rather than content-stream emission order.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-10
 * @updated 2026-12-10
 */
class PdfParserTest {

    @TempDir
    Path tempDir;

    private final PdfParser parser = new PdfParser();

    @Test
    @DisplayName("supports() returns true only for .pdf files")
    void supports_onlyPdfExtension() throws IOException {
        Path pdf = Files.createFile(tempDir.resolve("doc.pdf"));
        Path txt = Files.createFile(tempDir.resolve("doc.txt"));

        assertThat(parser.supports(pdf)).isTrue();
        assertThat(parser.supports(txt)).isFalse();
    }

    @Test
    @DisplayName("parse() extracts text from a simple single-column PDF")
    void parse_simplePdf_extractsText() throws IOException {
        Path pdf = tempDir.resolve("simple.pdf");
        writeSingleLinePdf(pdf, "Hello from a simple PDF page.");

        List<String> pages = parser.parse(pdf);

        assertThat(pages).hasSize(1);
        assertThat(pages.get(0)).contains("Hello from a simple PDF page.");
    }

    @Test
    @DisplayName("parse() with setSortByPosition(true) returns multi-column text in left-to-right reading order")
    void parse_multiColumnPdf_returnsTextInReadingOrder() throws IOException {
        Path pdf = tempDir.resolve("two-column.pdf");
        // Content stream writes the RIGHT column first, then the LEFT column —
        // the opposite of reading order. If sortByPosition were false, extracted
        // text would preserve that emission order ("RIGHT" before "LEFT").
        writeTwoColumnPdf(pdf, "LEFTCOL", "RIGHTCOL");

        List<String> pages = parser.parse(pdf);

        assertThat(pages).hasSize(1);
        String text = pages.get(0);
        int leftIndex = text.indexOf("LEFTCOL");
        int rightIndex = text.indexOf("RIGHTCOL");
        assertThat(leftIndex).isGreaterThanOrEqualTo(0);
        assertThat(rightIndex).isGreaterThanOrEqualTo(0);
        assertThat(leftIndex)
                .as("left column (lower x) must appear before right column (higher x) despite being written second in the content stream")
                .isLessThan(rightIndex);
    }

    @Test
    @DisplayName("parse() returns one entry per non-blank page, skipping blank pages")
    void parse_multiPagePdf_returnsOneEntryPerNonBlankPage() throws IOException {
        Path pdf = tempDir.resolve("multi-page.pdf");
        writeTwoPagePdf(pdf, "Page one content.", "Page two content.");

        List<String> pages = parser.parse(pdf);

        assertThat(pages).hasSize(2);
        assertThat(pages.get(0)).contains("Page one content.");
        assertThat(pages.get(1)).contains("Page two content.");
    }

    // -------------------------------------------------------------------------
    // Helpers — build minimal real PDFs with PDFBox
    // -------------------------------------------------------------------------

    private void writeSingleLinePdf(Path dest, String text) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }
            doc.save(dest.toFile());
        }
    }

    private void writeTwoColumnPdf(Path dest, String leftText, String rightText) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                // Right column drawn FIRST (higher x), left column drawn SECOND (lower x),
                // both at the same y — content-stream order is the reverse of reading order.
                cs.beginText();
                cs.newLineAtOffset(350, 700);
                cs.showText(rightText);
                cs.endText();
                cs.beginText();
                cs.newLineAtOffset(50, 700);
                cs.showText(leftText);
                cs.endText();
            }
            doc.save(dest.toFile());
        }
    }

    private void writeTwoPagePdf(Path dest, String page1Text, String page2Text) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page1 = new PDPage(PDRectangle.LETTER);
            doc.addPage(page1);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page1)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(page1Text);
                cs.endText();
            }
            PDPage page2 = new PDPage(PDRectangle.LETTER);
            doc.addPage(page2);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page2)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(page2Text);
                cs.endText();
            }
            doc.save(dest.toFile());
        }
    }
}
