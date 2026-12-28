package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.model.FdaPathway;
import com.wgblackmon.aihealthcare.domain.port.outbound.Fda510kDetailPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import com.wgblackmon.aihealthcare.domain.service.CompanyAliasResolver;
import com.wgblackmon.aihealthcare.domain.service.FdaAiDeviceQueryService;
import com.wgblackmon.aihealthcare.domain.service.SlugUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * Public, read-only FDA AI Device Tracker (FDA-1): lists the FDA's own AI-enabled device list
 * with panel, pathway, year and company filters, and a detail page per submission number.
 *
 * <p>No login required. Shows only what the FDA list states; it makes no safety or performance
 * claim. A company links to its {@code /directory} page only when the name matches a validated
 * directory company, resolved at request time (nothing is stored on the device row).
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Controller
@RequestMapping("/fda-ai")
public class FdaAiDevicePublicController {

    static final int PAGE_SIZE = 50;
    private static final String PAGE_DESCRIPTION =
            "A searchable copy of the FDA's list of AI-enabled medical devices: submission number, "
          + "company, review panel and decision date, with a link to each FDA record.";

    private final FdaAiDevicePort devicePort;
    private final Fda510kDetailPort detailPort;
    private final HealthcareAiCompanyPort companyPort;
    private final String baseUrl;

    public FdaAiDevicePublicController(FdaAiDevicePort devicePort, Fda510kDetailPort detailPort,
                                       HealthcareAiCompanyPort companyPort,
                                       @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("FdaAiDevicePublicController() | devicePort={}", devicePort.getClass().getSimpleName());
        this.devicePort = devicePort;
        this.detailPort = detailPort;
        this.companyPort = companyPort;
        this.baseUrl = baseUrl;
    }

    /** Subscriber-level feature: FREE, FREE_PENDING and anonymous users are sent to the pricing page. */
    private static boolean hasFullAccess(Model model) {
        String tier = (String) model.getAttribute("footerTier");
        return tier != null && !"FREE".equals(tier) && !"FREE_PENDING".equals(tier) && !"ANONYMOUS".equals(tier);
    }

    @GetMapping
    public String list(@RequestParam(required = false) String panel,
                       @RequestParam(required = false) String pathway,
                       @RequestParam(required = false) String year,
                       @RequestParam(required = false) String company,
                       @RequestParam(required = false, defaultValue = "newest") String sort,
                       @RequestParam(required = false, defaultValue = "1") int page,
                       Model model) {
        log.debug("list() | panel={}, pathway={}, year={}, company={}, sort={}, page={}",
                  panel, pathway, year, company, sort, page);
        if (!hasFullAccess(model)) {
            log.debug("list() | return=redirect:/pricing (subscriber feature)");
            return "redirect:/pricing";
        }

        List<FdaAiDevice> all = devicePort.findAll();
        List<FdaAiDevice> matches = FdaAiDeviceQueryService.filter(all, panel, pathway, year, company, sort);
        FdaAiDeviceQueryService.Page result = FdaAiDeviceQueryService.paginate(matches, page, PAGE_SIZE);

        model.addAttribute("devices", result.items());
        model.addAttribute("pageNumber", result.page());
        model.addAttribute("totalPages", result.totalPages());
        model.addAttribute("totalMatches", result.totalMatches());
        model.addAttribute("totalCount", all.size());
        model.addAttribute("panels", FdaAiDeviceQueryService.panels(all));
        model.addAttribute("years", FdaAiDeviceQueryService.years(all));
        model.addAttribute("pathways", List.of(FdaPathway.PREMARKET_510K, FdaPathway.DE_NOVO, FdaPathway.PMA));
        model.addAttribute("pathwayCounts", FdaAiDeviceQueryService.countByPathway(all));
        model.addAttribute("activePanel", blankToNull(panel));
        model.addAttribute("activePathway", blankToNull(pathway));
        model.addAttribute("activeYear", blankToNull(year));
        model.addAttribute("activeCompany", blankToNull(company));
        model.addAttribute("sort", sort);
        model.addAttribute("baseUrl", baseUrl);
        model.addAttribute("canonicalUrl", baseUrl + "/fda-ai");
        model.addAttribute("pageDescription", PAGE_DESCRIPTION);

        log.debug("list() | return=fda-ai-devices, matches={} of {}", matches.size(), all.size());
        return "fda-ai-devices";
    }

    @GetMapping("/{submissionNumber}")
    public String detail(@PathVariable String submissionNumber, Model model) {
        log.debug("detail() | submissionNumber={}", submissionNumber);
        if (!hasFullAccess(model)) {
            log.debug("detail() | return=redirect:/pricing (subscriber feature)");
            return "redirect:/pricing";
        }

        FdaAiDevice device = devicePort.findBySubmissionNumber(submissionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Device not found"));

        model.addAttribute("device", device);
        model.addAttribute("lastSeen",
                java.time.LocalDate.ofInstant(device.lastSeenOnFdaList(), java.time.ZoneOffset.UTC).toString());
        model.addAttribute("fdaRecordUrl", fdaRecordUrl(device));
        model.addAttribute("detail510k", detailPort.findByKNumber(device.submissionNumber()).orElse(null));
        model.addAttribute("directorySlug", directorySlug(device.companyName()).orElse(null));
        model.addAttribute("baseUrl", baseUrl);
        model.addAttribute("canonicalUrl", baseUrl + "/fda-ai/" + device.submissionNumber());
        model.addAttribute("pageDescription", "FDA AI-enabled device list entry " + device.submissionNumber()
                + (device.companyName() == null ? "" : " from " + device.companyName()) + ".");

        log.debug("detail() | return=fda-ai-device-detail, device={}", device.submissionNumber());
        return "fda-ai-device-detail";
    }

    /** FDA's public database page for this submission, or null when the pathway is unknown. */
    static String fdaRecordUrl(FdaAiDevice d) {
        String n = d.submissionNumber();
        return switch (d.pathway()) {
            case PREMARKET_510K -> "https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpmn/pmn.cfm?ID=" + n;
            case DE_NOVO -> "https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpmn/denovo.cfm?ID=" + n;
            case PMA -> "https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpma/pma.cfm?ID=" + n;
            case UNKNOWN -> null;
        };
    }

    private Optional<String> directorySlug(String companyName) {
        if (companyName == null || companyName.isBlank()) {
            return Optional.empty();
        }
        String slug = SlugUtils.toSlug(CompanyAliasResolver.resolveAlias(companyName));
        return companyPort.findBySlug(slug)
                .filter(c -> c.validated())
                .map(c -> slug);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
