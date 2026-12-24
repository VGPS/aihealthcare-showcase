package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WikiFaithfulnessRecheckAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-24
 * @updated 2026-12-24
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WikiFaithfulnessRecheckAdapterTest {

    @Mock private WikiPageRepository pageRepository;
    @Mock private WikiSourceRefRepository sourceRefRepository;
    @Mock private NewsArticleRepository newsArticleRepository;
    @Mock private WikiFaithfulnessPort faithfulnessPort;

    private WikiPageEntity page(String slug) {
        WikiPageEntity e = new WikiPageEntity();
        e.setSlug(slug);
        e.setTitle("Title " + slug);
        e.setPageType("ENTITY");
        e.setContentMarkdown("Some content.");
        e.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        e.setRevision(1);
        e.setFaithfulnessStatus("UNCHECKED");
        when(pageRepository.findById(slug)).thenReturn(Optional.of(e));
        return e;
    }

    private void ref(String slug, String articleId, String body) {
        WikiSourceRefEntity r = new WikiSourceRefEntity();
        r.setPageSlug(slug);
        r.setArticleId(articleId);
        r.setSourceName("Src");
        when(sourceRefRepository.findByPageSlug(slug)).thenReturn(List.of(r));
        NewsArticleEntity a = new NewsArticleEntity();
        a.setBodyText(body);
        when(newsArticleRepository.findById(articleId)).thenReturn(Optional.of(a));
    }

    @Test
    void checksPageWithRealSourceBodyAndStoresVerdict() {
        WikiPageEntity e = page("good-page");
        ref("good-page", "a1", "x".repeat(400));
        when(pageRepository.findRecheckCandidates(any())).thenReturn(List.of(e)).thenReturn(List.of());
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenReturn(List.of(
                new FaithfulnessCheckResult("good-page", FaithfulnessVerdict.MINOR_EXPANSION, "adds framing", Instant.now())));

        var summary = new WikiFaithfulnessRecheckAdapter(pageRepository, sourceRefRepository,
                newsArticleRepository, faithfulnessPort).recheckUnchecked(25);

        assertThat(summary.checked()).isEqualTo(1);
        assertThat(summary.minorExpansion()).isEqualTo(1);
        assertThat(e.getFaithfulnessStatus()).isEqualTo("MINOR_EXPANSION");
        assertThat(e.getFaithfulnessNote()).contains("adds framing");
        assertThat(e.getRevision()).isEqualTo(1);
    }

    @Test
    void pageWithNoSourceBodyIsMarkedNotCheckableWithoutCallingJudge() {
        WikiPageEntity e = page("orphan-page");
        when(sourceRefRepository.findByPageSlug("orphan-page")).thenReturn(List.of());
        when(pageRepository.findRecheckCandidates(any())).thenReturn(List.of(e)).thenReturn(List.of());

        var summary = new WikiFaithfulnessRecheckAdapter(pageRepository, sourceRefRepository,
                newsArticleRepository, faithfulnessPort).recheckUnchecked(25);

        assertThat(summary.notCheckable()).isEqualTo(1);
        assertThat(summary.checked()).isZero();
        assertThat(e.getFaithfulnessNote()).startsWith("Not checkable");
        assertThat(e.getFaithfulnessStatus()).isEqualTo("UNCHECKED");
        verify(faithfulnessPort, never()).checkFaithfulness(any(), any());
    }

    @Test
    void judgeFailureLeavesPageUncheckedAndClearsInProgressNote() {
        WikiPageEntity e = page("flaky-page");
        ref("flaky-page", "a2", "y".repeat(400));
        when(pageRepository.findRecheckCandidates(any())).thenReturn(List.of(e)).thenReturn(List.of());
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenThrow(new RuntimeException("boom"));

        var summary = new WikiFaithfulnessRecheckAdapter(pageRepository, sourceRefRepository,
                newsArticleRepository, faithfulnessPort).recheckUnchecked(25);

        assertThat(summary.stillUnchecked()).isEqualTo(1);
        assertThat(e.getFaithfulnessStatus()).isEqualTo("UNCHECKED");
        assertThat(e.getFaithfulnessNote()).isNull();
    }
}
