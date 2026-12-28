package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.model.FdaPathway;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Pure filtering, sorting and paging logic for the public FDA AI Device Tracker (FDA-1).
 *
 * <p>Holds no state and talks to no port: the caller passes in the full device list. Filters
 * are optional (null or blank means "no filter") and combine with AND. This class does NOT
 * decide what a device means; it only narrows and orders the FDA's own list.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public final class FdaAiDeviceQueryService {

    /** Sort order: newest decision first. */
    public static final String SORT_NEWEST = "newest";
    /** Sort order: oldest decision first. */
    public static final String SORT_OLDEST = "oldest";
    /** Sort order: company name A-Z. */
    public static final String SORT_COMPANY = "company";

    /** Sort order: review panel A-Z, then newest decision first within a panel; no panel last. */
    public static final String SORT_PANEL = "panel";

    private FdaAiDeviceQueryService() { }

    /** One page of results plus the total number of matches. */
    public record Page(List<FdaAiDevice> items, int page, int totalPages, int totalMatches) { }

    /**
     * Filters and sorts devices.
     *
     * @param pathway enum name such as {@code DE_NOVO}; unknown values match nothing
     * @param year    four-digit decision year, e.g. {@code "2025"}; non-numeric matches nothing
     * @param company case-insensitive substring of the company name
     */
    public static List<FdaAiDevice> filter(List<FdaAiDevice> all, String panel, String pathway,
                                           String year, String company, String sort) {
        String panelF = blankToNull(panel);
        String pathwayF = blankToNull(pathway);
        String yearF = blankToNull(year);
        String companyF = blankToNull(company);
        String needle = companyF == null ? null : companyF.toLowerCase(Locale.ROOT);

        return all.stream()
                .filter(d -> panelF == null || panelF.equalsIgnoreCase(d.panel()))
                .filter(d -> pathwayF == null || d.pathway().name().equalsIgnoreCase(pathwayF))
                .filter(d -> yearF == null || (d.decisionDate() != null
                        && String.valueOf(d.decisionDate().getYear()).equals(yearF)))
                .filter(d -> needle == null || (d.companyName() != null
                        && d.companyName().toLowerCase(Locale.ROOT).contains(needle)))
                .sorted(comparator(sort))
                .collect(Collectors.toList());
    }

    /** Returns the requested 1-based page, clamped into range; pageSize below 1 becomes 1. */
    public static Page paginate(List<FdaAiDevice> sorted, int page, int pageSize) {
        int size = Math.max(1, pageSize);
        int totalPages = Math.max(1, (sorted.size() + size - 1) / size);
        int p = Math.min(Math.max(1, page), totalPages);
        int from = Math.min((p - 1) * size, sorted.size());
        int to = Math.min(from + size, sorted.size());
        return new Page(List.copyOf(sorted.subList(from, to)), p, totalPages, sorted.size());
    }

    /** Distinct non-blank panels, alphabetical. */
    public static List<String> panels(List<FdaAiDevice> all) {
        return all.stream().map(FdaAiDevice::panel).filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toCollection(TreeSet::new)).stream().toList();
    }

    /** Distinct decision years, newest first. */
    public static List<Integer> years(List<FdaAiDevice> all) {
        return all.stream().map(FdaAiDevice::decisionDate).filter(d -> d != null)
                .map(LocalDate::getYear)
                .collect(Collectors.toCollection(TreeSet::new)).descendingSet().stream().toList();
    }

    /** Device count per pathway, in enum order, omitting pathways with no devices. */
    public static Map<FdaPathway, Long> countByPathway(List<FdaAiDevice> all) {
        Map<FdaPathway, Long> counts = new TreeMap<>();
        for (FdaAiDevice d : all) {
            counts.merge(d.pathway(), 1L, Long::sum);
        }
        return counts;
    }

    private static Comparator<FdaAiDevice> comparator(String sort) {
        Comparator<FdaAiDevice> byNumber = Comparator.comparing(FdaAiDevice::submissionNumber);
        if (SORT_COMPANY.equals(sort)) {
            return Comparator.comparing((FdaAiDevice d) ->
                    d.companyName() == null ? "" : d.companyName().toLowerCase(Locale.ROOT))
                    .thenComparing(byNumber);
        }
        if (SORT_PANEL.equals(sort)) {
            return Comparator.comparing(FdaAiDevice::panel,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(FdaAiDevice::decisionDate,
                            Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
                    .thenComparing(byNumber);
        }
        Comparator<LocalDate> order = SORT_OLDEST.equals(sort)
                ? Comparator.naturalOrder() : Comparator.reverseOrder();
        return Comparator.comparing(FdaAiDevice::decisionDate, Comparator.nullsLast(order))
                .thenComparing(byNumber);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
