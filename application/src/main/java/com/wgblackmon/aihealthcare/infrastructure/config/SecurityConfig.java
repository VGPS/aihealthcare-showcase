package com.wgblackmon.aihealthcare.infrastructure.config;

import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * Spring Security configuration for session-based form login with role-based
 * access control.
 *
 * <p>Protects all Thymeleaf UI pages behind authentication. REST API
 * endpoints ({@code /api/**}) require either session auth or a valid
 * {@code X-API-Key} header (except the Stripe webhook). Monitoring
 * triggers ({@code /monitoring/**} and {@code /api/v1/monitoring/**})
 * require {@code ADMIN} role.
 *
 * <p>Admin-only pages ({@code /admin/**}, {@code /newsletter/runs/**}) require
 * the {@code ADMIN} role. All other authenticated pages are accessible to any
 * logged-in user.
 *
 * <p>CSRF protection is enabled for browser-originated requests (the login form,
 * Thymeleaf pages) but disabled for machine-to-machine paths where no browser
 * session exists ({@code /api/**}, {@code /monitoring/**}, {@code /stripe/**}).
 *
 * @author  Bill Blackmon
 * @version 1.9
 * @since   2026-05-28
 * @updated 2026-12-21 — ADMIN-gated 3 previously-unrestricted pipeline-trigger
 *          endpoints (claims/detect, deals/detect, sentiment/analyze)
 */
@Slf4j
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final ApiKeyPort apiKeyPort;
    private final RelyingPartyRegistrationRepository ssoRegistrationRepo;
    private final SsoAuthenticationSuccessHandler ssoSuccessHandler;
    private final GoogleOAuthSuccessHandler googleOAuthSuccessHandler;

    public SecurityConfig(ApiKeyPort apiKeyPort,
                          ObjectProvider<RelyingPartyRegistrationRepository> ssoRepoProvider,
                          ObjectProvider<SsoAuthenticationSuccessHandler> ssoHandlerProvider,
                          ObjectProvider<GoogleOAuthSuccessHandler> googleHandlerProvider) {
        log.debug("SecurityConfig() | apiKeyPort={}", apiKeyPort.getClass().getSimpleName());
        this.apiKeyPort = apiKeyPort;
        this.ssoRegistrationRepo = ssoRepoProvider.getIfAvailable();
        this.ssoSuccessHandler = ssoHandlerProvider.getIfAvailable();
        this.googleOAuthSuccessHandler = googleHandlerProvider.getIfAvailable();
        log.debug("SecurityConfig() | ssoEnabled={}, googleOAuthEnabled={}",
                  ssoRegistrationRepo != null && ssoSuccessHandler != null,
                  googleOAuthSuccessHandler != null);
    }

    /**
     * Defines the HTTP security filter chain.
     *
     * <p>Registers the {@link ApiKeyAuthenticationFilter} before Spring's
     * username/password filter so that {@code X-API-Key} header authentication
     * is attempted first on {@code /api/**} paths.
     *
     * @param http The {@link HttpSecurity} builder provided by Spring Security.
     * @return The built {@link SecurityFilterChain}.
     * @throws Exception if configuration fails.
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        log.debug("filterChain() | configuring security filter chain");

        http
            .addFilterBefore(new ApiKeyAuthenticationFilter(apiKeyPort),
                             UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/login", "/register", "/verify", "/choose-path", "/unsubscribe", "/unsubscribe/downgrade",
                                 "/forgot-password", "/reset-password",
                                 "/css/**", "/js/**", "/webjars/**", "/videos/**",
                                 "/pricing", "/about", "/tour", "/press", "/press/og.png", "/error", "/privacy",
                                 "/directory", "/directory/**", "/follow", "/follow/**").permitAll()
                .requestMatchers("/d/**").permitAll()
                .requestMatchers("/saml2/**", "/login/saml2/**").permitAll()
                .requestMatchers("/api/v1/stripe/webhook").permitAll()
                .requestMatchers("/api/v1/feedback/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/companies/count").permitAll()
                .requestMatchers("/api/v1/monitoring/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/sso/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/subscribers").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/subscribers/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/documents/**").hasRole("ADMIN")
                // Expensive/admin-only pipeline triggers (fixed 2026-12-21 — these were
                // previously reachable by any authenticated user under the generic
                // /api/** -> authenticated() fallback below, letting a non-admin force
                // repeated, costly LLM classification/analysis runs)
                .requestMatchers(HttpMethod.POST, "/api/v1/claims/detect").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/deals/detect").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/sentiment/analyze").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                .requestMatchers("/monitoring/**").hasRole("ADMIN")
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers("/developer").permitAll()
                .requestMatchers("/robots.txt", "/sitemap.xml",
                        "/sitemap-pages.xml", "/sitemap-wiki.xml", "/sitemap-directory.xml",
                        "/sitemap-legislation.xml", "/sitemap-trends.xml", "/sitemap-insights.xml",
                        "/google4197b7811cdace1b.html").permitAll()
                // Plain AntPathRequestMatcher (not MVC-introspection-based requestMatchers(String)) so any
                // *.txt request reaches SeoController#indexNowKeyFile(), which 404s on a key mismatch itself.
                .requestMatchers(new AntPathRequestMatcher("/*.txt")).permitAll()
                .requestMatchers("/images/**", "/insights/**").permitAll()
                .requestMatchers("/dashboard/weekly-roundup").permitAll()
                .requestMatchers("/wiki", "/wiki/**").permitAll()
                .requestMatchers("/legislation", "/legislation/**").permitAll()
                .requestMatchers("/liability", "/liability/**").permitAll()
                .requestMatchers("/payer-litigation", "/payer-litigation/**").permitAll()
                // Registry feeds: the controller does its own check (session with full access, or a feed token),
                // because feed readers cannot sign in. Unauthenticated callers get 401, not a login redirect.
                .requestMatchers("/feed/*.xml").permitAll()
                .requestMatchers("/workforce-displacement", "/workforce-displacement/**").permitAll()
                .requestMatchers("/safety-commitments", "/safety-commitments/**").permitAll()
                .requestMatchers("/vendor-changes", "/vendor-changes/**").permitAll()
                .requestMatchers("/trends", "/trends/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/research/ai-search").permitAll()
                .requestMatchers("/stripe/**").permitAll()
                .requestMatchers("/claims/methodology").permitAll()
                .requestMatchers("/patient-guide").permitAll()
                .requestMatchers("/who-pays-ai").permitAll()
                .requestMatchers("/mcp/**").permitAll()
                .requestMatchers("/dashboard/claims").authenticated()
                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                .requestMatchers("/newsletter/runs/**").hasRole("ADMIN")
                .requestMatchers("/enterprise/**").authenticated()
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/dashboard", false)
                .permitAll()
            );

        if (ssoRegistrationRepo != null && ssoSuccessHandler != null) {
            http.saml2Login(saml2 -> saml2
                .relyingPartyRegistrationRepository(ssoRegistrationRepo)
                .successHandler(ssoSuccessHandler)
                .loginPage("/login")
            );
        }

        if (googleOAuthSuccessHandler != null) {
            http.oauth2Login(oauth2 -> oauth2
                .loginPage("/login")
                .successHandler(googleOAuthSuccessHandler)
            );
        }

        http
            .logout(logout -> logout
                .logoutRequestMatcher(new AntPathRequestMatcher("/logout", "GET"))
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            )
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/access-denied")
            )
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/api/**", "/monitoring/**", "/admin/pipelines/**",
                                        "/stripe/**", "/swagger-ui/**", "/v3/api-docs/**",
                                        "/d/**", "/login/saml2/**", "/mcp/**")
            );

        SecurityFilterChain result = http.build();
        log.debug("filterChain() | return={}", result.getClass().getSimpleName());
        return result;
    }

    /**
     * Provides the BCrypt password encoder used for hashing and verifying
     * user passwords.
     *
     * @return A {@link BCryptPasswordEncoder} instance.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        log.debug("passwordEncoder() | creating BCryptPasswordEncoder");
        PasswordEncoder result = new BCryptPasswordEncoder();
        log.debug("passwordEncoder() | return={}", result.getClass().getSimpleName());
        return result;
    }
}
