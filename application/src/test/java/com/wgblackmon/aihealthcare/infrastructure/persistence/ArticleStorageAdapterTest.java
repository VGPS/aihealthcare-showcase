package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.service.ArticleDeduplicator;
import com.wgblackmon.aihealthcare.domain.service.ArticleQualityFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JPA slice tests for {@link ArticleStorageAdapter}.
 *
 * <p>Uses {@code @DataJpaTest} which loads only the JPA slice (H2, repositories,
 * entity scanning) without the full Spring context — Spring AI, scheduling, and
 * web layers are excluded.  The adapter is constructed directly in
 * {@link #setUp()} via constructor injection to respect the project's
 * no-field-injection convention.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-04-11
 * @updated 2026-12-11 — add tests for same-day normalized-title dedup check
 */
@DataJpaTest
class ArticleStorageAdapterTest {

    @Autowired
    private NewsArticleRepository repository;

    private ArticleStorageAdapter adapter;

    private static final NewsArticle ARTICLE = new NewsArticle(
            "article-001",
            "AI Improves Diagnostic Accuracy",
            URI.create("https://example.com/article-001"),
            "Researchers found that AI models outperform radiologists.",
            "PubMed AI Healthcare",
            "Dr. Jane Smith",
            1L, "PubMed AI Healthcare", "ACADEMIC", 0.9,
            Instant.parse("2026-04-01T00:00:00Z")
    );

    @BeforeEach
    void setUp() {
        adapter = new ArticleStorageAdapter(repository, new ArticleQualityFilter(), new ArticleDeduplicator());
    }

    @Test
    @DisplayName("save() persists a new article to the database")
    void save_newArticle_persistsToDb() {
        adapter.save(List.of(ARTICLE));

        List<NewsArticleEntity> all = repository.findAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getArticleId()).isEqualTo("article-001");
        assertThat(all.get(0).getTitle()).isEqualTo("AI Improves Diagnostic Accuracy");
        assertThat(all.get(0).getSourceTier()).isEqualTo("ACADEMIC");
        assertThat(all.get(0).getSourceWeight()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("countAll() increases by one per saved article")
    void countAll_increasesByOnePerSavedArticle() {
        long before = adapter.countAll();

        adapter.save(List.of(ARTICLE));

        long after = adapter.countAll();
        assertThat(after).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("save() silently skips duplicate URLs")
    void save_duplicateUrl_silentlySkips() {
        adapter.save(List.of(ARTICLE));
        adapter.save(List.of(ARTICLE));

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("save() with empty list is a no-op")
    void save_emptyList_noOp() {
        adapter.save(List.of());

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("save() persists multiple distinct articles")
    void save_multipleDistinctArticles_allPersisted() {
        NewsArticle article2 = new NewsArticle(
                "article-002",
                "ML in Drug Discovery",
                URI.create("https://example.com/article-002"),
                "Machine learning accelerates drug discovery pipelines.",
                "PubMed AI Healthcare",
                null, 1L, "PubMed AI Healthcare", "ACADEMIC", 0.9,
                Instant.parse("2026-04-02T00:00:00Z")
        );

        adapter.save(List.of(ARTICLE, article2));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("findByTopic() returns articles matching the topic name")
    void findByTopic_returnsMatchingArticles() {
        adapter.save(List.of(ARTICLE));

        List<NewsArticleEntity> found = repository.findByTopic("PubMed AI Healthcare");
        assertThat(found).hasSize(1);
        assertThat(found.get(0).getArticleId()).isEqualTo("article-001");
    }

    @Test
    @DisplayName("save() skips a same-day duplicate title reached via a different URL")
    void save_sameDayDuplicateTitleDifferentUrl_skipped() {
        NewsArticle direct = new NewsArticle(
                "article-direct",
                "The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints",
                URI.create("https://medcitynews.com/?p=147937"),
                "Body text.",
                "MedCity News", null, 1L, "MedCity News", "INDUSTRY", 0.8,
                Instant.parse("2026-07-21T14:49:01Z")
        );
        NewsArticle googleNewsRedirect = new NewsArticle(
                "article-google-news-redirect",
                "The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints",
                URI.create("https://news.google.com/rss/articles/opaque-redirect-token"),
                "Body text.",
                "MedCity News", null, 1L, "MedCity News", "INDUSTRY", 0.8,
                Instant.parse("2026-07-21T16:00:00Z")
        );

        adapter.save(List.of(direct));
        adapter.save(List.of(googleNewsRedirect));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findAll().get(0).getArticleId()).isEqualTo("article-direct");
    }

    @Test
    @DisplayName("save() keeps articles with the same title on different calendar days")
    void save_sameTitleDifferentDay_bothPersisted() {
        NewsArticle day1 = new NewsArticle(
                "article-day1",
                "AI Improves Diagnostic Accuracy",
                URI.create("https://example.com/day1"),
                "Body text.",
                "PubMed AI Healthcare", null, 1L, "PubMed AI Healthcare", "ACADEMIC", 0.9,
                Instant.parse("2026-04-01T00:00:00Z")
        );
        NewsArticle day2 = new NewsArticle(
                "article-day2",
                "AI Improves Diagnostic Accuracy",
                URI.create("https://example.com/day2"),
                "Body text.",
                "PubMed AI Healthcare", null, 1L, "PubMed AI Healthcare", "ACADEMIC", 0.9,
                Instant.parse("2026-04-02T00:00:00Z")
        );

        adapter.save(List.of(day1));
        adapter.save(List.of(day2));

        assertThat(repository.count()).isEqualTo(2);
    }
}
