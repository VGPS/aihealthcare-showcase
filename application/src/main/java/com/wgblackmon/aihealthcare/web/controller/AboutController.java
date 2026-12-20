package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.IngestionAnalytics;
import com.wgblackmon.aihealthcare.domain.port.inbound.GetAnalyticsUseCase;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Thymeleaf controller for the public About page at {@code GET /about}.
 *
 * <p>Renders a portfolio/showcase page describing the platform's architecture,
 * capabilities, and the engineering behind it. Publicly accessible (no auth
 * required) to serve as a professional showcase for potential employers and
 * subscribers.
 *
 * <p>Surfaces the earliest tracked article date and total article count (via
 * {@link GetAnalyticsUseCase}) as a "curating since" credibility signal — pure
 * SQL-backed numbers, not a marketing claim with nothing behind it.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-07
 * @updated 2026-12-19
 */
@Slf4j
@Controller
public class AboutController {

    private static final DateTimeFormatter CURATOR_SINCE_FMT =
            DateTimeFormatter.ofPattern("MMMM yyyy").withZone(ZoneId.of("UTC"));

    private final GetAnalyticsUseCase getAnalyticsUseCase;

    public AboutController(GetAnalyticsUseCase getAnalyticsUseCase) {
        log.debug("AboutController() | getAnalyticsUseCase={}", getAnalyticsUseCase);
        this.getAnalyticsUseCase = getAnalyticsUseCase;
    }

    @GetMapping("/about")
    public String about(Model model) {
        log.debug("about() | rendering about page");
        model.addAttribute("pageDescription",
                "About AI Healthcare Intelligence — platform architecture, capabilities, and the engineering behind AI-powered healthcare market analysis.");

        IngestionAnalytics analytics = getAnalyticsUseCase.getIngestionAnalytics();
        if (analytics.earliestArticleDate() != null) {
            model.addAttribute("curatorSinceLabel", CURATOR_SINCE_FMT.format(analytics.earliestArticleDate()));
        }
        model.addAttribute("totalArticlesTracked", analytics.totalArticles());

        log.debug("about() | return=about");
        return "about";
    }
}
