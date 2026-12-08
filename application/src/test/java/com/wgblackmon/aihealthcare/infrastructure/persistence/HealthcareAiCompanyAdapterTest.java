package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.outbound.SearchEngineNotificationPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import com.wgblackmon.aihealthcare.domain.service.HealthcareAiCompanyClassifier;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code @DataJpaTest} tests for {@link HealthcareAiCompanyAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-02
 * @updated 2026-09-30 — T12 SEO: mock SearchEngineNotificationPort (new constructor dep)
 */
@DataJpaTest
@Import({HealthcareAiCompanyAdapter.class, HealthcareAiCompanyClassifier.class})
class HealthcareAiCompanyAdapterTest {

    @Autowired
    private HealthcareAiCompanyAdapter adapter;

    @Autowired
    private HealthcareAiCompanyRepository repository;

    @MockitoBean
    private SearchEngineNotificationPort searchEngineNotificationPort;

    @Test
    void save_andFindByNameNormalized() {
        HealthcareAiCompany company = company("id-1", "Tempus AI", "tempus ai", "tempus.com");
        adapter.save(company);

        Optional<HealthcareAiCompany> found = adapter.findByNameNormalized("tempus ai");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Tempus AI");
        assertThat(found.get().sourceUrls()).containsExactly("https://src.com");
    }

    @Test
    void findByDomain() {
        adapter.save(company("id-1", "Viz.ai", "viz.ai", "viz.ai"));

        Optional<HealthcareAiCompany> found = adapter.findByDomain("viz.ai");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Viz.ai");
    }

    @Test
    void existsByNameOrDomain_matchesName() {
        adapter.save(company("id-1", "Abridge", "abridge", "abridge.com"));

        assertThat(adapter.existsByNameOrDomain("abridge", null)).isTrue();
        assertThat(adapter.existsByNameOrDomain("unknown", null)).isFalse();
    }

    @Test
    void existsByNameOrDomain_matchesDomain() {
        adapter.save(company("id-1", "Abridge", "abridge", "abridge.com"));

        assertThat(adapter.existsByNameOrDomain("unknown", "abridge.com")).isTrue();
        assertThat(adapter.existsByNameOrDomain("unknown", "other.com")).isFalse();
    }

    @Test
    void countAll_increasesByOnePerSavedCompany() {
        // Seed data (data.sql) already populates this table, so assert the delta
        // rather than an absolute count — see [[project_test_suite_postgres]].
        long before = adapter.countAll();

        adapter.save(company("id-count-1", "CountCo AI", "countco ai", "countco.example"));

        long after = adapter.countAll();
        assertThat(after).isEqualTo(before + 1);
    }

    @Test
    void save_resolvesTickerSymbolForKnownPublicCompany() {
        // "Cigna" alone collides with PAY-1's seeded Cigna row — use a distinct
        // normalized name that still substring-matches KnownTickerLookup's "cigna" key.
        adapter.save(company("id-ticker-1", "Cigna Test Co", "cigna test co", "cignatestco.example"));

        Optional<HealthcareAiCompany> found = adapter.findByNameNormalized("cigna test co");
        assertThat(found).isPresent();
        assertThat(found.get().tickerSymbol()).isEqualTo("CI");
    }

    @Test
    void save_leavesTickerSymbolNullForUnknownCompany() {
        adapter.save(company("id-ticker-2", "Totally Private Co", "totally private co", "tpc.example"));

        Optional<HealthcareAiCompany> found = adapter.findByNameNormalized("totally private co");
        assertThat(found).isPresent();
        assertThat(found.get().tickerSymbol()).isNull();
    }

    @Test
    void backfillCategories_alsoBackfillsTickerSymbolForExistingNullRows() {
        // Simulate a pre-existing row saved before the ticker_symbol column existed —
        // insert directly via the repository so toEntity()'s save-time resolution is bypassed.
        HealthcareAiCompanyEntity entity = new HealthcareAiCompanyEntity();
        entity.setCompanyId("id-backfill-ticker-1");
        entity.setName("Humana");
        entity.setNameNormalized("humana");
        entity.setCategory("Healthcare AI"); // already categorized, so only ticker should change
        entity.setValidated(true);
        entity.setDiscoveredAt(Instant.now());
        repository.save(entity);

        adapter.backfillCategories();

        HealthcareAiCompanyEntity reloaded = repository.findById("id-backfill-ticker-1").orElseThrow();
        assertThat(reloaded.getTickerSymbol()).isEqualTo("HUM");
    }

    @Test
    void findAll_orderedByDiscoveredAtDesc() {
        Instant earlier = Instant.parse("2026-01-01T00:00:00Z");
        Instant later = Instant.parse("2026-06-01T00:00:00Z");

        adapter.save(new HealthcareAiCompany("id-1", "First Co", "first co", null,
                null, null, null, null, null, null, null, null, null,
                List.of(), false, List.of(), earlier, null, null, null));
        adapter.save(new HealthcareAiCompany("id-2", "Second Co", "second co", null,
                null, null, null, null, null, null, null, null, null,
                List.of(), false, List.of(), later, null, null, null));

        List<HealthcareAiCompany> all = adapter.findAll().stream()
                .filter(c -> c.companyId().startsWith("id-"))
                .collect(java.util.stream.Collectors.toList());
        assertThat(all).hasSize(2);
        assertThat(all.get(0).name()).isEqualTo("Second Co"); // later first
    }

    @Test
    void pipeDelimited_roundTrip() {
        HealthcareAiCompany company = new HealthcareAiCompany(
                "id-1", "Multi Source", "multi source", "multi.com",
                "desc", "NYC", 2020, "AI", "imaging", null, "Series A", "$10M",
                "[{\"name\":\"CEO\"}]",
                List.of("https://a.com", "https://b.com"),
                true,
                List.of("https://v1.com", "https://v2.com"),
                Instant.now(), Instant.now(), null, null);

        adapter.save(company);

        HealthcareAiCompany found = adapter.findByNameNormalized("multi source").orElseThrow();
        assertThat(found.sourceUrls()).containsExactly("https://a.com", "https://b.com");
        assertThat(found.validationSources()).containsExactly("https://v1.com", "https://v2.com");
        assertThat(found.foundersJson()).isEqualTo("[{\"name\":\"CEO\"}]");
    }

    @Test
    void findBySlug_findsCompanyBySavedSlug() {
        adapter.save(company("id-slug-1", "Grelin Health", "grelin health", "grelinhealth.com"));

        Optional<HealthcareAiCompany> found = adapter.findBySlug("grelin-health");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Grelin Health");
    }

    @Test
    void findBySlug_returnsEmptyForUnknownSlug() {
        Optional<HealthcareAiCompany> found = adapter.findBySlug("does-not-exist");
        assertThat(found).isEmpty();
    }

    @Test
    void findBySlug_withDuplicateSlug_prefersValidatedRowInsteadOfThrowing() {
        HealthcareAiCompany unvalidated = new HealthcareAiCompany(
                "id-dup-stale", "Dup Co", "dup co", "dupco-old.com", "stale auto-discovered row",
                "San Francisco", 2020, "Healthcare AI", "diagnostics", null, "Series B", "$50M", null,
                List.of("https://src.com"), false, List.of(),
                Instant.now(), Instant.now(), null, null);
        HealthcareAiCompany validated = company("id-dup-seeded", "Dup Co", "dup co seeded", "dupco.com");

        adapter.save(unvalidated);
        adapter.save(validated);

        Optional<HealthcareAiCompany> found = adapter.findBySlug("dup-co");
        assertThat(found).isPresent();
        assertThat(found.get().companyId()).isEqualTo("id-dup-seeded");
    }

    @Test
    void findUnvalidatedStalestFirst_returnsOldestUncheckedAndUpdateValidationFlipsIt() {
        Instant old = Instant.now().minusSeconds(90L * 86400);
        Instant older = Instant.now().minusSeconds(120L * 86400);
        adapter.save(unvalidatedChecked("id-reval-old", "Reval Old Co", old));
        adapter.save(unvalidatedChecked("id-reval-older", "Reval Older Co", older));
        adapter.save(unvalidatedChecked("id-reval-fresh", "Reval Fresh Co", Instant.now()));

        List<String> ids = adapter.findUnvalidatedStalestFirst(Instant.now().minusSeconds(30L * 86400), 500)
                .stream().map(HealthcareAiCompany::companyId)
                .filter(id -> id.startsWith("id-reval-")).toList();
        assertThat(ids).containsExactly("id-reval-older", "id-reval-old");

        adapter.updateValidation("id-reval-older", true, List.of("https://v.com"), Instant.now());

        assertThat(adapter.findBySlug("reval-older-co")).isPresent();
        assertThat(adapter.findUnvalidatedStalestFirst(Instant.now().minusSeconds(30L * 86400), 500)
                .stream().map(HealthcareAiCompany::companyId))
                .doesNotContain("id-reval-older");
    }

    @Test
    void findValidatedStalestFirst_returnsOnlyLlmValidatedRowsPastTheCutoff() {
        Instant old = Instant.now().minusSeconds(200L * 86400);
        adapter.save(validatedChecked("id-vrc-llm-old", "Vrc Llm Old", old, List.of("https://v.com")));
        adapter.save(validatedChecked("id-vrc-seeded", "Vrc Seeded", old, List.of()));
        adapter.save(validatedChecked("id-vrc-llm-fresh", "Vrc Llm Fresh", Instant.now(), List.of("https://v.com")));

        List<String> ids = adapter.findValidatedStalestFirst(Instant.now().minusSeconds(180L * 86400), 500)
                .stream().map(HealthcareAiCompany::companyId).filter(id -> id.startsWith("id-vrc-")).toList();

        assertThat(ids).containsExactly("id-vrc-llm-old");
    }

    private HealthcareAiCompany validatedChecked(String id, String name, Instant checkedAt, List<String> sources) {
        return new HealthcareAiCompany(
                id, name, name.toLowerCase(), id + ".com", "desc", "SF", 2020,
                "Healthcare AI", "diagnostics", null, "Series B", "$50M", null,
                List.of("https://src.com"), true, sources,
                checkedAt, checkedAt, null, null);
    }

    private HealthcareAiCompany unvalidatedChecked(String id, String name, Instant checkedAt) {
        return new HealthcareAiCompany(
                id, name, name.toLowerCase(), id + ".com", "desc", "SF", 2020,
                "Healthcare AI", "diagnostics", null, "Series B", "$50M", null,
                List.of("https://src.com"), false, List.of(),
                checkedAt, checkedAt, null, null);
    }

    @Test
    void computeSlug_convertsNameToUrlSafeSlug() {
        assertThat(HealthcareAiCompanyAdapter.computeSlug("Grelin Health")).isEqualTo("grelin-health");
        assertThat(HealthcareAiCompanyAdapter.computeSlug("Tempus AI")).isEqualTo("tempus-ai");
        assertThat(HealthcareAiCompanyAdapter.computeSlug("Viz.ai")).isEqualTo("viz-ai");
        assertThat(HealthcareAiCompanyAdapter.computeSlug(null)).isEqualTo("");
    }

    @Test
    void findAllByOrderByName_returnsAlphabetical() {
        adapter.save(company("id-a", "Zebra Health", "zebra health", "zebra.com"));
        adapter.save(company("id-b", "Abridge", "abridge", "abridge.com"));
        adapter.save(company("id-c", "Nuance", "nuance", "nuance.com"));

        List<HealthcareAiCompany> sorted = adapter.findAllByOrderByName().stream()
                .filter(c -> c.companyId().startsWith("id-"))
                .collect(java.util.stream.Collectors.toList());
        assertThat(sorted).hasSize(3);
        assertThat(sorted.get(0).name()).isEqualTo("Abridge");
        assertThat(sorted.get(1).name()).isEqualTo("Nuance");
        assertThat(sorted.get(2).name()).isEqualTo("Zebra Health");
    }

    @Test
    void save_truncatesOversizedLlmExtractedFields_ratherThanFailing() {
        HealthcareAiCompany oversized = new HealthcareAiCompany(
                "id-oversized", "Oversized Co", "oversized co", "oversized.com",
                "desc", "HQ".repeat(200), 2020,
                "S".repeat(150), "SS".repeat(150), null,
                "F".repeat(80), "E".repeat(150), null,
                List.of(), false, List.of(), Instant.now(), null, null, null);

        adapter.save(oversized);

        HealthcareAiCompany loaded = adapter.findByNameNormalized("oversized co").orElseThrow();
        assertThat(loaded.hqLocation()).hasSize(255);
        assertThat(loaded.sector()).hasSize(100);
        assertThat(loaded.subSector()).hasSize(100);
        assertThat(loaded.fundingStage()).hasSize(50);
        assertThat(loaded.estimatedFunding()).hasSize(100);
    }

    private HealthcareAiCompany company(String id, String name, String normalized, String domain) {
        return new HealthcareAiCompany(
                id, name, normalized, domain, "AI company", "San Francisco", 2020,
                "Healthcare AI", "diagnostics", null, "Series B", "$50M", null,
                List.of("https://src.com"), true, List.of("https://val.com"),
                Instant.now(), Instant.now(), null, null);
    }
}
