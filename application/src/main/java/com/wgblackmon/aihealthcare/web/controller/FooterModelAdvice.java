package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.PlatformStats;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.inbound.PlatformStatsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Global model attribute provider for the shared footer fragment.
 *
 * <p>Injects {@code footerTier} into every Thymeleaf model so the footer
 * can render tier-aware content (upgrade CTA vs manage subscription) without
 * each controller needing to set the attribute individually.
 *
 * <p>Also injects {@code platformStats} — the live "# companies / # saved
 * articles / # data sources" row shown at the bottom of the footer. The
 * snapshot is cached for {@link #STATS_CACHE_TTL} since this advice runs on
 * every single page view across the site; recomputing three live counts
 * (two DB counts plus a config scan) on every request would be wasteful for
 * a number that only needs to be roughly current.
 *
 * <p>Uses {@link ObjectProvider} for the {@link AppUserPort} and
 * {@link PlatformStatsUseCase} dependencies so this advice loads gracefully
 * in {@code @WebMvcTest} slices where those beans are not available.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-05
 * @updated 2026-12-06
 */
@Slf4j
@ControllerAdvice
public class FooterModelAdvice {

    private static final Duration STATS_CACHE_TTL = Duration.ofMinutes(5);
    private static final PlatformStats EMPTY_STATS = new PlatformStats(0, 0, 0);

    private final AppUserPort appUserPort;
    private final PlatformStatsUseCase platformStatsUseCase;

    private volatile PlatformStats cachedStats = EMPTY_STATS;
    private volatile Instant cachedAt = Instant.EPOCH;

    public FooterModelAdvice(ObjectProvider<AppUserPort> appUserPortProvider,
                              ObjectProvider<PlatformStatsUseCase> platformStatsUseCaseProvider) {
        this.appUserPort = appUserPortProvider.getIfAvailable();
        this.platformStatsUseCase = platformStatsUseCaseProvider.getIfAvailable();
        log.debug("FooterModelAdvice() | appUserPort={}, platformStatsUseCase={}",
                appUserPort != null ? appUserPort.getClass().getSimpleName() : "null",
                platformStatsUseCase != null ? platformStatsUseCase.getClass().getSimpleName() : "null");
    }

    @ModelAttribute("platformStats")
    public PlatformStats platformStats() {
        log.debug("platformStats() |");

        if (platformStatsUseCase == null) {
            log.debug("platformStats() | return=EMPTY_STATS (no PlatformStatsUseCase bean)");
            return EMPTY_STATS;
        }

        Instant now = Instant.now();
        if (Duration.between(cachedAt, now).compareTo(STATS_CACHE_TTL) >= 0) {
            cachedStats = platformStatsUseCase.currentStats();
            cachedAt = now;
        }

        log.debug("platformStats() | return={}", cachedStats);
        return cachedStats;
    }

    @ModelAttribute("footerTier")
    public String footerTier(Principal principal) {
        log.debug("footerTier() | principal={}", principal != null ? principal.getName() : "anonymous");

        if (principal == null || appUserPort == null) {
            log.debug("footerTier() | return=ANONYMOUS");
            return "ANONYMOUS";
        }

        Optional<AppUser> userOpt = appUserPort.findByEmail(principal.getName());
        SubscriptionTier tier = userOpt.map(AppUser::tier).orElse(SubscriptionTier.FREE);
        if (tier == null) {
            tier = SubscriptionTier.FREE;
        }

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))
                && tier.ordinal() < SubscriptionTier.ENTERPRISE.ordinal()) {
            tier = SubscriptionTier.ENTERPRISE;
        }

        String result = tier.name();
        log.debug("footerTier() | return={}", result);
        return result;
    }
}
