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
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WikiSourceReattachAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-24
 * @updated 2026-12-24
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WikiSourceReattachAdapterTest {

    @Mock private WikiPageRepository pageRepository;
    @Mock private WikiSourceRefRepository sourceRefRepository;
    @Mock private NewsArticleRepository newsArticleRepository;
    @Mock private WikiFaithfulnessPort faithfulnessPort;
    @Mock private VectorStore vectorStore;

    private WikiPageEntity page(String slug) {
        WikiPageEntity e = new WikiPageEntity();
        e.setSlug(slug);
        e.setTitle("Title");
        e.setPageType("ENTITY");
        e.setContentMarkdown("Some content about a thing.");
        e.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        e.setRevision(1);
        e.setFaithfulnessStatus("UNCHECKED");
        when(pageRepository.findById(slug)).thenReturn(Optional.of(e));
        when(pageRepository.findReattachCandidates(any())).thenReturn(List.of(e));
        return e;
    }

    private void article(String id, String body) {
        NewsArticleEntity a = new NewsArticleEntity();
        a.setBodyText(body);
        when(newsArticleRepository.findById(id)).thenReturn(Optional.of(a));
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("d1", "text", Map.of("articleId", id))));
    }

    private WikiSourceReattachAdapter adapter() {
        return new WikiSourceReattachAdapter(pageRepository, sourceRefRepository, newsArticleRepository,
                faithfulnessPort, vectorStore);
    }

    @Test
    void groundedVerdictAttachesVerifiedSourceRef() {
        WikiPageEntity e = page("p1");
        article("a1", "x".repeat(400));
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenReturn(List.of(
                new FaithfulnessCheckResult("p1", FaithfulnessVerdict.GROUNDED, "ok", Instant.now())));

        var summary = adapter().reattach(25);

        assertThat(summary.attachedGrounded()).isEqualTo(1);
        verify(sourceRefRepository).save(any(WikiSourceRefEntity.class));
        assertThat(e.getFaithfulnessStatus()).isEqualTo("GROUNDED");
        assertThat(e.getFaithfulnessNote()).startsWith("Reattached");
    }

    @Test
    void unsupportedVerdictAttachesNothingAndIsRecorded() {
        WikiPageEntity e = page("p2");
        article("a2", "y".repeat(400));
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenReturn(List.of(
                new FaithfulnessCheckResult("p2", FaithfulnessVerdict.UNSUPPORTED, "invented", Instant.now())));

        var summary = adapter().reattach(25);

        assertThat(summary.unsupported()).isEqualTo(1);
        verify(sourceRefRepository, never()).save(any(WikiSourceRefEntity.class));
        assertThat(e.getFaithfulnessStatus()).isEqualTo("UNSUPPORTED");
    }

    @Test
    void headlineOnlyNeighbourIsNotACandidate() {
        WikiPageEntity e = page("p3");
        article("a3", "short");

        var summary = adapter().reattach(25);

        assertThat(summary.noCandidates()).isEqualTo(1);
        assertThat(e.getFaithfulnessNote()).startsWith("Reattach tried");
        verify(faithfulnessPort, never()).checkFaithfulness(any(), any());
    }
}
