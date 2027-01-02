package com.wgblackmon.aihealthcare.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Public, evergreen "If AI was involved in your care" page at {@code /patient-guide}.
 *
 * Renders a static reference page with three parts: questions a patient can ask, the state
 * laws that apply to AI in insurer decisions and AI chatbots, and the official channels for
 * reporting a problem. Every law and channel on the page was read at its primary source and is
 * recorded with a checked date in {@code docs/verified-facts.md}; the page links to the live
 * registries instead of copying their counts.
 *
 * This controller holds no business logic, reads no port and makes no LLM call. The page is a
 * reference to public records, not legal or medical advice, and says so in its own text.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
@Slf4j
@Controller
@RequestMapping("/patient-guide")
public class PatientGuideController {

    private static final String PAGE_DESCRIPTION =
            "If AI was involved in your care: questions to ask, what state laws on AI in insurance "
            + "decisions and AI chatbots say, and where to report a problem. Sourced to official pages.";

    @GetMapping
    public String guide(Model model) {
        log.debug("guide()");

        model.addAttribute("activePage", "patient-guide");
        model.addAttribute("pageDescription", PAGE_DESCRIPTION);

        log.debug("guide() | return=patient-guide");
        return "patient-guide";
    }
}
