package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FollowAlertArticle;
import com.wgblackmon.aihealthcare.domain.model.FollowRequestResult;
import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowEmailPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowPort;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Domain service for "follow a company by email" (FOLLOW-1): double opt-in, unsubscribe and the
 * daily alert run. No login or paid tier is involved.
 *
 * <p>Abuse controls live here, not in the web layer: addresses are validated, a pending follow is
 * not re-mailed within an hour, a stale confirmation link expires after 48 hours, and a global
 * cap limits how many confirmation emails can be triggered per 24 hours. Nothing is ever sent to
 * an address that has not confirmed.
 *
 * <p>Alerts reuse the corpus title-match already used by Sentiment and Framework Analysis
 * ({@link ArticleIngestionPort#fetchArticlesByCompanyNameMention}). A follower's first alert
 * looks back 30 days so the confirmation pays off immediately; later alerts cover only articles
 * published since the previous alert. An alert is skipped when nothing new exists. No LLM is used.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public class FollowService {

    private static final DomainLogger log = new DomainLogger(FollowService.class);

    /**
     * A follow gets at most one confirmation email per window. Because the window equals the 24h
     * counting window of the caps below, "rows requested in the last 24h" is exactly "emails sent".
     */
    static final Duration RESEND_WINDOW = Duration.ofHours(24);
    static final Duration CONFIRM_EXPIRY = Duration.ofHours(48);
    /** Never-confirmed follows are deleted after this long so strangers' addresses are not kept. */
    static final Duration STALE_PENDING_RETENTION = Duration.ofDays(7);
    /** Confirmation emails one address may trigger per 24h across all companies. */
    static final int MAX_CONFIRMATIONS_PER_EMAIL_PER_DAY = 5;
    static final Duration FIRST_ALERT_LOOKBACK = Duration.ofDays(30);
    static final int MAX_ARTICLES_PER_ALERT = 5;
    /** URL fragment the competitor page monitor adds to every page-change snapshot row. */
    static final String SNAPSHOT_URL_MARKER = "#snapshot-";
    /**
     * Names shorter than this never produce alerts: a two- or three-letter name matches too many
     * unrelated titles. The follow box is hidden for such companies (see {@link #canAlert}).
     */
    static final int MIN_NAME_LENGTH_FOR_ALERTS = 4;
    /** How far back the "recent coverage" count on the follow box looks. */
    static final Duration COVERAGE_WINDOW = Duration.ofDays(30);
    private static final Duration COVERAGE_CACHE_TTL = Duration.ofHours(1);
    private static final int COVERAGE_CACHE_MAX_ENTRIES = 2000;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");

    private final FollowPort followPort;
    private final FollowEmailPort followEmailPort;
    private final ArticleIngestionPort articleIngestionPort;
    private final int maxConfirmationsPerDay;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, CachedCount> coverageCache = new ConcurrentHashMap<>();

    private record CachedCount(int count, Instant expiresAt) { }

    public FollowService(FollowPort followPort,
                         FollowEmailPort followEmailPort,
                         ArticleIngestionPort articleIngestionPort,
                         int maxConfirmationsPerDay) {
        log.debug("FollowService() | maxConfirmationsPerDay={}", maxConfirmationsPerDay);
        this.followPort = followPort;
        this.followEmailPort = followEmailPort;
        this.articleIngestionPort = articleIngestionPort;
        this.maxConfirmationsPerDay = maxConfirmationsPerDay;
    }

    /**
     * Starts (or restarts) a follow and sends the confirmation email.
     *
     * @param rawEmail    address typed by the visitor
     * @param companySlug directory slug of the company to follow
     * @param companyName display name of the company
     * @return what happened, so the caller can choose the message to show
     */
    public FollowRequestResult requestFollow(String rawEmail, String companySlug, String companyName) {
        log.debug("requestFollow() | companySlug={}", companySlug);

        String email = normalizeEmail(rawEmail);
        if (email == null) {
            log.debug("requestFollow() | return=INVALID_EMAIL");
            return FollowRequestResult.INVALID_EMAIL;
        }

        Instant now = Instant.now();
        Optional<FollowSubscription> existing = followPort.findByEmailAndCompanySlug(email, companySlug);

        if (existing.isPresent() && existing.get().status() == FollowStatus.ACTIVE) {
            log.debug("requestFollow() | return=ALREADY_ACTIVE");
            return FollowRequestResult.ALREADY_ACTIVE;
        }
        if (existing.isPresent() && existing.get().status() == FollowStatus.PENDING
                && existing.get().createdAt().isAfter(now.minus(RESEND_WINDOW))) {
            // Same pending request inside the resend window: do not send another email.
            log.debug("requestFollow() | return=CONFIRMATION_SENT (already pending, not re-sent)");
            return FollowRequestResult.CONFIRMATION_SENT;
        }

        Instant dayAgo = now.minus(Duration.ofDays(1));
        if (followPort.countRequestedSinceForEmail(email, dayAgo) >= MAX_CONFIRMATIONS_PER_EMAIL_PER_DAY) {
            // One address cannot be flooded across many companies. Same wording as a normal send.
            log.warn("requestFollow() | per-address confirmation cap reached");
            log.debug("requestFollow() | return=CONFIRMATION_SENT (per-address cap, not sent)");
            return FollowRequestResult.CONFIRMATION_SENT;
        }
        if (followPort.countRequestedSince(dayAgo) >= maxConfirmationsPerDay) {
            log.warn("requestFollow() | daily confirmation cap reached ({})", maxConfirmationsPerDay);
            log.debug("requestFollow() | return=LIMIT_REACHED");
            return FollowRequestResult.LIMIT_REACHED;
        }

        // A still-pending follow keeps its confirm token so an earlier email's link stays valid.
        String confirmToken = existing.filter(f -> f.status() == FollowStatus.PENDING)
                .map(FollowSubscription::confirmToken).orElseGet(this::newToken);
        FollowSubscription pending = new FollowSubscription(
                existing.map(FollowSubscription::followId).orElse(UUID.randomUUID().toString()),
                email, companySlug, companyName, FollowStatus.PENDING,
                confirmToken, existing.map(FollowSubscription::unsubscribeToken).orElseGet(this::newToken),
                now, null, null);
        followPort.save(pending);

        boolean sent = followEmailPort.sendConfirmation(email, companyName, pending.confirmToken());
        FollowRequestResult result = sent ? FollowRequestResult.CONFIRMATION_SENT
                                          : FollowRequestResult.SEND_FAILED;
        log.debug("requestFollow() | return={}", result);
        return result;
    }

    /**
     * Looks at a confirmation link WITHOUT changing anything, so a mail scanner or link previewer
     * that opens the link cannot confirm a follow the address owner never asked for.
     *
     * @return the follow if it is ACTIVE or still confirmable (PENDING and not expired), else empty
     */
    public Optional<FollowSubscription> peekConfirmable(String token) {
        log.debug("peekConfirmable() | token=[REDACTED]");
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<FollowSubscription> found = followPort.findByConfirmToken(token).filter(f ->
                f.status() == FollowStatus.ACTIVE
                        || (f.status() == FollowStatus.PENDING
                            && !f.createdAt().isBefore(Instant.now().minus(CONFIRM_EXPIRY))));
        log.debug("peekConfirmable() | return={}", found.isPresent() ? "found" : "empty");
        return found;
    }

    /**
     * Confirms a follow from its emailed link. Idempotent for an already active follow.
     *
     * @return the active follow, or empty if the token is unknown, expired or unsubscribed
     */
    public Optional<FollowSubscription> confirm(String token) {
        log.debug("confirm() | token=[REDACTED]");
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<FollowSubscription> found = followPort.findByConfirmToken(token);
        if (found.isEmpty()) {
            log.debug("confirm() | return=empty (unknown token)");
            return Optional.empty();
        }
        FollowSubscription follow = found.get();
        if (follow.status() == FollowStatus.ACTIVE) {
            log.debug("confirm() | return=active (already confirmed)");
            return found;
        }
        if (follow.status() == FollowStatus.UNSUBSCRIBED
                || follow.createdAt().isBefore(Instant.now().minus(CONFIRM_EXPIRY))) {
            log.debug("confirm() | return=empty (unsubscribed or expired)");
            return Optional.empty();
        }
        FollowSubscription active = new FollowSubscription(
                follow.followId(), follow.email(), follow.companySlug(), follow.companyName(),
                FollowStatus.ACTIVE, follow.confirmToken(), follow.unsubscribeToken(),
                follow.createdAt(), Instant.now(), null);
        followPort.save(active);
        log.info("confirm() | follow confirmed: companySlug={}", follow.companySlug());
        return Optional.of(active);
    }

    /**
     * Opts a follower out via the token in every alert email.
     *
     * @return the unsubscribed follow, or empty if the token is unknown
     */
    public Optional<FollowSubscription> unsubscribe(String token) {
        log.debug("unsubscribe() | token=[REDACTED]");
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<FollowSubscription> found = followPort.findByUnsubscribeToken(token);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        FollowSubscription follow = found.get();
        FollowSubscription off = new FollowSubscription(
                follow.followId(), follow.email(), follow.companySlug(), follow.companyName(),
                FollowStatus.UNSUBSCRIBED, follow.confirmToken(), follow.unsubscribeToken(),
                follow.createdAt(), follow.confirmedAt(), follow.lastAlertAt());
        followPort.save(off);
        log.info("unsubscribe() | follow unsubscribed: companySlug={}", follow.companySlug());
        return Optional.of(off);
    }

    /**
     * Sends one alert to each active follower who has new articles about their company.
     * One failing follower never stops the run.
     *
     * @return number of alerts sent
     */
    public int sendAlerts() {
        log.debug("sendAlerts() | starting");
        List<FollowSubscription> active = followPort.findAllActive();
        Instant now = Instant.now();
        Map<String, List<NewsArticle>> articlesByCompany = new HashMap<>();
        int sent = 0;

        for (FollowSubscription follow : active) {
            try {
                if (!canAlert(follow.companyName())) {
                    continue;
                }
                List<NewsArticle> articles = articlesByCompany.computeIfAbsent(
                        follow.companySlug(),
                        slug -> articleIngestionPort.fetchArticlesByCompanyNameMention(follow.companyName()));
                Instant cutoff = follow.lastAlertAt() != null
                        ? follow.lastAlertAt() : now.minus(FIRST_ALERT_LOOKBACK);
                List<FollowAlertArticle> fresh = freshArticles(articles, cutoff, follow.companyName());
                if (fresh.isEmpty()) {
                    continue;
                }
                // Claim first, send second: a crash or database error after the send can then only
                // cost a missed alert, never a duplicate. The claim is conditional, so two runs
                // (or two app instances) can never both send to the same follower.
                if (!followPort.claimAlert(follow.followId(), follow.lastAlertAt(), now)) {
                    log.debug("sendAlerts() | skipped, claim lost or follower no longer active");
                    continue;
                }
                boolean ok = followEmailPort.sendAlert(
                        follow.email(), follow.companyName(), fresh, follow.unsubscribeToken());
                if (ok) {
                    sent++;
                } else {
                    followPort.releaseAlert(follow.followId(), now, follow.lastAlertAt());
                }
            } catch (Exception ex) {
                log.error("sendAlerts() | failed for companySlug={}: {}", follow.companySlug(), ex.getMessage());
            }
        }

        purgeStalePending(now);
        log.info("sendAlerts() | active={}, sent={}", active.size(), sent);
        log.debug("sendAlerts() | return={}", sent);
        return sent;
    }

    /**
     * Whether alerts can work for this company name. Very short names match too many unrelated
     * titles, so they get no alerts and no follow box.
     */
    public boolean canAlert(String companyName) {
        boolean ok = companyName != null && companyName.trim().length() >= MIN_NAME_LENGTH_FOR_ALERTS;
        log.debug("canAlert() | return={}", ok);
        return ok;
    }

    /**
     * Number of distinct articles in the last 30 days whose title names the company, counted with
     * exactly the rules alerts use. Shown on the follow box so the promise matches reality. Cached
     * for an hour because the company page is public. Returns -1 when the count cannot be worked
     * out, so the page can simply leave the line out.
     */
    public int recentCoverageCount(String companyName) {
        log.debug("recentCoverageCount() | companyName={}", companyName);
        if (!canAlert(companyName)) {
            return 0;
        }
        Instant now = Instant.now();
        String key = companyName.trim().toLowerCase(Locale.ROOT);
        CachedCount cached = coverageCache.get(key);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.count();
        }
        try {
            int count = matchingArticles(
                    articleIngestionPort.fetchArticlesByCompanyNameMention(companyName),
                    now.minus(COVERAGE_WINDOW), companyName).size();
            if (coverageCache.size() >= COVERAGE_CACHE_MAX_ENTRIES) {
                coverageCache.clear();
            }
            coverageCache.put(key, new CachedCount(count, now.plus(COVERAGE_CACHE_TTL)));
            log.debug("recentCoverageCount() | return={}", count);
            return count;
        } catch (Exception ex) {
            log.warn("recentCoverageCount() | failed: {}", ex.getClass().getSimpleName());
            return -1;
        }
    }

    /** Picks the headlines for one alert: the newest {@link #MAX_ARTICLES_PER_ALERT} matches. */
    private List<FollowAlertArticle> freshArticles(List<NewsArticle> articles, Instant cutoff, String companyName) {
        List<FollowAlertArticle> result = new ArrayList<>();
        for (NewsArticle article : matchingArticles(articles, cutoff, companyName)) {
            if (result.size() >= MAX_ARTICLES_PER_ALERT) {
                break;
            }
            result.add(new FollowAlertArticle(article.title(), article.url().toString()));
        }
        return result;
    }

    /**
     * The articles that count as coverage of a company, newest first. An article counts when it was
     * published after the cutoff, its title contains the company name as a whole word (so "Huma"
     * does not match "Humana", nor "all" match "overall"), and its link is a plain web address.
     * Web-page change snapshots (URL fragment {@code #snapshot-}, written by the competitor page
     * monitor) are skipped because they carry the company's own page title ("Newsroom | Acme")
     * rather than a headline, and their link points at a page that has since changed. Repeated
     * titles are counted once.
     */
    private List<NewsArticle> matchingArticles(List<NewsArticle> articles, Instant cutoff, String companyName) {
        Pattern wholeWord = Pattern.compile(
                "(?<![\\p{L}\\p{N}])" + Pattern.quote(companyName.trim()) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        List<NewsArticle> recent = new ArrayList<>();
        for (NewsArticle article : articles) {
            if (article.publishedAt() != null && article.publishedAt().isAfter(cutoff)
                    && article.title() != null && wholeWord.matcher(article.title()).find()
                    && isPlainWebLink(article.url())
                    && !article.url().toString().contains(SNAPSHOT_URL_MARKER)) {
                recent.add(article);
            }
        }
        recent.sort(Comparator.comparing(NewsArticle::publishedAt).reversed());
        List<NewsArticle> result = new ArrayList<>();
        Set<String> seenTitles = new HashSet<>();
        for (NewsArticle article : recent) {
            if (seenTitles.add(article.title().trim().toLowerCase(Locale.ROOT))) {
                result.add(article);
            }
        }
        return result;
    }

    /** Only http and https links go into an email, never javascript:, data: or file: addresses. */
    private boolean isPlainWebLink(java.net.URI url) {
        if (url == null) {
            return false;
        }
        String scheme = url.getScheme();
        return scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                && !url.toString().isBlank();
    }

    /** Deletes follows nobody confirmed. A failure here must never fail the alert run. */
    private void purgeStalePending(Instant now) {
        try {
            int deleted = followPort.deleteStalePending(now.minus(STALE_PENDING_RETENTION));
            if (deleted > 0) {
                log.info("purgeStalePending() | deleted={}", deleted);
            }
        } catch (Exception ex) {
            log.warn("purgeStalePending() | failed: {}", ex.getMessage());
        }
    }

    private String normalizeEmail(String raw) {
        if (raw == null) {
            return null;
        }
        String email = raw.trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty() || email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            return null;
        }
        return email;
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
