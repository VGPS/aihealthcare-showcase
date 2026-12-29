package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FollowAlertArticle;
import com.wgblackmon.aihealthcare.domain.model.FollowRequestResult;
import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowEmailPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FollowService}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock private FollowPort followPort;
    @Mock private FollowEmailPort emailPort;
    @Mock private ArticleIngestionPort ingestionPort;

    private FollowService service;

    @BeforeEach
    void setUp() {
        service = new FollowService(followPort, emailPort, ingestionPort, 300);
        lenient().when(followPort.claimAlert(any(), any(), any())).thenReturn(true);
    }

    private FollowSubscription follow(FollowStatus status, Instant createdAt, Instant lastAlertAt) {
        return new FollowSubscription("f1", "a@b.com", "acme", "Acme AI", status,
                "ctoken", "utoken", createdAt, null, lastAlertAt);
    }

    private NewsArticle article(String id, Instant publishedAt) {
        return new NewsArticle(id, "Acme AI news " + id, URI.create("https://example.com/" + id),
                "body", "topic", null, null, "src", "INDUSTRY", 0.5, publishedAt);
    }

    // ---- requestFollow ----

    @Test
    void requestFollow_invalidEmail_returnsInvalidAndSendsNothing() {
        assertThat(service.requestFollow("not-an-email", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.INVALID_EMAIL);
        assertThat(service.requestFollow("  ", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.INVALID_EMAIL);
        assertThat(service.requestFollow(null, "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.INVALID_EMAIL);
        verify(emailPort, never()).sendConfirmation(any(), any(), any());
    }

    @Test
    void requestFollow_newFollow_savesPendingAndSendsConfirmation() {
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme")).thenReturn(Optional.empty());
        when(followPort.countRequestedSince(any())).thenReturn(0L);
        when(emailPort.sendConfirmation(eq("a@b.com"), eq("Acme AI"), anyString())).thenReturn(true);

        FollowRequestResult result = service.requestFollow("  A@B.com ", "acme", "Acme AI");

        assertThat(result).isEqualTo(FollowRequestResult.CONFIRMATION_SENT);
        ArgumentCaptor<FollowSubscription> saved = ArgumentCaptor.forClass(FollowSubscription.class);
        verify(followPort).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(FollowStatus.PENDING);
        assertThat(saved.getValue().email()).isEqualTo("a@b.com");
        assertThat(saved.getValue().confirmToken()).hasSize(64);
        assertThat(saved.getValue().unsubscribeToken()).hasSize(64)
                .isNotEqualTo(saved.getValue().confirmToken());
    }

    @Test
    void requestFollow_sendFails_returnsSendFailed() {
        when(followPort.findByEmailAndCompanySlug(any(), any())).thenReturn(Optional.empty());
        when(followPort.countRequestedSince(any())).thenReturn(0L);
        when(emailPort.sendConfirmation(any(), any(), any())).thenReturn(false);

        assertThat(service.requestFollow("a@b.com", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.SEND_FAILED);
    }

    @Test
    void requestFollow_alreadyActive_sendsNothing() {
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme"))
                .thenReturn(Optional.of(follow(FollowStatus.ACTIVE, Instant.now(), null)));

        assertThat(service.requestFollow("a@b.com", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.ALREADY_ACTIVE);
        verify(emailPort, never()).sendConfirmation(any(), any(), any());
        verify(followPort, never()).save(any());
    }

    @Test
    void requestFollow_pendingInsideResendWindow_doesNotResend() {
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofMinutes(10)), null)));

        assertThat(service.requestFollow("a@b.com", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.CONFIRMATION_SENT);
        verify(emailPort, never()).sendConfirmation(any(), any(), any());
    }

    @Test
    void requestFollow_pendingOlderThanWindow_resendsKeepingIdAndBothTokens() {
        FollowSubscription old = follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofHours(30)), null);
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme")).thenReturn(Optional.of(old));
        when(followPort.countRequestedSince(any())).thenReturn(0L);
        when(emailPort.sendConfirmation(any(), any(), any())).thenReturn(true);

        service.requestFollow("a@b.com", "acme", "Acme AI");

        ArgumentCaptor<FollowSubscription> saved = ArgumentCaptor.forClass(FollowSubscription.class);
        verify(followPort).save(saved.capture());
        assertThat(saved.getValue().followId()).isEqualTo("f1");
        // Same confirm token, so the link in the earlier email still works.
        assertThat(saved.getValue().confirmToken()).isEqualTo("ctoken");
        assertThat(saved.getValue().unsubscribeToken()).isEqualTo("utoken");
    }

    @Test
    void requestFollow_pendingWithinTwentyThreeHours_doesNotResend() {
        // One confirmation email per follow per 24h keeps "rows requested in 24h" equal to "emails sent".
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofHours(23)), null)));

        service.requestFollow("a@b.com", "acme", "Acme AI");

        verify(emailPort, never()).sendConfirmation(any(), any(), any());
        verify(followPort, never()).save(any());
    }

    @Test
    void requestFollow_unsubscribedFollowRequestedAgain_getsFreshConfirmTokenButKeepsUnsubscribeToken() {
        when(followPort.findByEmailAndCompanySlug("a@b.com", "acme"))
                .thenReturn(Optional.of(follow(FollowStatus.UNSUBSCRIBED, Instant.now().minus(Duration.ofDays(9)), null)));
        when(emailPort.sendConfirmation(any(), any(), any())).thenReturn(true);

        service.requestFollow("a@b.com", "acme", "Acme AI");

        ArgumentCaptor<FollowSubscription> saved = ArgumentCaptor.forClass(FollowSubscription.class);
        verify(followPort).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(FollowStatus.PENDING);
        assertThat(saved.getValue().confirmToken()).isNotEqualTo("ctoken");
        assertThat(saved.getValue().unsubscribeToken()).isEqualTo("utoken");
    }

    @Test
    void requestFollow_perAddressCapReached_sendsNothingAndLooksLikeNormalSuccess() {
        when(followPort.findByEmailAndCompanySlug(any(), any())).thenReturn(Optional.empty());
        when(followPort.countRequestedSinceForEmail(eq("a@b.com"), any()))
                .thenReturn((long) FollowService.MAX_CONFIRMATIONS_PER_EMAIL_PER_DAY);

        assertThat(service.requestFollow("a@b.com", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.CONFIRMATION_SENT);
        verify(emailPort, never()).sendConfirmation(any(), any(), any());
        verify(followPort, never()).save(any());
    }

    @Test
    void requestFollow_justUnderPerAddressCap_stillSends() {
        when(followPort.findByEmailAndCompanySlug(any(), any())).thenReturn(Optional.empty());
        when(followPort.countRequestedSinceForEmail(eq("a@b.com"), any()))
                .thenReturn((long) FollowService.MAX_CONFIRMATIONS_PER_EMAIL_PER_DAY - 1);
        when(emailPort.sendConfirmation(any(), any(), any())).thenReturn(true);

        service.requestFollow("a@b.com", "acme", "Acme AI");

        verify(emailPort).sendConfirmation(eq("a@b.com"), any(), any());
    }

    // ---- peekConfirmable ----

    @Test
    void peekConfirmable_pendingToken_returnsFollowWithoutChangingAnything() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now(), null)));

        assertThat(service.peekConfirmable("ctoken")).isPresent();
        verify(followPort, never()).save(any());
    }

    @Test
    void peekConfirmable_expiredUnsubscribedBlankOrUnknown_returnsEmpty() {
        when(followPort.findByConfirmToken("old"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofHours(49)), null)));
        when(followPort.findByConfirmToken("off"))
                .thenReturn(Optional.of(follow(FollowStatus.UNSUBSCRIBED, Instant.now(), null)));
        when(followPort.findByConfirmToken("nope")).thenReturn(Optional.empty());

        assertThat(service.peekConfirmable("old")).isEmpty();
        assertThat(service.peekConfirmable("off")).isEmpty();
        assertThat(service.peekConfirmable("nope")).isEmpty();
        assertThat(service.peekConfirmable(" ")).isEmpty();
        assertThat(service.peekConfirmable(null)).isEmpty();
    }

    @Test
    void peekConfirmable_activeToken_returnsFollow() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.ACTIVE, Instant.now(), null)));

        assertThat(service.peekConfirmable("ctoken")).isPresent();
    }

    @Test
    void requestFollow_dailyCapReached_returnsLimitAndSendsNothing() {
        when(followPort.findByEmailAndCompanySlug(any(), any())).thenReturn(Optional.empty());
        when(followPort.countRequestedSince(any())).thenReturn(300L);

        assertThat(service.requestFollow("a@b.com", "acme", "Acme AI"))
                .isEqualTo(FollowRequestResult.LIMIT_REACHED);
        verify(emailPort, never()).sendConfirmation(any(), any(), any());
        verify(followPort, never()).save(any());
    }

    // ---- confirm / unsubscribe ----

    @Test
    void confirm_validPendingToken_activates() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofHours(2)), null)));

        Optional<FollowSubscription> result = service.confirm("ctoken");

        assertThat(result).isPresent();
        assertThat(result.get().status()).isEqualTo(FollowStatus.ACTIVE);
        assertThat(result.get().confirmedAt()).isNotNull();
        verify(followPort).save(any());
    }

    @Test
    void confirm_expiredToken_returnsEmpty() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.PENDING, Instant.now().minus(Duration.ofHours(49)), null)));

        assertThat(service.confirm("ctoken")).isEmpty();
        verify(followPort, never()).save(any());
    }

    @Test
    void confirm_unsubscribedFollow_returnsEmpty() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.UNSUBSCRIBED, Instant.now(), null)));

        assertThat(service.confirm("ctoken")).isEmpty();
    }

    @Test
    void confirm_alreadyActive_isIdempotent() {
        when(followPort.findByConfirmToken("ctoken"))
                .thenReturn(Optional.of(follow(FollowStatus.ACTIVE, Instant.now(), null)));

        assertThat(service.confirm("ctoken")).isPresent();
        verify(followPort, never()).save(any());
    }

    @Test
    void confirm_blankOrUnknownToken_returnsEmpty() {
        when(followPort.findByConfirmToken("nope")).thenReturn(Optional.empty());

        assertThat(service.confirm(null)).isEmpty();
        assertThat(service.confirm(" ")).isEmpty();
        assertThat(service.confirm("nope")).isEmpty();
    }

    @Test
    void unsubscribe_validToken_marksUnsubscribed() {
        when(followPort.findByUnsubscribeToken("utoken"))
                .thenReturn(Optional.of(follow(FollowStatus.ACTIVE, Instant.now(), null)));

        Optional<FollowSubscription> result = service.unsubscribe("utoken");

        assertThat(result).isPresent();
        assertThat(result.get().status()).isEqualTo(FollowStatus.UNSUBSCRIBED);
        verify(followPort).save(any());
    }

    @Test
    void unsubscribe_unknownToken_returnsEmpty() {
        when(followPort.findByUnsubscribeToken("nope")).thenReturn(Optional.empty());

        assertThat(service.unsubscribe("nope")).isEmpty();
        assertThat(service.unsubscribe(null)).isEmpty();
    }

    // ---- sendAlerts ----

    @Test
    void sendAlerts_firstAlert_looksBackThirtyDaysAndCapsAtFive() {
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        List<NewsArticle> articles = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            articles.add(article("n" + i, now.minus(Duration.ofDays(i + 1))));
        }
        articles.add(article("old", now.minus(Duration.ofDays(45))));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI")).thenReturn(articles);
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        int sent = service.sendAlerts();

        assertThat(sent).isEqualTo(1);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FollowAlertArticle>> captor = ArgumentCaptor.forClass(List.class);
        verify(emailPort).sendAlert(eq("a@b.com"), eq("Acme AI"), captor.capture(), eq("utoken"));
        assertThat(captor.getValue()).hasSize(FollowService.MAX_ARTICLES_PER_ALERT);
        assertThat(captor.getValue().get(0).title()).isEqualTo("Acme AI news n0");
        verify(followPort).claimAlert(eq("f1"), isNull(), any(Instant.class));
        verify(followPort, never()).save(any());
    }

    @Test
    void sendAlerts_laterAlert_onlyIncludesArticlesAfterLastAlert() {
        Instant now = Instant.now();
        Instant last = now.minus(Duration.ofDays(2));
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, last)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI")).thenReturn(List.of(
                article("new", now.minus(Duration.ofHours(5))),
                article("seen", now.minus(Duration.ofDays(3)))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        service.sendAlerts();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FollowAlertArticle>> captor = ArgumentCaptor.forClass(List.class);
        verify(emailPort).sendAlert(any(), any(), captor.capture(), any());
        assertThat(captor.getValue()).extracting(FollowAlertArticle::title).containsExactly("Acme AI news new");
    }

    @Test
    void sendAlerts_nothingNew_sendsNothingAndKeepsLastAlert() {
        Instant now = Instant.now();
        when(followPort.findAllActive())
                .thenReturn(List.of(follow(FollowStatus.ACTIVE, now, now.minus(Duration.ofHours(1)))));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("seen", now.minus(Duration.ofDays(2)))));

        assertThat(service.sendAlerts()).isZero();
        verify(emailPort, never()).sendAlert(any(), any(), anyList(), any());
        verify(followPort, never()).claimAlert(any(), any(), any());
    }

    @Test
    void sendAlerts_skipsWebPageSnapshotsAndRepeatedTitles_keepsRealArticles() {
        // Found in the 2026-12-29 local end-to-end run: the competitor page monitor stores a
        // "Newsroom | Company" row with a #snapshot-<epoch> URL on every page change.
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        NewsArticle snapshot1 = new NewsArticle("s1", "Newsroom | Acme AI",
                URI.create("https://acme.example/news#snapshot-1798569095"), "body", "topic", null, null,
                "Acme General News", "COMPETITOR", 0.5, now.minus(Duration.ofHours(1)));
        NewsArticle snapshot2 = new NewsArticle("s2", "Newsroom | Acme AI",
                URI.create("https://acme.example/news#snapshot-1797711559"), "body", "topic", null, null,
                "Acme General News", "COMPETITOR", 0.5, now.minus(Duration.ofHours(2)));
        NewsArticle realPage = new NewsArticle("r1", "Acme AI launches clinical assistant",
                URI.create("https://acme.example/news/clinical-assistant"), "body", "topic", null, null,
                "Acme Healthcare AI", "COMPETITOR", 0.5, now.minus(Duration.ofDays(2)));
        NewsArticle trade = new NewsArticle("r2", "ACME AI LAUNCHES CLINICAL ASSISTANT ",
                URI.create("https://news.example.com/acme-assistant"), "body", "topic", null, null,
                "Trade Press", "INDUSTRY", 0.5, now.minus(Duration.ofDays(3)));
        NewsArticle otherTrade = new NewsArticle("r3", "Acme AI raises Series B",
                URI.create("https://news.example.com/acme-series-b"), "body", "topic", null, null,
                "Trade Press", "INDUSTRY", 0.5, now.minus(Duration.ofDays(4)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(snapshot1, snapshot2, realPage, trade, otherTrade));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        service.sendAlerts();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FollowAlertArticle>> captor = ArgumentCaptor.forClass(List.class);
        verify(emailPort).sendAlert(any(), any(), captor.capture(), any());
        assertThat(captor.getValue()).extracting(FollowAlertArticle::title)
                .containsExactly("Acme AI launches clinical assistant", "Acme AI raises Series B");
    }

    @Test
    void sendAlerts_onlySnapshots_sendsNothing() {
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI")).thenReturn(List.of(
                new NewsArticle("s1", "Newsroom | Acme AI", URI.create("https://acme.example/news#snapshot-1"),
                        "body", "topic", null, null, "src", "COMPETITOR", 0.5, now.minus(Duration.ofHours(1)))));

        assertThat(service.sendAlerts()).isZero();
        verify(emailPort, never()).sendAlert(any(), any(), anyList(), any());
    }

    @Test
    void sendAlerts_articlesWithoutPublishedAtAreIgnored() {
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, Instant.now(), null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("undated", null)));

        assertThat(service.sendAlerts()).isZero();
    }

    @Test
    void sendAlerts_sendFailure_releasesTheClaimSoTheAlertIsRetried() {
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("n1", now.minus(Duration.ofDays(1)))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(false);

        assertThat(service.sendAlerts()).isZero();
        verify(followPort).releaseAlert(eq("f1"), any(Instant.class), isNull());
        verify(followPort, never()).save(any());
    }

    @Test
    void sendAlerts_oneFollowerThrows_othersStillSent() {
        Instant now = Instant.now();
        FollowSubscription bad = new FollowSubscription("f2", "bad@b.com", "bad-co", "Bad Co",
                FollowStatus.ACTIVE, "c2", "u2", now, null, null);
        when(followPort.findAllActive()).thenReturn(List.of(bad, follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Bad Co")).thenThrow(new RuntimeException("db down"));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("n1", now.minus(Duration.ofDays(1)))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        assertThat(service.sendAlerts()).isEqualTo(1);
    }

    @Test
    void sendAlerts_twoFollowersOfSameCompany_fetchesArticlesOnce() {
        Instant now = Instant.now();
        FollowSubscription other = new FollowSubscription("f2", "c@d.com", "acme", "Acme AI",
                FollowStatus.ACTIVE, "c2", "u2", now, null, null);
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null), other));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("n1", now.minus(Duration.ofDays(1)))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        assertThat(service.sendAlerts()).isEqualTo(2);
        verify(ingestionPort, times(1)).fetchArticlesByCompanyNameMention("Acme AI");
    }

    @Test
    void sendAlerts_claimLost_sendsNothing() {
        // Another run (or instance) already claimed this follower's alert, or they unsubscribed.
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("n1", now.minus(Duration.ofDays(1)))));
        when(followPort.claimAlert(any(), any(), any())).thenReturn(false);

        assertThat(service.sendAlerts()).isZero();
        verify(emailPort, never()).sendAlert(any(), any(), anyList(), any());
    }

    @Test
    void sendAlerts_claimsBeforeSending() {
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI"))
                .thenReturn(List.of(article("n1", now.minus(Duration.ofDays(1)))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        service.sendAlerts();

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(followPort, emailPort);
        order.verify(followPort).claimAlert(any(), any(), any());
        order.verify(emailPort).sendAlert(any(), any(), anyList(), any());
    }

    @Test
    void sendAlerts_purgesStalePendingFollowsAndSurvivesPurgeFailure() {
        when(followPort.findAllActive()).thenReturn(List.of());
        when(followPort.deleteStalePending(any())).thenThrow(new RuntimeException("db down"));

        assertThat(service.sendAlerts()).isZero();

        ArgumentCaptor<Instant> before = ArgumentCaptor.forClass(Instant.class);
        verify(followPort).deleteStalePending(before.capture());
        assertThat(before.getValue())
                .isBefore(Instant.now().minus(FollowService.STALE_PENDING_RETENTION).plusSeconds(5))
                .isAfter(Instant.now().minus(FollowService.STALE_PENDING_RETENTION).minusSeconds(60));
    }

    // ---- whole-word matching, short names, link scheme, coverage count ----

    private NewsArticle titled(String id, String title, String url, Instant when) {
        return new NewsArticle(id, title, URI.create(url), "body", "topic", null, null, "src", "INDUSTRY", 0.5, when);
    }

    @Test
    void canAlert_requiresAtLeastFourCharacters() {
        assertThat(service.canAlert("Acme")).isTrue();
        assertThat(service.canAlert(" All ")).isFalse();
        assertThat(service.canAlert("AI")).isFalse();
        assertThat(service.canAlert(null)).isFalse();
    }

    @Test
    void sendAlerts_shortCompanyName_isSkippedWithoutFetching() {
        FollowSubscription shortName = new FollowSubscription("f9", "a@b.com", "all", "All", FollowStatus.ACTIVE,
                "c", "u", Instant.now(), null, null);
        when(followPort.findAllActive()).thenReturn(List.of(shortName));

        assertThat(service.sendAlerts()).isZero();
        verify(ingestionPort, never()).fetchArticlesByCompanyNameMention(any());
    }

    @Test
    void sendAlerts_matchesWholeWordsOnly_notInsideOtherWords() {
        Instant now = Instant.now();
        FollowSubscription huma = new FollowSubscription("f8", "a@b.com", "huma", "Huma", FollowStatus.ACTIVE,
                "c", "u", now, null, null);
        when(followPort.findAllActive()).thenReturn(List.of(huma));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Huma")).thenReturn(List.of(
                titled("a", "Humana expands prior authorization AI", "https://n.example/a", now.minusSeconds(60)),
                titled("b", "Huma raises funds for remote monitoring", "https://n.example/b", now.minusSeconds(120))));
        when(emailPort.sendAlert(any(), any(), anyList(), any())).thenReturn(true);

        service.sendAlerts();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FollowAlertArticle>> captor = ArgumentCaptor.forClass(List.class);
        verify(emailPort).sendAlert(any(), any(), captor.capture(), any());
        assertThat(captor.getValue()).extracting(FollowAlertArticle::title)
                .containsExactly("Huma raises funds for remote monitoring");
    }

    @Test
    void sendAlerts_nonWebLinks_areNeverEmailed() {
        Instant now = Instant.now();
        when(followPort.findAllActive()).thenReturn(List.of(follow(FollowStatus.ACTIVE, now, null)));
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI")).thenReturn(List.of(
                titled("x", "Acme AI script", "javascript:alert(1)", now.minusSeconds(10)),
                titled("y", "Acme AI file", "file:///etc/passwd", now.minusSeconds(20)),
                titled("z", "Acme AI data", "data:text/html,hi", now.minusSeconds(30))));

        assertThat(service.sendAlerts()).isZero();
        verify(emailPort, never()).sendAlert(any(), any(), anyList(), any());
    }

    @Test
    void recentCoverageCount_countsDistinctWholeWordTitlesInLast30Days_andCaches() {
        Instant now = Instant.now();
        when(ingestionPort.fetchArticlesByCompanyNameMention("Acme AI")).thenReturn(List.of(
                titled("1", "Acme AI wins contract", "https://n.example/1", now.minus(Duration.ofDays(2))),
                titled("2", "ACME AI WINS CONTRACT", "https://n.example/2", now.minus(Duration.ofDays(3))),
                titled("3", "Acme AI hires CEO", "https://n.example/3", now.minus(Duration.ofDays(40))),
                titled("4", "Acme AI snapshot", "https://acme.example/n#snapshot-1", now.minus(Duration.ofDays(1))),
                titled("5", "Unrelated headline", "https://n.example/5", now.minus(Duration.ofDays(1)))));

        assertThat(service.recentCoverageCount("Acme AI")).isEqualTo(1);
        assertThat(service.recentCoverageCount("acme ai")).isEqualTo(1);
        verify(ingestionPort, times(1)).fetchArticlesByCompanyNameMention(any());
    }

    @Test
    void recentCoverageCount_shortNameIsZero_andFailureIsMinusOne() {
        assertThat(service.recentCoverageCount("All")).isZero();
        when(ingestionPort.fetchArticlesByCompanyNameMention("Boom Health")).thenThrow(new RuntimeException("db down"));

        assertThat(service.recentCoverageCount("Boom Health")).isEqualTo(-1);
    }
}
