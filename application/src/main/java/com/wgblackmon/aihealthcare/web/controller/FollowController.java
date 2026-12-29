package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.FollowRequestResult;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.inbound.BrowseCompaniesUseCase;
import com.wgblackmon.aihealthcare.domain.service.FollowService;
import com.wgblackmon.aihealthcare.domain.service.FormTimeTrap;
import com.wgblackmon.aihealthcare.infrastructure.config.RateLimiter;
import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Public endpoints for following a company by email (FOLLOW-1), no login required.
 *
 * <p>{@code POST /follow} takes an email and a directory slug, applies a per-IP rate limit and a
 * hidden honeypot field, then asks {@link FollowService} to send a confirmation email. The visitor
 * is redirected back to the company page with a neutral message that is identical whether or not
 * the address was already followed. {@code GET /follow/confirm} and {@code GET /follow/unsubscribe}
 * handle the emailed links. Business rules live in the service; this class only maps HTTP.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Slf4j
@Controller
public class FollowController {

    static final int REQUESTS_PER_MINUTE_PER_IP = 5;

    private final FollowService followService;
    private final BrowseCompaniesUseCase browseCompaniesUseCase;
    private final FormTimeTrap formTimeTrap;
    private final boolean enabled;
    static final int EVICT_EVERY_N_REQUESTS = 100;

    private final RateLimiter rateLimiter = new RateLimiter(REQUESTS_PER_MINUTE_PER_IP);
    private final AtomicInteger requestCount = new AtomicInteger();

    public FollowController(FollowService followService,
                            BrowseCompaniesUseCase browseCompaniesUseCase,
                            FormTimeTrap formTimeTrap,
                            @Value("${aihealthcare.follow.enabled:false}") boolean enabled) {
        log.debug("FollowController() | followService={}, browseCompaniesUseCase={}, enabled={}",
                followService.getClass().getSimpleName(), browseCompaniesUseCase.getClass().getSimpleName(), enabled);
        this.followService = followService;
        this.browseCompaniesUseCase = browseCompaniesUseCase;
        this.formTimeTrap = formTimeTrap;
        this.enabled = enabled;
    }

