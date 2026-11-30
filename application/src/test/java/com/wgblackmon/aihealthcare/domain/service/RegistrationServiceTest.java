package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.exception.DuplicateUserException;
import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.model.Subscriber;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PasswordHashingPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.TransactionalEmailPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link RegistrationService}.
 *
 * @author  Bill Blackmon
 * @version 2.0
 * @since   2026-07-20
 * @updated 2026-11-30
 */
class RegistrationServiceTest {

    private AppUserPort appUserPort;
    private SubscriberPort subscriberPort;
    private PasswordHashingPort passwordHashingPort;
    private TransactionalEmailPort transactionalEmailPort;
    private PendingVerificationPort pendingVerificationPort;
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        appUserPort = mock(AppUserPort.class);
        subscriberPort = mock(SubscriberPort.class);
        passwordHashingPort = mock(PasswordHashingPort.class);
        transactionalEmailPort = mock(TransactionalEmailPort.class);
        pendingVerificationPort = mock(PendingVerificationPort.class);
        service = new RegistrationService(appUserPort, subscriberPort, passwordHashingPort,
                transactionalEmailPort, pendingVerificationPort, "https://app.bigskylabs.ai");

        when(appUserPort.findByEmail(anyString())).thenReturn(Optional.empty());
        when(subscriberPort.findByEmail(anyString())).thenReturn(Optional.empty());
        when(passwordHashingPort.hash(anyString())).thenReturn("$2b$10$hashedPassword");
        // Default: verification email succeeds
        when(transactionalEmailPort.sendVerificationEmail(anyString(), anyString(), anyString())).thenReturn(true);
    }

    @Test
    void register_happyPath_accountStartsDisabled() {
        // Email sent successfully → account stays disabled until verified
        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        service.register("new@gmail.com", "New User", "password123");

        verify(appUserPort).save(captor.capture());
        assertThat(captor.getValue().enabled()).isFalse();
    }

    @Test
    void register_happyPath_fallback_enablesAccountWhenEmailFails() {
        when(transactionalEmailPort.sendVerificationEmail(anyString(), anyString(), anyString())).thenReturn(false);

        AppUser result = service.register("new@gmail.com", "New User", "password123");

        assertThat(result.enabled()).isTrue();
    }

    @Test
    void register_happyPath_savesVerificationToken() {
        service.register("new@gmail.com", "New User", "password123");

        ArgumentCaptor<PendingVerification> captor = ArgumentCaptor.forClass(PendingVerification.class);
        verify(pendingVerificationPort).save(captor.capture());
        assertThat(captor.getValue().email()).isEqualTo("new@gmail.com");
        assertThat(captor.getValue().token()).isNotBlank();
    }

    @Test
    void register_happyPath_sendsVerificationEmailWithTokenUrl() {
        service.register("new@gmail.com", "New User", "password123");

        verify(transactionalEmailPort).sendVerificationEmail(
                eq("new@gmail.com"), eq("New User"),
                contains("https://app.bigskylabs.ai/verify?token="));
    }

    @Test
    void register_happyPath_createsAppUserWithDemoTier() {
        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        service.register("new@gmail.com", "New User", "password123");

        verify(appUserPort).save(captor.capture());
        AppUser saved = captor.getValue();
        assertThat(saved.email()).isEqualTo("new@gmail.com");
        assertThat(saved.displayName()).isEqualTo("New User");
        assertThat(saved.tier()).isEqualTo(SubscriptionTier.DEMO);
        assertThat(saved.demoExpiresAt()).isNotNull();
        assertThat(saved.role()).isEqualTo("USER");
    }

    @Test
    void register_happyPath_createsSubscriberWithDemoTier() {
        service.register("new@gmail.com", "New User", "password123");

        ArgumentCaptor<Subscriber> captor = ArgumentCaptor.forClass(Subscriber.class);
        verify(subscriberPort).save(captor.capture());
        Subscriber sub = captor.getValue();

        assertThat(sub.email()).isEqualTo("new@gmail.com");
        assertThat(sub.name()).isEqualTo("New User");
        assertThat(sub.active()).isTrue();
        assertThat(sub.tier()).isEqualTo(SubscriptionTier.DEMO);
    }

    @Test
    void register_happyPath_hashesPassword() {
        service.register("new@gmail.com", "New User", "password123");

        verify(passwordHashingPort).hash("password123");

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserPort).save(captor.capture());
        assertThat(captor.getValue().passwordHash()).isEqualTo("$2b$10$hashedPassword");
    }

    @Test
    void register_happyPath_setsDemoExpiration() {
        service.register("new@gmail.com", "New User", "password123");

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserPort).save(captor.capture());
        assertThat(captor.getValue().demoExpiresAt()).isNotNull();
        long daysUntilExpiry = java.time.Duration.between(
                java.time.Instant.now(), captor.getValue().demoExpiresAt()).toDays();
        assertThat(daysUntilExpiry).isBetween(6L, 7L);
    }

    @Test
    void register_happyPath_notifiesAdminOfNewRegistration() {
        service.register("new@gmail.com", "New User", "password123");

        verify(transactionalEmailPort).notifyAdminNewRegistration("new@gmail.com", "New User", "DEMO");
    }

    @Test
    void register_duplicateAppUser_throwsDuplicateUserException() {
        AppUser existing = new AppUser("existing@gmail.com", "hash", "Existing", "USER", true, null, null);
        when(appUserPort.findByEmail("existing@gmail.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.register("existing@gmail.com", "New User", "password123"))
                .isInstanceOf(DuplicateUserException.class);

        verify(appUserPort, never()).save(any());
    }

    @Test
    void register_duplicateSubscriber_throwsDuplicateUserException() {
        Subscriber existing = new Subscriber("existing@gmail.com", "Existing", true,
                java.time.Instant.now(), SubscriptionTier.FREE, null, null, null);
        when(subscriberPort.findByEmail("existing@gmail.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.register("existing@gmail.com", "New User", "password123"))
                .isInstanceOf(DuplicateUserException.class);

        verify(appUserPort, never()).save(any());
    }
}
