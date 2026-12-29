package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.FollowRequestResult;
import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.inbound.BrowseCompaniesUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.service.FollowService;
import com.wgblackmon.aihealthcare.domain.service.FormTimeTrap;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc tests for {@link FollowController}: public access, CSRF, honeypot, rate limit and the
 * confirm/unsubscribe links.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Import(SecurityConfig.class)
@WebMvcTest(value = FollowController.class, properties = "aihealthcare.follow.enabled=true")
class FollowControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private FollowService followService;
    @MockitoBean private BrowseCompaniesUseCase browseCompaniesUseCase;
    @MockitoBean private ApiKeyPort apiKeyPort;
    @MockitoBean private FormTimeTrap formTimeTrap;

    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    private HealthcareAiCompany company;

    /** Gives a request its own client IP so the shared per-IP rate limiter never leaks between tests. */
    private static RequestPostProcessor ip(String addr) {
        return request -> {
            request.setRemoteAddr(addr);
            return request;
        };
    }

    private static RequestPostProcessor freshIp() {
        return ip("10.1." + (NEXT_IP.get() / 250) + "." + (NEXT_IP.getAndIncrement() % 250));
    }

    @BeforeEach
    void setUp() {
        company = mock(HealthcareAiCompany.class);
        when(company.name()).thenReturn("Acme AI");
        when(browseCompaniesUseCase.getCompany("acme")).thenReturn(Optional.of(company));
        when(formTimeTrap.check(any(), any())).thenReturn(FormTimeTrap.Result.VALID);
    }

    private FollowSubscription active() {
        return new FollowSubscription("f1", "a@b.com", "acme", "Acme AI", FollowStatus.ACTIVE,
                "c", "u", Instant.now(), Instant.now(), null);
    }

    @Test
    void follow_withoutCsrf_isForbidden() throws Exception {
        mockMvc.perform(post("/follow").param("email", "a@b.com").param("slug", "acme"))
                .andExpect(status().isForbidden());
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void follow_anonymousWithCsrf_requestsFollowAndRedirectsWithNeutralMessage() throws Exception {
        when(followService.requestFollow("a@b.com", "acme", "Acme AI"))
                .thenReturn(FollowRequestResult.CONFIRMATION_SENT);

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/directory/acme"))
                .andExpect(flash().attributeExists("followMessage"));
    }

    @Test
    void follow_alreadyActive_showsSameMessageAsNewFollow() throws Exception {
        when(followService.requestFollow(any(), any(), any())).thenReturn(FollowRequestResult.ALREADY_ACTIVE);

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme"))
                .andExpect(flash().attributeExists("followMessage"))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    void follow_invalidEmail_flashesError() throws Exception {
        when(followService.requestFollow(any(), any(), any())).thenReturn(FollowRequestResult.INVALID_EMAIL);

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "bad").param("slug", "acme"))
                .andExpect(redirectedUrl("/directory/acme"))
                .andExpect(flash().attributeExists("followError"));
    }

    @Test
    void follow_unknownSlug_redirectsToDirectoryWithoutCallingService() throws Exception {
        when(browseCompaniesUseCase.getCompany("ghost")).thenReturn(Optional.empty());

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "ghost"))
                .andExpect(redirectedUrl("/directory"));
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void follow_honeypotFilled_pretendsSuccessAndSendsNothing() throws Exception {
        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme")
                        .param("website", "http://spam.example"))
                .andExpect(redirectedUrl("/directory/acme"))
                .andExpect(flash().attributeExists("followMessage"));
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void follow_sixthRequestInAMinuteFromSameIp_isRateLimited() throws Exception {
        when(followService.requestFollow(any(), any(), any())).thenReturn(FollowRequestResult.CONFIRMATION_SENT);

        for (int i = 0; i < FollowController.REQUESTS_PER_MINUTE_PER_IP; i++) {
            mockMvc.perform(post("/follow").with(csrf()).with(ip("10.9.9.9")).param("email", "a@b.com").param("slug", "acme"))
                    .andExpect(flash().attributeExists("followMessage"));
        }
        mockMvc.perform(post("/follow").with(csrf()).with(ip("10.9.9.9")).param("email", "a@b.com").param("slug", "acme"))
                .andExpect(flash().attributeExists("followError"));
    }

    @Test
    void confirmLink_pendingToken_showsButtonAndConfirmsNothing() throws Exception {
        FollowSubscription pending = new FollowSubscription("f1", "a@b.com", "acme", "Acme AI",
                FollowStatus.PENDING, "tok", "u", Instant.now(), null, null);
        when(followService.peekConfirmable("tok")).thenReturn(Optional.of(pending));

        mockMvc.perform(get("/follow/confirm").param("token", "tok"))
                .andExpect(status().isOk())
                .andExpect(view().name("follow-result"))
                .andExpect(model().attribute("confirmToken", "tok"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("action=\"/follow/confirm\""),
                        org.hamcrest.Matchers.containsString("name=\"token\" value=\"tok\""),
                        org.hamcrest.Matchers.containsString("name=\"_csrf\""))));
        // A scanner or link previewer opening the link must not confirm anything.
        verify(followService, never()).confirm(any());
    }

    @Test
    void confirmLink_alreadyActive_showsFollowingWithoutButton() throws Exception {
        when(followService.peekConfirmable("tok")).thenReturn(Optional.of(active()));

        mockMvc.perform(get("/follow/confirm").param("token", "tok"))
                .andExpect(model().attribute("success", true))
                .andExpect(model().attribute("slug", "acme"))
                .andExpect(model().attributeDoesNotExist("confirmToken"));
    }

    @Test
    void confirmLink_invalidToken_rendersFailurePage() throws Exception {
        when(followService.peekConfirmable("bad")).thenReturn(Optional.empty());

        mockMvc.perform(get("/follow/confirm").param("token", "bad"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("success", false));
    }

    @Test
    void confirmButton_validToken_confirmsAndShowsFollowing() throws Exception {
        when(followService.confirm("tok")).thenReturn(Optional.of(active()));

        mockMvc.perform(post("/follow/confirm").with(csrf()).param("token", "tok"))
                .andExpect(status().isOk())
                .andExpect(view().name("follow-result"))
                .andExpect(model().attribute("success", true))
                .andExpect(model().attribute("slug", "acme"));
    }

    @Test
    void confirmButton_withoutCsrf_isForbiddenAndConfirmsNothing() throws Exception {
        mockMvc.perform(post("/follow/confirm").param("token", "tok"))
                .andExpect(status().isForbidden());
        verify(followService, never()).confirm(any());
    }

    @Test
    void confirmButton_invalidToken_rendersFailurePage() throws Exception {
        when(followService.confirm("bad")).thenReturn(Optional.empty());

        mockMvc.perform(post("/follow/confirm").with(csrf()).param("token", "bad"))
                .andExpect(model().attribute("success", false));
    }

    @Test
    void follow_submittedTooFast_flashesErrorAndSendsNothing() throws Exception {
        when(formTimeTrap.check(any(), any())).thenReturn(FormTimeTrap.Result.TOO_FAST);

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme")
                        .param("formToken", "t"))
                .andExpect(redirectedUrl("/directory/acme"))
                .andExpect(flash().attribute("followError", "That was quick. Please wait a moment and try again."));
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void follow_expiredOrForgedToken_flashesReloadMessageAndSendsNothing() throws Exception {
        when(formTimeTrap.check(any(), any())).thenReturn(FormTimeTrap.Result.EXPIRED, FormTimeTrap.Result.INVALID);

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme"))
                    .andExpect(flash().attribute("followError",
                            "This form has expired. Please reload the page and try again."));
        }
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void follow_slugWithLineBreak_isUnknownAndRedirectsToDirectory() throws Exception {
        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com")
                        .param("slug", "acme\nFAKE LOG LINE"))
                .andExpect(redirectedUrl("/directory"));
        verify(followService, never()).requestFollow(any(), any(), any());
    }

    @Test
    void confirmLink_tokenPage_isMarkedNoindex() throws Exception {
        when(followService.peekConfirmable("tok")).thenReturn(Optional.empty());

        mockMvc.perform(get("/follow/confirm").param("token", "tok"))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }

    @Test
    void follow_serviceThrows_showsRetryMessageInsteadOfAnErrorPage() throws Exception {
        when(followService.requestFollow(any(), any(), any())).thenThrow(new RuntimeException("unique violation"));

        mockMvc.perform(post("/follow").with(csrf()).with(freshIp()).param("email", "a@b.com").param("slug", "acme"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/directory/acme"))
                .andExpect(flash().attributeExists("followError"));
    }

    @Test
    void unsubscribe_validToken_rendersSuccessPage() throws Exception {
        when(followService.unsubscribe("tok")).thenReturn(Optional.of(active()));

        mockMvc.perform(get("/follow/unsubscribe").param("token", "tok"))
                .andExpect(status().isOk())
                .andExpect(view().name("follow-result"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(model().attribute("success", true));
    }

    @Test
    void unsubscribe_invalidToken_rendersFailurePage() throws Exception {
        when(followService.unsubscribe(eq("bad"))).thenReturn(Optional.empty());

        mockMvc.perform(get("/follow/unsubscribe").param("token", "bad"))
                .andExpect(model().attribute("success", false));
    }
}
