package com.wgblackmon.aihealthcare.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Public reference page "Who pays when AI runs inside the EHR?" at {@code /who-pays-ai}.
 *
 * Renders a static page that sets out, with a source and a checked date for each item, what
 * public reporting says about who pays the model-usage (token) cost of AI embedded in an EHR,
 * what cost-control terms health system leaders described, and what the sources do not say.
 * Every figure and quotation was read at its source and is recorded in
 * {@code docs/verified-facts.md}, section "Who pays for AI inference".
 *
 * This controller holds no business logic, reads no port and makes no LLM call. Single
 * institutions and secondhand reports are labeled as such on the page.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
@Slf4j
@Controller
@RequestMapping("/who-pays-ai")
public class WhoPaysAiController {

    private static final String PAGE_DESCRIPTION =
            "Who pays the token cost when AI runs inside the EHR? What public reporting shows about "
            + "Epic AI billing, a 12-fold prompt cost gap, and the contract controls health systems use.";

    @GetMapping
    public String page(Model model) {
        log.debug("page()");

        model.addAttribute("activePage", "who-pays-ai");
        model.addAttribute("pageDescription", PAGE_DESCRIPTION);

        log.debug("page() | return=who-pays-ai");
        return "who-pays-ai";
    }
}