    /**
     * Starts a follow and redirects back to the company page with a status message. Answers 404
     * while the feature is switched off ({@code aihealthcare.follow.enabled=false}, the default).
     */
    @PostMapping("/follow")
    public String follow(@RequestParam String email,
                         @RequestParam String slug,
                         @RequestParam(required = false) String website,
                         @RequestParam(required = false) String formToken,
                         HttpServletRequest request,
                         RedirectAttributes redirectAttributes) {
        // The slug is not logged yet: it is visitor input and could carry line breaks into the log.
        log.debug("follow() | honeypotFilled={}", website != null && !website.isBlank());
        if (!enabled) {
            log.debug("follow() | return=404 (feature switched off)");
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        Optional<HealthcareAiCompany> company = browseCompaniesUseCase.getCompany(slug);
        if (company.isEmpty()) {
            log.debug("follow() | return=redirect:/directory (unknown slug)");
            return "redirect:/directory";
        }
        // From here on the slug is a real directory slug, so it is safe to log and to redirect to.
        String target = "redirect:/directory/" + slug;

        if (website != null && !website.isBlank()) {
            // Bot filled the hidden field: pretend success, send nothing.
            redirectAttributes.addFlashAttribute("followMessage", sentMessage());
            log.debug("follow() | return={} (honeypot)", target);
            return target;
        }

        FormTimeTrap.Result trap = formTimeTrap.check(formToken, Instant.now());
        if (trap != FormTimeTrap.Result.VALID) {
            String message = trap == FormTimeTrap.Result.TOO_FAST
                    ? "That was quick. Please wait a moment and try again."
                    : "This form has expired. Please reload the page and try again.";
            redirectAttributes.addFlashAttribute("followError", message);
            log.debug("follow() | return={} (time trap: {})", target, trap);
            return target;
        }

        if (requestCount.incrementAndGet() % EVICT_EVERY_N_REQUESTS == 0) {
            rateLimiter.evictStaleEntries(); // nothing else evicts, so the per-IP map would only grow
        }
        if (!rateLimiter.tryAcquire(request.getRemoteAddr()).allowed()) {
            redirectAttributes.addFlashAttribute("followError", "Too many requests. Please try again in a minute.");
            log.debug("follow() | return={} (rate limited)", target);
            return target;
        }

        FollowRequestResult result;
        try {
            result = followService.requestFollow(email, slug, company.get().name());
        } catch (RuntimeException ex) {
            // E.g. two simultaneous submits for the same address hit the unique constraint. The first
            // one already sent its email and the second sent nothing, so just show a retry message.
            log.warn("follow() | request failed: {}", ex.getClass().getSimpleName());
            redirectAttributes.addFlashAttribute("followError", "Something went wrong. Please try again.");
            return target;
        }
        switch (result) {
            case CONFIRMATION_SENT, ALREADY_ACTIVE ->
                    redirectAttributes.addFlashAttribute("followMessage", sentMessage());
            case INVALID_EMAIL ->
                    redirectAttributes.addFlashAttribute("followError", "Please enter a valid email address.");
            case LIMIT_REACHED, SEND_FAILED ->
                    redirectAttributes.addFlashAttribute("followError",
                            "We could not send the confirmation email right now. Please try again later.");
        }

        log.debug("follow() | return={} (result={})", target, result);
        return target;
    }

    /**
     * Shows the page behind the emailed confirm link. It changes nothing: mail scanners and link
     * previewers open links automatically, and must not be able to confirm a follow for someone who
     * never asked. The person confirms by pressing the button, which posts to {@link #confirm}.
     */
    @GetMapping("/follow/confirm")
    public String confirmPage(@RequestParam(required = false) String token, Model model,
                              HttpServletResponse response) {
        log.debug("confirmPage() | token=[REDACTED]");
        protectTokenPage(response);
        Optional<FollowSubscription> follow = followService.peekConfirmable(token);
        if (follow.isPresent() && follow.get().status() == FollowStatus.ACTIVE) {
            return showFollowing(model, follow.get());
        }
        if (follow.isPresent()) {
            model.addAttribute("success", true);
            model.addAttribute("heading", "Follow " + follow.get().companyName() + "?");
            model.addAttribute("message", "Press the button to confirm you asked for email updates about "
                    + follow.get().companyName() + ". If this was not you, close this page and nothing happens.");
            model.addAttribute("confirmToken", token);
        } else {
            return showInvalidConfirmLink(model);
        }
        log.debug("confirmPage() | return=follow-result (button)");
        return "follow-result";
    }

    /** Confirms a follow when the person presses the button on the confirm page. */
    @PostMapping("/follow/confirm")
    public String confirm(@RequestParam(required = false) String token, Model model,
                          HttpServletResponse response) {
        log.debug("confirm() | token=[REDACTED]");
        protectTokenPage(response);
        Optional<FollowSubscription> follow = followService.confirm(token);
        if (follow.isPresent()) {
            return showFollowing(model, follow.get());
        }
        return showInvalidConfirmLink(model);
    }

    private String showFollowing(Model model, FollowSubscription follow) {
        model.addAttribute("success", true);
        model.addAttribute("heading", "You're following " + follow.companyName());
        model.addAttribute("message", "We'll email you when new articles about "
                + follow.companyName() + " appear. Every email has an unsubscribe link.");
        model.addAttribute("slug", follow.companySlug());
        log.debug("showFollowing() | return=follow-result");
        return "follow-result";
    }

    private String showInvalidConfirmLink(Model model) {
        model.addAttribute("success", false);
        model.addAttribute("heading", "This link is not valid");
        model.addAttribute("message", "The confirmation link is invalid or has expired. "
                + "You can ask to follow the company again from its page.");
        log.debug("showInvalidConfirmLink() | return=follow-result");
        return "follow-result";
    }

    /** Keeps secret link tokens out of Referer headers, caches and search-engine indexes. */
    private void protectTokenPage(HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
    }

    /**
     * Unsubscribes from the link in an alert email. Stays a one-click GET on purpose: an accidental
     * unsubscribe by a mail scanner fails safe (fewer emails, never more) and can be undone by following again.
     */
    @GetMapping("/follow/unsubscribe")
    public String unsubscribe(@RequestParam(required = false) String token, Model model,
                              HttpServletResponse response) {
        log.debug("unsubscribe() | token=[REDACTED]");
        protectTokenPage(response);
        Optional<FollowSubscription> follow = followService.unsubscribe(token);
        if (follow.isPresent()) {
            model.addAttribute("success", true);
            model.addAttribute("heading", "You've unsubscribed");
            model.addAttribute("message", "You will no longer get emails about "
                    + follow.get().companyName() + ".");
        } else {
            model.addAttribute("success", false);
            model.addAttribute("heading", "This link is not valid");
            model.addAttribute("message", "The unsubscribe link is invalid or has already been used.");
        }
        log.debug("unsubscribe() | return=follow-result");
        return "follow-result";
    }

    private String sentMessage() {
        return "Check your inbox. If the address is valid, you'll get an email to confirm.";
    }
}
