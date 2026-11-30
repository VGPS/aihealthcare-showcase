package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/**
 * Handles the email-verification link that is sent on registration.
 *
 * <p>{@code GET /verify?token=...} looks up the {@link PendingVerification}
 * record, enables the matching {@link AppUser}, deletes the pending record,
 * and redirects to {@code /login?verified=true}. An unknown or already-used
 * token redirects to {@code /login?verifyFailed=true}.
 *
 * <p>This endpoint is publicly accessible (no login required) and is listed
 * in {@code SecurityConfig}'s {@code permitAll} block.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Slf4j
@Controller
public class EmailVerificationController {

    private final PendingVerificationPort pendingVerificationPort;
    private final AppUserPort appUserPort;

    public EmailVerificationController(PendingVerificationPort pendingVerificationPort,
                                       AppUserPort appUserPort) {
        log.debug("EmailVerificationController() | pendingVerificationPort={}, appUserPort={}",
                  pendingVerificationPort.getClass().getSimpleName(),
                  appUserPort.getClass().getSimpleName());
        this.pendingVerificationPort = pendingVerificationPort;
        this.appUserPort = appUserPort;
    }

    /**
     * Verifies the token from the emailed link and enables the account.
     */
    @GetMapping("/verify")
    public String verify(@RequestParam(required = false) String token) {
        log.debug("verify() | token=[REDACTED]");

        if (token == null || token.isBlank()) {
            log.warn("verify() | missing token");
            log.debug("verify() | return=redirect:/login?verifyFailed=true");
            return "redirect:/login?verifyFailed=true";
        }

        Optional<PendingVerification> pvOpt = pendingVerificationPort.findByToken(token);
        if (pvOpt.isEmpty()) {
            log.warn("verify() | token not found or already used");
            log.debug("verify() | return=redirect:/login?verifyFailed=true");
            return "redirect:/login?verifyFailed=true";
        }

        PendingVerification pv = pvOpt.get();
        Optional<AppUser> userOpt = appUserPort.findByEmail(pv.email());
        if (userOpt.isEmpty()) {
            log.warn("verify() | no user found for email in pending verification");
            pendingVerificationPort.deleteByEmail(pv.email());
            log.debug("verify() | return=redirect:/login?verifyFailed=true");
            return "redirect:/login?verifyFailed=true";
        }

        AppUser user = userOpt.get();
        AppUser enabled = new AppUser(user.email(), user.passwordHash(), user.displayName(),
                                      user.role(), true, user.tier(), user.demoExpiresAt());
        appUserPort.save(enabled);
        pendingVerificationPort.deleteByEmail(pv.email());

        log.info("verify() | account verified and enabled: {}", pv.email());
        log.debug("verify() | return=redirect:/login?verified=true");
        return "redirect:/login?verified=true";
    }
}
