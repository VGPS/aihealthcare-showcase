package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import com.wgblackmon.aihealthcare.domain.port.outbound.VendorPageChangePort;
import com.wgblackmon.aihealthcare.domain.service.ChangeLineAligner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Public read-only view of the Vendor Page Change History (VC-1).
 *
 * <p>Lists the most recent dated changes detected on monitored vendor pages, newest first, with
 * an optional {@code vendor} filter. No authentication required, same posture as the other public
 * registries. Contains no business logic beyond filtering.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Slf4j
@Controller
@RequestMapping("/vendor-changes")
public class VendorPageChangePublicController {

    /** Most recent changes loaded for the page. */
    static final int MAX_CHANGES = 300;

    private static final String PAGE_DESCRIPTION =
            "A dated record of what AI vendors added to and removed from their own public pages, "
            + "captured line by line so a reader can see what was said and when it changed.";

    private static final DateTimeFormatter SEEN_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /** A change plus its display-ready detection time (Instants are formatted here, not in the template). */
    public record ChangeRow(VendorPageChange change, String seenAt, String previousSeenAt,
                            ChangeLineAligner.Aligned lines) {}

    private final VendorPageChangePort port;
    private final String baseUrl;

    public VendorPageChangePublicController(VendorPageChangePort port,
                                            @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("VendorPageChangePublicController() | port={}", port.getClass().getSimpleName());
        this.port    = port;
        this.baseUrl = baseUrl;
    }

    @GetMapping
    public String history(@RequestParam(required = false) String vendor, Model model) {
        log.debug("history() | vendor={}", vendor);

        List<VendorPageChange> all = port.findRecent(MAX_CHANGES);

        List<VendorPageChange> filtered = all.stream()
                .filter(c -> vendor == null || vendor.isBlank() || vendor.equals(c.vendorName()))
                .collect(Collectors.toList());

        TreeSet<String> vendors = new TreeSet<>();
        for (VendorPageChange c : all) {
            if (c.vendorName() != null && !c.vendorName().isBlank()) {
                vendors.add(c.vendorName());
            }
        }

        List<ChangeRow> rows = filtered.stream()
                .map(c -> new ChangeRow(c, SEEN_FMT.format(c.detectedAt()),
                        c.previousSeenAt() == null ? null : SEEN_FMT.format(c.previousSeenAt()),
                        ChangeLineAligner.align(c.removedLines(), c.addedLines())))
                .collect(Collectors.toList());

        model.addAttribute("changes",        rows);
        model.addAttribute("totalCount",     all.size());
        model.addAttribute("vendors",        vendors);
        model.addAttribute("activeVendor",   vendor);
        model.addAttribute("baseUrl",        baseUrl);
        model.addAttribute("canonicalUrl",   baseUrl + "/vendor-changes");
        model.addAttribute("pageDescription", PAGE_DESCRIPTION);

        log.debug("history() | return=vendor-changes-public, displayed={} of {}", filtered.size(), all.size());
        return "vendor-changes-public";
    }
}
