package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.port.outbound.FeedTokenPort;
import com.wgblackmon.aihealthcare.domain.service.FeedTokenService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import jakarta.servlet.http.HttpServletResponse;

import java.security.Principal;
import java.util.List;

/**
 * Subscriber page at {@code /feeds} that lists the three registry Atom feeds (RSS-1) and lets the
 * user create or revoke a personal feed link for feed readers.
 *
 * Login is required by SecurityConfig; FREE, FREE_PENDING and anonymous users are sent to the
 * pricing page. A new token is shown once, on the response to the create request (never stored in
 * plain text and never put in a redirect or session); the page is marked no-store.
 *
 * @author  Bill Blackmon
 * @version 1.1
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

    private final FeedTokenPort feedTokenPort;
    private final String baseUrl;

    public FeedsPageController(FeedTokenPort feedTokenPort, @Value("${aihealthcare.base-url}") String baseUrl) {
        this.feedTokenPort = feedTokenPort;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @GetMapping("/feeds")
    public String feeds(Model model, Principal principal, HttpServletResponse response) {
        log.debug("feeds() | principal={}", principal != null ? principal.getName() : "null");
        if (!fullAccess(model)) {
            log.debug("feeds() | return=redirect:/pricing (subscriber feature)");
            return "redirect:/pricing";
        }
        return render(model, principal, response, null);
    }

    @PostMapping("/feeds/token")
    public String createToken(Model model, Principal principal, HttpServletResponse response) {
        log.debug("createToken() | principal={}", principal != null ? principal.getName() : "null");
        if (!fullAccess(model)) {
            log.debug("createToken() | return=redirect:/pricing (subscriber feature)");
            return "redirect:/pricing";
        }
        String token = FeedTokenService.newToken();
        feedTokenPort.replace(principal.getName(), FeedTokenService.hash(token));
        log.info("createToken() | feed token created for {}", principal.getName());
        return render(model, principal, response, token);
    }

    @PostMapping("/feeds/token/revoke")
    public String revokeToken(Model model, Principal principal) {
        log.debug("revokeToken() | principal={}", principal != null ? principal.getName() : "null");
        if (principal != null) {
            feedTokenPort.revoke(principal.getName());
            log.info("revokeToken() | feed token revoked for {}", principal.getName());
        }
        log.debug("revokeToken() | return=redirect:/feeds");
        return "redirect:/feeds";
    }

    private String render(Model model, Principal principal, HttpServletResponse response, String newToken) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("feeds", FEEDS);
        model.addAttribute("hasToken", newToken != null || feedTokenPort.exists(principal.getName()));
        model.addAttribute("newToken", newToken);
        model.addAttribute("baseUrl", baseUrl);
        log.debug("render() | return=feeds, newToken={}", newToken != null);
        return "feeds";
    }

    private static boolean fullAccess(Model model) {
        String tier = (String) model.getAttribute("footerTier");
        return tier != null && !"FREE".equals(tier) && !"FREE_PENDING".equals(tier) && !"ANONYMOUS".equals(tier);
    }
}
