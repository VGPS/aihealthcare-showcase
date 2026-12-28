package com.wgblackmon.aihealthcare.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Subscriber page at {@code /feeds} that lists the three registry Atom feeds (RSS-1).
 *
 * Login is required by SecurityConfig; FREE, FREE_PENDING and anonymous users are sent to
 * the pricing page, matching the other Subscriber-level pages. Holds no data of its own.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Controller
public class FeedsPageController {

    /** One feed row on the page. */
    public record FeedLink(String title, String description, String feedPath, String pagePath) {
    }

    private static final List<FeedLink> FEEDS = List.of(
            new FeedLink("AI Healthcare Liability Registry",
                    "Lawsuits, FDA actions and other public records naming an AI system in healthcare harm.",
                    "/feed/liability.xml", "/liability"),
            new FeedLink("Payer AI Litigation Registry",
                    "Lawsuits against health insurers and prior-authorization vendors over algorithmic coverage decisions.",
                    "/feed/payer-litigation.xml", "/payer-litigation"),
            new FeedLink("Workforce Displacement Tracker",
                    "Reported layoffs, offshoring and AI-automation job cuts in healthcare.",
                    "/feed/workforce-displacement.xml", "/workforce-displacement"));

    @GetMapping("/feeds")
    public String feeds(Model model) {
        log.debug("feeds()");
        String tier = (String) model.getAttribute("footerTier");
        boolean fullAccess = tier != null && !"FREE".equals(tier) && !"FREE_PENDING".equals(tier)
                && !"ANONYMOUS".equals(tier);
        if (!fullAccess) {
            log.debug("feeds() | return=redirect:/pricing (subscriber feature)");
            return "redirect:/pricing";
        }
        model.addAttribute("feeds", FEEDS);
        log.debug("feeds() | return=feeds");
        return "feeds";
    }
}
