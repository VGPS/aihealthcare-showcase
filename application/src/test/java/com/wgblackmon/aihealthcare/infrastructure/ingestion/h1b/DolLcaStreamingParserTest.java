package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DolLcaStreamingParser} against small, synthetic
 * fixture workbooks built with {@code XSSFWorkbook} and written to a temp
 * file (matching {@link DolLcaStreamingParser#parse}'s path-based signature,
 * not an in-memory stream) — no live DOL download is used. Covers the
 * filtering/aggregation rules described in
 * {@code docs/slice-wf2-h1b-lca-harvester.md} §7: NAICS match, employer-name
 * match outside NAICS scope, non-matching rows excluded, denied/withdrawn
 * rows excluded, and secondary-entity counting.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-16
 * @updated 2026-12-17
 */
class DolLcaStreamingParserTest {

    private static final String[] HEADERS = {
            "CASE_STATUS", "EMPLOYER_NAME", "NAICS_CODE", "SOC_CODE", "SOC_TITLE",
            "TOTAL_WORKER_POSITIONS", "SECONDARY_ENTITY"
    };

    private final DolLcaStreamingParser parser = new DolLcaStreamingParser();

    private Path fixture(String[][] rows) throws Exception {
        Path tempFile = Files.createTempFile("dol-lca-fixture-", ".xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet("LCA_Data");
            org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                headerRow.createCell(i).setCellValue(HEADERS[i]);
            }
            for (int r = 0; r < rows.length; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            try (OutputStream out = Files.newOutputStream(tempFile)) {
                workbook.write(out);
            }
        }
        tempFile.toFile().deleteOnExit();
        return tempFile;
    }

    @Test
    void aggregatesHealthcareNaicsMatch() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"CERTIFIED", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "N"}
        });

        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2,
                List.of("621", "622", "623"), name -> false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).employerNameRaw()).isEqualTo("Trinity Health Corp");
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(1);
    }

    @Test
    void excludesNonHealthcareNaicsWithNoNameMatch() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"CERTIFIED", "Generic Tech Corp", "511210", "15-1211", "Computer Systems Analysts", "1", "N"}
        });

        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2,
                List.of("621", "622", "623"), name -> false);

        assertThat(result).isEmpty();
    }

    @Test
    void includesNonHealthcareNaicsWhenEmployerNameMatches() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"CERTIFIED", "Example Health Corp", "511210", "15-1211", "Computer Systems Analysts", "1", "N"}
        });

        Predicate<String> matcher = name -> name.toLowerCase().contains("example health");
        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2, List.of("621", "622", "623"), matcher);

        assertThat(result).hasSize(1);
    }

    @Test
    void excludesDeniedAndWithdrawnRows() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"DENIED", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "N"},
                {"WITHDRAWN", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "N"}
        });

        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2,
                List.of("621", "622", "623"), name -> false);

        assertThat(result).isEmpty();
    }

    @Test
    void countsSecondaryEntityPlacementsSeparately() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"CERTIFIED", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "Y"},
                {"CERTIFIED", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "N"}
        });

        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2,
                List.of("621", "622", "623"), name -> false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(2);
        assertThat(result.get(0).secondaryEntityFilingCount()).isEqualTo(1);
    }

    @Test
    void groupsByEmployerAndSocCodeSeparately() throws Exception {
        Path xlsx = fixture(new String[][]{
                {"CERTIFIED", "Trinity Health Corp", "622110", "29-1141", "Registered Nurses", "1", "N"},
                {"CERTIFIED", "Trinity Health Corp", "622110", "15-1211", "Computer Systems Analysts", "1", "N"}
        });

        List<H1bLcaRawAggregate> result = parser.parse(xlsx, 2026, 2,
                List.of("621", "622", "623"), name -> false);

        assertThat(result).hasSize(2);
    }
}
