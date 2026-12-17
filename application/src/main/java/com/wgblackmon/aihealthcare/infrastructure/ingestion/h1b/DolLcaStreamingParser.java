package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ooxml.util.SAXHelper;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler;
import org.apache.poi.xssf.model.SharedStrings;
import org.apache.poi.xssf.usermodel.XSSFComment;
import org.springframework.stereotype.Component;
import org.xml.sax.ContentHandler;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Streaming (SAX-based) parser for DOL OFLC's H-1B LCA Disclosure Data
 * {@code .xlsx} file.
 *
 * <p>Uses POI's {@code XSSFReader}/{@code XSSFSheetXMLHandler} event API
 * rather than {@code WorkbookFactory}/{@code XSSFWorkbook}, which would
 * materialize the entire 150–240MB file (≈700k rows, ~100 columns) in
 * memory — unsafe on the production host's {@code MemoryMax=3G} systemd
 * cap (see {@code docs/architecture.md} Deployment Shape → Hardening).
 * Peak memory here is bounded by the number of distinct
 * (employer, SOC code) groups that pass the filter, not by total row count,
 * because only the running aggregate map is held — individual rows are
 * discarded immediately after folding into it.
 *
 * <p>Column positions are read from the file's own header row by name, not
 * assumed from a fixed index — DOL's column layout has shifted across
 * fiscal years historically (see {@code docs/slice-wf2-h1b-lca-harvester.md}
 * §9).
 *
 * <p>Raises POI's {@code IOUtils} zip-entry byte-array allocation guard
 * ({@code MAX_RECORD_LENGTH}, default 100,000,000 bytes) on class load.
 * That guard exists to stop a malicious/corrupt zip entry from exhausting
 * heap via a single huge allocation (a "zip bomb" defense), but this
 * source file is a trusted DOL government publication, not user upload,
 * and its decompressed shared-strings XML part alone legitimately exceeds
 * 500MB at ~700k rows — verified empirically against the real production
 * file 2026-12-17, which failed to parse with the default limit
 * ("Tried to allocate an array of length 534,518,661... maximum... is
 * 100,000,000") despite downloading successfully.
 *
 * <p>{@link #parse(Path, int, int, List, Predicate)} opens the already-
 * downloaded file by {@link Path}, not {@link InputStream} — {@code
 * OPCPackage.open(InputStream)} reads the entire zip through {@code
 * ZipInputStreamZipEntrySource}, which buffers every entry (including the
 * 500MB+ shared-strings part) into an in-memory {@code byte[]} regardless
 * of the SAX streaming API used downstream, defeating the whole point of
 * this class. Verified empirically 2026-12-17: the real production file
 * OOM'd the JVM heap at exactly that call site ({@code ZipPackage.<init>}
 * → {@code ZipInputStreamZipEntrySource.<init>} → {@code
 * ZipArchiveFakeEntry.<init>} → {@code IOUtils.toByteArray}) even after
 * the allocation-guard fix above. Opening by path instead uses POI's
 * random-access {@code ZipFile} entry source, which only materializes one
 * sheet-XML stream at a time via {@link XSSFReader#getSheetsData()}.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-12-16
 * @updated 2026-12-17
 */
@Slf4j
@Component
public class DolLcaStreamingParser {

    static {
        IOUtils.setByteArrayMaxOverride(700_000_000);
    }

    private static final String COL_CASE_STATUS = "CASE_STATUS";
    private static final String COL_EMPLOYER_NAME = "EMPLOYER_NAME";
    private static final String COL_NAICS_CODE = "NAICS_CODE";
    private static final String COL_SOC_CODE = "SOC_CODE";
    private static final String COL_SOC_TITLE = "SOC_TITLE";
    private static final String COL_TOTAL_WORKER_POSITIONS = "TOTAL_WORKER_POSITIONS";
    private static final String COL_SECONDARY_ENTITY = "SECONDARY_ENTITY";

    private static final List<String> TRACKED_COLUMNS = List.of(
            COL_CASE_STATUS, COL_EMPLOYER_NAME, COL_NAICS_CODE,
            COL_SOC_CODE, COL_SOC_TITLE, COL_TOTAL_WORKER_POSITIONS, COL_SECONDARY_ENTITY);

    /**
     * Parses the given xlsx input stream, filtering rows to those whose
     * NAICS code starts with one of {@code healthcareNaicsPrefixes} OR
     * whose employer name matches {@code employerNameMatcher}, and
     * aggregating certified-filing counts by (employer name, SOC code).
     *
     * @param xlsxPath               the already-downloaded xlsx file's local path; not deleted by this method
     * @param fiscalYear              fiscal year to stamp on every resulting aggregate (not a per-row column in the source file)
     * @param fiscalQuarter           fiscal quarter to stamp on every resulting aggregate
     * @param healthcareNaicsPrefixes NAICS code prefixes considered in-scope (e.g. "621", "622", "623")
     * @param employerNameMatcher     predicate over the raw EMPLOYER_NAME value; matches a directory company regardless of NAICS
     */
    public List<H1bLcaRawAggregate> parse(Path xlsxPath, int fiscalYear, int fiscalQuarter,
                                           List<String> healthcareNaicsPrefixes,
                                           Predicate<String> employerNameMatcher) throws Exception {
        log.debug("parse() | xlsxPath={}, fiscalYear={}, fiscalQuarter={}, healthcareNaicsPrefixes={}",
                  xlsxPath, fiscalYear, fiscalQuarter, healthcareNaicsPrefixes);

        Map<String, Aggregate> aggregates = new LinkedHashMap<>();

        try (OPCPackage pkg = OPCPackage.open(xlsxPath.toString(), PackageAccess.READ)) {
            XSSFReader reader = new XSSFReader(pkg);
            SharedStrings sharedStrings = reader.getSharedStringsTable();
            XMLReader xmlReader = SAXHelper.newXMLReader();

            RowCollector collector = new RowCollector(healthcareNaicsPrefixes, employerNameMatcher, aggregates,
                    fiscalYear, fiscalQuarter);
            ContentHandler handler = new XSSFSheetXMLHandler(reader.getStylesTable(), sharedStrings, collector, false);
            xmlReader.setContentHandler(handler);

            java.util.Iterator<InputStream> sheets = reader.getSheetsData();
            if (sheets.hasNext()) {
                try (InputStream sheet = sheets.next()) {
                    xmlReader.parse(new InputSource(sheet));
                }
            }
        }

        List<H1bLcaRawAggregate> result = aggregates.values().stream()
                .map(Aggregate::toRecord)
                .toList();
        log.debug("parse() | return={} groups", result.size());
        return result;
    }

    /** Mutable per-group running total — discarded into an immutable record only at the end. */
    private static final class Aggregate {
        final String employerNameRaw;
        final int fiscalYear;
        final int fiscalQuarter;
        final String socCode;
        String socTitle;
        int certifiedFilingCount;
        int totalWorkerPositions;
        int secondaryEntityFilingCount;

        Aggregate(String employerNameRaw, int fiscalYear, int fiscalQuarter, String socCode, String socTitle) {
            this.employerNameRaw = employerNameRaw;
            this.fiscalYear = fiscalYear;
            this.fiscalQuarter = fiscalQuarter;
            this.socCode = socCode;
            this.socTitle = socTitle;
        }

        H1bLcaRawAggregate toRecord() {
            return new H1bLcaRawAggregate(employerNameRaw, fiscalYear, fiscalQuarter, socCode,
                    socTitle, certifiedFilingCount, totalWorkerPositions, secondaryEntityFilingCount);
        }
    }

    /** SAX row callback: resolves header names on row 0, folds every later row into the aggregate map. */
    private static final class RowCollector implements XSSFSheetXMLHandler.SheetContentsHandler {

        private final List<String> healthcareNaicsPrefixes;
        private final Predicate<String> employerNameMatcher;
        private final Map<String, Aggregate> aggregates;
        private final int fiscalYear;
        private final int fiscalQuarter;

        private final Map<Integer, String> headerByColumnIndex = new HashMap<>();
        private Map<String, String> currentRow = new HashMap<>();
        private boolean headerRowSeen = false;

        RowCollector(List<String> healthcareNaicsPrefixes, Predicate<String> employerNameMatcher,
                     Map<String, Aggregate> aggregates, int fiscalYear, int fiscalQuarter) {
            this.healthcareNaicsPrefixes = healthcareNaicsPrefixes;
            this.employerNameMatcher = employerNameMatcher;
            this.aggregates = aggregates;
            this.fiscalYear = fiscalYear;
            this.fiscalQuarter = fiscalQuarter;
        }

        @Override
        public void startRow(int rowNum) {
            currentRow = new HashMap<>();
        }

        @Override
        public void endRow(int rowNum) {
            if (!headerRowSeen) {
                headerRowSeen = true;
                return;
            }
            foldRowIntoAggregates(currentRow);
        }

        @Override
        public void cell(String cellReference, String formattedValue, XSSFComment comment) {
            int columnIndex = columnIndexOf(cellReference);
            if (!headerRowSeen) {
                String header = formattedValue == null ? "" : formattedValue.trim().toUpperCase(Locale.ROOT);
                if (TRACKED_COLUMNS.contains(header)) {
                    headerByColumnIndex.put(columnIndex, header);
                }
                return;
            }
            String header = headerByColumnIndex.get(columnIndex);
            if (header != null) {
                currentRow.put(header, formattedValue);
            }
        }

        @Override
        public void headerFooter(String text, boolean isHeader, String tagName) {
            // not used
        }

        private void foldRowIntoAggregates(Map<String, String> row) {
            String caseStatus = row.getOrDefault(COL_CASE_STATUS, "");
            if (!caseStatus.toUpperCase(Locale.ROOT).startsWith("CERTIFIED")) {
                return;
            }

            String employerName = row.get(COL_EMPLOYER_NAME);
            String naicsCode = row.getOrDefault(COL_NAICS_CODE, "");
            if (employerName == null || employerName.isBlank()) {
                return;
            }

            boolean naicsMatch = healthcareNaicsPrefixes.stream().anyMatch(naicsCode::startsWith);
            boolean nameMatch = employerNameMatcher.test(employerName);
            if (!naicsMatch && !nameMatch) {
                return;
            }

            String socCode = row.getOrDefault(COL_SOC_CODE, "UNKNOWN");
            String socTitle = row.get(COL_SOC_TITLE);
            int totalPositions = parseIntSafe(row.get(COL_TOTAL_WORKER_POSITIONS), 1);
            boolean secondaryEntity = "Y".equalsIgnoreCase(trimOrEmpty(row.get(COL_SECONDARY_ENTITY)));

            String key = employerName.trim().toUpperCase(Locale.ROOT) + "|" + socCode;
            Aggregate aggregate = aggregates.computeIfAbsent(key,
                    k -> new Aggregate(employerName.trim(), fiscalYear, fiscalQuarter, socCode, socTitle));
            aggregate.certifiedFilingCount++;
            aggregate.totalWorkerPositions += totalPositions;
            if (secondaryEntity) {
                aggregate.secondaryEntityFilingCount++;
            }
            if (aggregate.socTitle == null && socTitle != null) {
                aggregate.socTitle = socTitle;
            }
        }

        private int columnIndexOf(String cellReference) {
            int index = 0;
            for (char c : cellReference.toCharArray()) {
                if (Character.isLetter(c)) {
                    index = index * 26 + (Character.toUpperCase(c) - 'A' + 1);
                } else {
                    break;
                }
            }
            return index - 1;
        }

        private int parseIntSafe(String value, int fallback) {
            if (value == null || value.isBlank()) {
                return fallback;
            }
            try {
                return (int) Double.parseDouble(value.trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        private String trimOrEmpty(String value) {
            return value == null ? "" : value.trim();
        }
    }
}
