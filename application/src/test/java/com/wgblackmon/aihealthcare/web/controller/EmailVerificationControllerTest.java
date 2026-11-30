package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests for {@link EmailVerificationController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Import(SecurityConfig.class)
@WebMvcTest(EmailVerificationController.class)
class EmailVerificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PendingVerificationPort pendingVerificationPort;

    @MockitoBean
    private AppUserPort appUserPort;

    @MockitoBean
    private com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort apiKeyPort;

    @Test
    void verify_missingToken_redirectsToVerifyFailed() throws Exception {
        mockMvc.perform(get("/verify"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?verifyFailed=true"));

        verify(pendingVerificationPort, never()).findByToken(any());
    }

    @Test
    void verify_unknownToken_redirectsToVerifyFailed() throws Exception {
        when(pendingVerificationPort.findByToken("bad-token")).thenReturn(Optional.empty());

        mockMvc.perform(get("/verify").param("token", "bad-token"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?verifyFailed=true"));

        verify(appUserPort, never()).findByEmail(any());
    }

    @Test
    void verify_validToken_userNotFound_redirectsToVerifyFailed() throws Exception {
        PendingVerification pv = new PendingVerification("orphan@gmail.com", "tok1", Instant.now());
        when(pendingVerificationPort.findByToken("tok1")).thenReturn(Optional.of(pv));
        when(appUserPort.findByEmail("orphan@gmail.com")).thenReturn(Optional.empty());

        mockMvc.perform(get("/verify").param("token", "tok1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?verifyFailed=true"));

        verify(pendingVerificationPort).deleteByEmail("orphan@gmail.com");
        verify(appUserPort, never()).save(any());
    }

    @Test
    void verify_validToken_enablesAccountAndRedirectsToVerified() throws Exception {
        PendingVerification pv = new PendingVerification("user@gmail.com", "tok2", Instant.now());
        AppUser disabled = new AppUser("user@gmail.com", "hash", "Test User",
                "USER", false, SubscriptionTier.DEMO,
                Instant.now().plus(7, ChronoUnit.DAYS));

        when(pendingVerificationPort.findByToken("tok2")).thenReturn(Optional.of(pv));
        when(appUserPort.findByEmail("user@gmail.com")).thenReturn(Optional.of(disabled));

        mockMvc.perform(get("/verify").param("token", "tok2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?verified=true"));

        verify(appUserPort).save(any(AppUser.class));
        verify(pendingVerificationPort).deleteByEmail("user@gmail.com");
    }
}
