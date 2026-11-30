package com.wgblackmon.aihealthcare.infrastructure.config;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.model.Subscriber;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.TransactionalEmailPort;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles successful Google OAuth2 login by provisioning or linking the user.
 *
 * <p>Three cases:
 * <ul>
 *   <li><b>New user</b> — creates {@link AppUser} + {@link Subscriber} with DEMO tier
 *       (7-day trial) and a {@code {GOOGLE}} password sentinel (prevents form login).</li>
 *   <li><b>Existing user, pending email verification</b> — Google has verified the email;
 *       enables the account and cleans up the pending verification record.</li>
 *   <li><b>Returning user</b> — loads the existing account unchanged.</li>
 * </ul>
 *
 * <p>After provisioning, replaces the OAuth2 security context with a
 * {@link UsernamePasswordAuthenticationToken} so downstream {@code hasRole()}
 * checks work normally (consistent with the SAML2 flow).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Slf4j
public class GoogleOAuthSuccessHandler implements AuthenticationSuccessHandler {

    static final String GOOGLE_PASSWORD_SENTINEL = "{GOOGLE}";
    private static final int DEMO_DAYS = 7;

    private final AppUserPort appUserPort;
    private final SubscriberPort subscriberPort;
    private final PendingVerificationPort pendingVerificationPort;
    private final TransactionalEmailPort transactionalEmailPort;
    private final SavedRequestAwareAuthenticationSuccessHandler delegate;

    public GoogleOAuthSuccessHandler(AppUserPort appUserPort,
                                     SubscriberPort subscriberPort,
                                     PendingVerificationPort pendingVerificationPort,
                                     TransactionalEmailPort transactionalEmailPort) {
        log.debug("GoogleOAuthSuccessHandler()");
        this.appUserPort = appUserPort;
        this.subscriberPort = subscriberPort;
        this.pendingVerificationPort = pendingVerificationPort;
        this.transactionalEmailPort = transactionalEmailPort;
        this.delegate = new SavedRequestAwareAuthenticationSuccessHandler();
        this.delegate.setDefaultTargetUrl("/dashboard");
        this.delegate.setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        log.debug("onAuthenticationSuccess() | principal={}", authentication.getName());

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            log.warn("onAuthenticationSuccess() | unexpected principal type: {}",
                     authentication.getPrincipal().getClass().getSimpleName());
            delegate.onAuthenticationSuccess(request, response, authentication);
            return;
        }

        String email = oidcUser.getEmail();
        String displayName = oidcUser.getFullName();
        if (displayName == null || displayName.isBlank()) {
            displayName = email;
        }

        log.debug("onAuthenticationSuccess() | email=[REDACTED], displayName={}", displayName);

        AppUser user = provisionOrLink(email, displayName);

        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(
                email, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
        SecurityContextHolder.getContext().setAuthentication(token);

        log.debug("onAuthenticationSuccess() | session established, role={}", user.role());
        delegate.onAuthenticationSuccess(request, response, token);
    }

    private AppUser provisionOrLink(String email, String displayName) {
        log.debug("provisionOrLink() | email=[REDACTED]");

        Optional<AppUser> existing = appUserPort.findByEmail(email);

        if (existing.isPresent()) {
            AppUser current = existing.get();
            if (!current.enabled()) {
                // Google verified the email — enable the account and clear the pending verification
                AppUser enabled = new AppUser(current.email(), current.passwordHash(),
                        current.displayName(), current.role(), true,
                        current.tier(), current.demoExpiresAt());
                appUserPort.save(enabled);
                pendingVerificationPort.deleteByEmail(email);
                log.info("provisionOrLink() | Google verified pending account: [REDACTED]");
                log.debug("provisionOrLink() | return=existing(enabled)");
                return enabled;
            }
            log.debug("provisionOrLink() | return=existing");
            return current;
        }

        // New user — create DEMO account (Google email is already verified)
        Instant demoExpiry = Instant.now().plus(DEMO_DAYS, ChronoUnit.DAYS);
        AppUser newUser = new AppUser(email, GOOGLE_PASSWORD_SENTINEL, displayName,
                "USER", true, SubscriptionTier.DEMO, demoExpiry);
        appUserPort.save(newUser);

        Subscriber subscriber = new Subscriber(email, displayName, true, Instant.now(),
                SubscriptionTier.DEMO, UUID.randomUUID().toString(), null, null);
        subscriberPort.save(subscriber);

        transactionalEmailPort.notifyAdminNewRegistration(email, displayName, "DEMO (Google)");

        log.info("provisionOrLink() | created new Google OAuth user: [REDACTED]");
        log.debug("provisionOrLink() | return=new");
        return newUser;
    }
}
