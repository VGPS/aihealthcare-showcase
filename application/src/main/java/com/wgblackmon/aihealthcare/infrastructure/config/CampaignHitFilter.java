package com.wgblackmon.aihealthcare.infrastructure.config;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import com.wgblackmon.aihealthcare.domain.port.outbound.CampaignHitPort;
import com.wgblackmon.aihealthcare.domain.service.CampaignHitFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * Servlet filter that records page views arriving through UTM-tagged links.
 *
 * <p>Only {@code GET} requests whose query string contains {@code utm_source} are examined, so the
 * cost for ordinary traffic is one string check. The hit is recorded after the page is served and
 * only when the response status is below 400. {@link CampaignHitFactory} decides what counts
 * (valid tag, browser-like user agent, a page path). A global cap limits how many rows can be
 * written per minute so a flood of fake tagged requests cannot bloat the table. A failure to
 * record is logged and never affects the response. No IP address or user agent is stored.
 *
 * <p>Registered via {@code FilterRegistrationBean} in {@link AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
public class CampaignHitFilter extends OncePerRequestFilter {

    private static final String LIMIT_KEY = "campaign-hit";

    private final CampaignHitPort port;
    private final RateLimiter rateLimiter;

    public CampaignHitFilter(CampaignHitPort port, RateLimiter rateLimiter) {
        log.debug("CampaignHitFilter() | port={}", port.getClass().getSimpleName());
        this.port        = port;
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        log.debug("doFilterInternal() | uri={}", request.getRequestURI());

        filterChain.doFilter(request, response);

        if (response.getStatus() < 400) {
            record(request);
        }
        log.debug("doFilterInternal() | return=void");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String query = request.getQueryString();
        boolean skip = !"GET".equals(request.getMethod()) || query == null || !query.contains("utm_source");
        log.debug("shouldNotFilter() | skip={}", skip);
        return skip;
    }

    private void record(HttpServletRequest request) {
        try {
            Optional<CampaignHit> hit = CampaignHitFactory.fromRequest(
                    request.getRequestURI(), request.getQueryString(),
                    request.getHeader("User-Agent"), Instant.now());
            if (hit.isPresent() && rateLimiter.tryAcquire(LIMIT_KEY).allowed()) {
                port.save(hit.get());
            }
        } catch (RuntimeException e) {
            log.warn("record() | could not record campaign hit: {}", e.toString());
        }
    }
}
