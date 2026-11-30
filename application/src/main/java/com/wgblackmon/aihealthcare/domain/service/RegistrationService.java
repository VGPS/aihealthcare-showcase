package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.exception.DuplicateUserException;
import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.model.Subscriber;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.inbound.RegisterUserUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PasswordHashingPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.TransactionalEmailPort;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Domain service that handles self-registration of new DEMO users.
 *
 * <p>Creates both an {@link AppUser} record (disabled until email is verified)
 * and a {@link Subscriber} record for newsletter delivery. A
 * {@link PendingVerification} token is emailed to the registrant; clicking
 * the link enables the account. If the verification email cannot be delivered
 * (e.g. SES sandbox mode) the account is immediately enabled as a fallback so
 * legitimate users are never permanently blocked.
 *
 * <p>This class carries no Spring annotations; it is wired as a {@code @Bean} in
 * {@link com.wgblackmon.aihealthcare.infrastructure.config.AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 2.0
 * @since   2026-07-20
 * @updated 2026-11-30
 */
public class RegistrationService implements RegisterUserUseCase {

    private static final DomainLogger log = new DomainLogger(RegistrationService.class);

    private static final int DEMO_DURATION_DAYS = 7;

    private final AppUserPort appUserPort;
    private final SubscriberPort subscriberPort;
    private final PasswordHashingPort passwordHashingPort;
    private final TransactionalEmailPort transactionalEmailPort;
    private final PendingVerificationPort pendingVerificationPort;
    private final String baseUrl;

    public RegistrationService(AppUserPort appUserPort,
                               SubscriberPort subscriberPort,
                               PasswordHashingPort passwordHashingPort,
                               TransactionalEmailPort transactionalEmailPort,
                               PendingVerificationPort pendingVerificationPort,
                               String baseUrl) {
        log.debug("RegistrationService() | baseUrl={}", baseUrl);
        this.appUserPort = appUserPort;
        this.subscriberPort = subscriberPort;
        this.passwordHashingPort = passwordHashingPort;
        this.transactionalEmailPort = transactionalEmailPort;
        this.pendingVerificationPort = pendingVerificationPort;
        this.baseUrl = baseUrl;
    }

    @Override
    public AppUser register(String email, String displayName, String rawPassword) {
        log.debug("register() | email={}, displayName={}", email, displayName);

        if (appUserPort.findByEmail(email).isPresent()) {
            log.warn("register() | duplicate app user: {}", LogSanitizer.maskEmail(email));
            throw new DuplicateUserException(email);
        }
        if (subscriberPort.findByEmail(email).isPresent()) {
            log.warn("register() | duplicate subscriber: {}", LogSanitizer.maskEmail(email));
            throw new DuplicateUserException(email);
        }

        String passwordHash = passwordHashingPort.hash(rawPassword);
        Instant demoExpiresAt = Instant.now().plus(DEMO_DURATION_DAYS, ChronoUnit.DAYS);

        // Start disabled; enabled only after email verification (or fallback below)
        AppUser appUser = new AppUser(
                email, passwordHash, displayName, "USER", false,
                SubscriptionTier.DEMO, demoExpiresAt);
        appUserPort.save(appUser);

        Subscriber subscriber = new Subscriber(
                email, displayName, true, Instant.now(), SubscriptionTier.DEMO,
                UUID.randomUUID().toString(), null, null);
        subscriberPort.save(subscriber);

        // Store verification token and attempt to email it
        String token = UUID.randomUUID().toString();
        pendingVerificationPort.save(new PendingVerification(email, token, Instant.now()));

        String verificationUrl = baseUrl + "/verify?token=" + token;
        boolean emailSent = transactionalEmailPort.sendVerificationEmail(email, displayName, verificationUrl);

        if (!emailSent) {
            // Fallback: enable account immediately when email delivery fails (e.g. SES sandbox)
            log.warn("register() | verification email failed — enabling account immediately as fallback for {}",
                     LogSanitizer.maskEmail(email));
            AppUser enabled = new AppUser(email, passwordHash, displayName, "USER", true,
                                          SubscriptionTier.DEMO, demoExpiresAt);
            appUserPort.save(enabled);
            pendingVerificationPort.deleteByEmail(email);
            appUser = enabled;
        }

        transactionalEmailPort.notifyAdminNewRegistration(email, displayName, "DEMO");

        log.debug("register() | return={}", appUser.email());
        return appUser;
    }
}
