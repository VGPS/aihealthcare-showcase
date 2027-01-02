package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.port.inbound.ManageSavedPostsUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.TrackFrontierClaimsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the real {@link SecurityConfig} sends a visitor back to the page they asked for after
 * signing in, including the query string.
 *
 * <p>The public claims methodology page links each claim type to
 * {@code /dashboard/claims?type=X}, which needs a login. An anonymous visitor must land on the
 * login page first and then, after a successful password login, on that same filtered URL rather
 * than the default {@code /dashboard}. The test drives the real filter chain with one session:
 * anonymous GET, then POST to {@code /login} exactly as the login form does (no extra params).
 * The Google and SAML success handlers delegate to the same saved-request logic and are
 * covered by their own tests.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
@Import({SecurityConfig.class, LoginReturnToRequestedPageTest.TestUsers.class})
@WebMvcTest(ClaimTrackerController.class)
class LoginReturnToRequestedPageTest {

    @TestConfiguration
    static class TestUsers {
        @Bean
        UserDetailsService userDetailsService() {
            return new InMemoryUserDetailsManager(
                    User.withUsername("reader@example.com")
                        .password(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                                .encode("correct-password"))
                        .roles("USER")
                        .build());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private TrackFrontierClaimsUseCase claimsUseCase;

    @MockitoBean
    private ManageSavedPostsUseCase savedPostsUseCase;

    @MockitoBean
    private TierResolver tierResolver;

    @MockitoBean
    private NewsArticleRepository articleRepository;

    /**
     * Spring Security redirects to an absolute URL and appends a bare {@code continue} marker
     * (its default, which stops anonymous requests from creating sessions needlessly). The
     * marker is harmless: the tracker ignores unknown parameters. So check the path and the
     * filter parameter rather than the exact string.
     */
    private void assertReturnedTo(MvcResult login, String expectedQueryStart) {
        java.net.URI target = java.net.URI.create(login.getResponse().getRedirectedUrl());
        assertThat(target.getPath()).isEqualTo("/dashboard/claims");
        assertThat(target.getRawQuery()).startsWith(expectedQueryStart);
    }

    private MockHttpSession anonymousVisitRedirectedToLogin(String pathAndQuery) throws Exception {
        MvcResult first = mockMvc.perform(get(pathAndQuery))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        assertThat(first.getResponse().getRedirectedUrl()).contains("/login");
        return (MockHttpSession) first.getRequest().getSession(false);
    }

    @Test
    void anonymousTypeTileClick_redirectsToLogin_thenBackToFilteredClaimsAfterLogin() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        MockHttpSession session = anonymousVisitRedirectedToLogin("/dashboard/claims?type=CAPABILITY_CLAIM");
        assertThat(session).as("a session must hold the saved request").isNotNull();

        MvcResult login = mockMvc.perform(post("/login")
                        .param("username", "reader@example.com")
                        .param("password", "correct-password")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertReturnedTo(login, "type=CAPABILITY_CLAIM");
    }

    @Test
    void anonymousVisitWithoutSavedRequest_loginStillGoesToDashboard() throws Exception {
        MvcResult login = mockMvc.perform(post("/login")
                        .param("username", "reader@example.com")
                        .param("password", "correct-password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(login.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
    }

    @Test
    void failedLogin_doesNotLoseTheSavedRequest() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        MockHttpSession session = anonymousVisitRedirectedToLogin("/dashboard/claims?type=SAFETY_CLAIM");

        mockMvc.perform(post("/login")
                        .param("username", "reader@example.com")
                        .param("password", "wrong")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        MvcResult retry = mockMvc.perform(post("/login")
                        .param("username", "reader@example.com")
                        .param("password", "correct-password")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertReturnedTo(retry, "type=SAFETY_CLAIM");
    }
}
