package com.wgblackmon.aihealthcare.infrastructure.config;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.TransactionalEmailPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GoogleOAuthSuccessHandler}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
class GoogleOAuthSuccessHandlerTest {

    private AppUserPort appUserPort;
    private SubscriberPort subscriberPort;
    private PendingVerificationPort pendingVerificationPort;
    private TransactionalEmailPort transactionalEmailPort;
    private GoogleOAuthSuccessHandler handler;

    private HttpServletRequest request;
    private HttpServletResponse response;

    @BeforeEach
    void setUp() {
        appUserPort = mock(AppUserPort.class);
        subscriberPort = mock(SubscriberPort.class);
        pendingVerificationPort = mock(PendingVerificationPort.class);
        transactionalEmailPort = mock(TransactionalEmailPort.class);
        handler = new GoogleOAuthSuccessHandler(appUserPort, subscriberPort,
                pendingVerificationPort, transactionalEmailPort);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();

        when(appUserPort.findByEmail(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void newUser_createsAppUserWithDemoTier() throws Exception {
        Authentication auth = buildGoogleAuth("new@gmail.com", "New User");

        handler.onAuthenticationSuccess(request, response, auth);

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserPort).save(captor.capture());
        AppUser saved = captor.getValue();
        assertThat(saved.email()).isEqualTo("new@gmail.com");
        assertThat(saved.tier()).isEqualTo(SubscriptionTier.DEMO);
        assertThat(saved.enabled()).isTrue();
        assertThat(saved.passwordHash()).isEqualTo(GoogleOAuthSuccessHandler.GOOGLE_PASSWORD_SENTINEL);
        assertThat(saved.role()).isEqualTo("USER");
    }

    @Test
    void newUser_createsSubscriber() throws Exception {
        Authentication auth = buildGoogleAuth("new@gmail.com", "New User");

        handler.onAuthenticationSuccess(request, response, auth);

        verify(subscriberPort).save(any());
    }

    @Test
    void newUser_notifiesAdmin() throws Exception {
        Authentication auth = buildGoogleAuth("new@gmail.com", "New User");

        handler.onAuthenticationSuccess(request, response, auth);

        verify(transactionalEmailPort).notifyAdminNewRegistration("new@gmail.com", "New User", "DEMO (Google)");
    }

    @Test
    void existingEnabledUser_loadsWithoutChanges() throws Exception {
        AppUser existing = new AppUser("existing@gmail.com", "hash", "Existing", "USER", true,
                SubscriptionTier.FREE, null);
        when(appUserPort.findByEmail("existing@gmail.com")).thenReturn(Optional.of(existing));

        Authentication auth = buildGoogleAuth("existing@gmail.com", "Existing");

        handler.onAuthenticationSuccess(request, response, auth);

        verify(appUserPort, never()).save(any());
        verify(subscriberPort, never()).save(any());
    }

    @Test
    void existingDisabledUser_enablesAccountAndDeletesPendingVerification() throws Exception {
        AppUser disabled = new AppUser("pending@gmail.com", "hash", "Pending User", "USER", false,
                SubscriptionTier.DEMO, Instant.now().plus(7, ChronoUnit.DAYS));
        when(appUserPort.findByEmail("pending@gmail.com")).thenReturn(Optional.of(disabled));

        Authentication auth = buildGoogleAuth("pending@gmail.com", "Pending User");

        handler.onAuthenticationSuccess(request, response, auth);

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserPort).save(captor.capture());
        assertThat(captor.getValue().enabled()).isTrue();
        verify(pendingVerificationPort).deleteByEmail("pending@gmail.com");
    }

    private Authentication buildGoogleAuth(String email, String name) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("token")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .subject(email)
                .claim("email", email)
                .claim("name", name)
                .claim("email_verified", true)
                .build();
        OidcUser oidcUser = new DefaultOidcUser(Collections.emptyList(), idToken);
        return new OAuth2AuthenticationToken(oidcUser, Collections.emptyList(), "google");
    }
}
