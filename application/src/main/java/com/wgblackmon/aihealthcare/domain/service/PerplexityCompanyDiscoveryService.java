package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.CompanyCallType;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.model.PerplexityCitation;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompanyResearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PerplexityCitationPort;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure domain service orchestrating the Perplexity-powered company discovery
 * pipeline: discover → deduplicate → extract fields → cross-validate → persist.
 *
 * <p>This service has no Spring dependencies — it is wired via {@code AppConfig}
 * and operates entirely on domain types and ports.
 *
 * <p>Pipeline phases:
 * <ol>
 *   <li><strong>Discovery</strong> — broad Perplexity query finds candidate company names</li>
 *   <li><strong>Dedup</strong> — check each name against DB by normalized name/domain</li>
 *   <li><strong>Extraction</strong> — structured JSON extraction for new companies</li>
 *   <li><strong>Validation</strong> — cross-check against CB Insights, Rock Health lists</li>
 *   <li><strong>Persist</strong> — save company + all citations to DB</li>
 * </ol>
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-02
 * @updated 2026-12-22 — extracted shared persistNewCandidates() dedup/extract/
 *          validate/persist loop; added runDiscoveryCycleForNames() (FDA
 *          manufacturer names) and runDiscoveryCycleFromArticleText()
 *          (Crunchbase News headline extraction)
 */
public class PerplexityCompanyDiscoveryService {

    private static final System.Logger log =
            System.getLogger(PerplexityCompanyDiscoveryService.class.getName());

    private static final String DISCOVERY_PROMPT =
            "Find all notable companies currently operating in AI-powered healthcare. " +
            "Include clinical AI, diagnostics AI, health AI copilots, digital health AI startups, " +
            "medical imaging AI, revenue cycle management AI, clinical documentation AI, " +
            "drug discovery AI, and healthcare infrastructure AI companies. " +
            "For each company, provide the company name and a one-sentence description. " +
            "Focus on companies founded or significantly active in the last 5 years. " +
            "Include both well-funded startups and established players pivoting to AI healthcare. " +
            "Cite your sources.";

    /** Suffixes stripped during name normalization for dedup — longest first to avoid partial matches. */
    private static final String[] NAME_SUFFIXES = {
            ", inc.", ", inc", ", llc", ", corp", ", ltd",
            " inc.", " inc", " llc.", " llc", " corp.", " corp",
            " ltd.", " ltd", " co.", " co", " plc.", " plc"
    };

    private final CompanyResearchPort researchPort;
    private final HealthcareAiCompanyPort companyPort;
    private final PerplexityCitationPort citationPort;
    private final HealthcareAiCompanyClassifier classifier;
    private final int maxCompaniesPerRun;

    public PerplexityCompanyDiscoveryService(CompanyResearchPort researchPort,
                                              HealthcareAiCompanyPort companyPort,
                                              PerplexityCitationPort citationPort,
                                              HealthcareAiCompanyClassifier classifier,
                                              int maxCompaniesPerRun) {
        this.researchPort = researchPort;
        this.companyPort = companyPort;
        this.citationPort = citationPort;
        this.classifier = classifier;
        this.maxCompaniesPerRun = maxCompaniesPerRun;
    }

    /**
     * Runs the full discovery cycle: discover → dedup → extract → validate → persist.
     *
     * @return number of new companies persisted
     */
    public int runDiscoveryCycle() {
        if (!researchPort.isAvailable()) {
            return 0;
        }

        // Phase 1: Discovery
        CompanyResearchPort.DiscoveryResult discovery = researchPort.discoverCompanies(DISCOVERY_PROMPT);

        // Log discovery citations
        logCitations(null, discovery.citations(), CompanyCallType.DISCOVERY,
                discovery.rawContent());

        return persistNewCandidates(discovery.companyNames());
    }

    /**
     * Runs discovery against a caller-supplied list of candidate company names,
     * skipping the broad discovery LLM call entirely — same dedup → extract →
     * cross-validate → persist pipeline as {@link #runDiscoveryCycle()}.
     *
     * <p>Used by sources that already name specific companies without needing an
     * LLM to find them, e.g. FDA 510(k)/De Novo manufacturer names.
     *
     * @return number of new companies persisted
     */
    public int runDiscoveryCycleForNames(List<String> candidateNames) {
        if (!researchPort.isAvailable() || candidateNames == null || candidateNames.isEmpty()) {
            return 0;
        }
        return persistNewCandidates(candidateNames);
    }

    /**
     * Runs discovery grounded in real harvested article text (e.g. Crunchbase News
     * funding-roundup headlines) rather than the broad {@link #DISCOVERY_PROMPT}.
     * Builds a prompt asking the LLM to extract company names mentioned in the
     * supplied excerpts, then follows the same dedup → extract → cross-validate →
     * persist pipeline as {@link #runDiscoveryCycle()}.
     *
     * @return number of new companies persisted
     */
    public int runDiscoveryCycleFromArticleText(List<String> articleExcerpts) {
        if (!researchPort.isAvailable() || articleExcerpts == null || articleExcerpts.isEmpty()) {
            return 0;
        }

        String prompt = buildArticleGroundedPrompt(articleExcerpts);
        CompanyResearchPort.DiscoveryResult discovery = researchPort.discoverCompanies(prompt);

        logCitations(null, discovery.citations(), CompanyCallType.DISCOVERY,
                discovery.rawContent());

        return persistNewCandidates(discovery.companyNames());
    }

    /** Caps how many excerpts are embedded in the article-grounded prompt. */
    private static final int MAX_ARTICLE_EXCERPTS = 25;
    /** Caps each excerpt's length so the prompt stays bounded. */
    private static final int MAX_EXCERPT_LENGTH = 200;

    private String buildArticleGroundedPrompt(List<String> articleExcerpts) {
        StringBuilder sb = new StringBuilder(
                "The following are recent healthcare/AI funding-news headlines. " +
                "Identify every distinct company named in them that operates in AI-powered " +
                "healthcare (clinical AI, diagnostics, digital health, medical imaging AI, " +
                "healthcare infrastructure AI, etc). For each company, provide the company " +
                "name and a one-sentence description. Cite your sources.\n\nHeadlines:\n");
        int count = 0;
        for (String excerpt : articleExcerpts) {
            if (count >= MAX_ARTICLE_EXCERPTS || excerpt == null || excerpt.isBlank()) {
                continue;
            }
            String trimmed = excerpt.trim();
            if (trimmed.length() > MAX_EXCERPT_LENGTH) {
                trimmed = trimmed.substring(0, MAX_EXCERPT_LENGTH);
            }
            sb.append("- ").append(trimmed).append('\n');
            count++;
        }
        return sb.toString();
    }

    /**
     * Shared dedup → cap → extract → cross-validate → persist loop used by every
     * discovery entry point, regardless of where the candidate names came from.
     *
     * @return number of new companies persisted
     */
    private int persistNewCandidates(List<String> candidateNames) {
        // Dedup — filter out companies already in DB
        List<String> newNames = new ArrayList<>();
        for (String name : candidateNames) {
            String normalized = normalizeName(name);
            if (!companyPort.existsByNameOrDomain(normalized, null)) {
                newNames.add(name);
            }
        }

        // Limit to max per run
        if (newNames.size() > maxCompaniesPerRun) {
            newNames = new ArrayList<>(newNames.subList(0, maxCompaniesPerRun));
        }

        // Extract, validate, and persist each new company
        int persisted = 0;
        for (String name : newNames) {
            try {
                Candidate candidate = buildCandidate(name);
                if (candidate != null) {
                    companyPort.save(candidate.company());
                    // Citations reference company_id, so they are written only after the
                    // company row exists — otherwise skipped/failed candidates leave orphans.
                    logCitations(candidate.company().companyId(), candidate.extractionUrls(),
                            CompanyCallType.EXTRACTION, null);
                    logCitations(candidate.company().companyId(), candidate.validationUrls(),
                            CompanyCallType.VALIDATION, candidate.validationDetails());
                    persisted++;
                }
            } catch (Exception e) {
                log.log(System.Logger.Level.WARNING,
                        () -> "persistNewCandidates() | failed to process/persist company '" + name
                                + "' — skipping. cause=" + e.getMessage());
            }
        }

        return persisted;
    }

    /**
     * Re-runs cross-validation for unvalidated companies whose last check is at least
     * {@code minAgeDays} old, oldest check first, at most {@code batchSize} per call.
     * Every checked company is re-stamped (whatever the verdict), so a persistent "NO"
     * moves to the back of the queue instead of hogging the batch.
     *
     * @return number of companies that flipped to validated
     */
    public int revalidateStale(int batchSize, int minAgeDays) {
        if (batchSize <= 0 || !researchPort.isAvailable()) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(java.time.Duration.ofDays(minAgeDays));
        List<HealthcareAiCompany> stale = companyPort.findUnvalidatedStalestFirst(cutoff, batchSize);

        int flipped = 0;
        for (HealthcareAiCompany company : stale) {
            try {
                CompanyResearchPort.ValidationResult validation =
                        researchPort.crossValidate(company.name());
                logCitations(company.companyId(), validation.validationSources(),
                        CompanyCallType.VALIDATION, validation.details());
                companyPort.updateValidation(company.companyId(), validation.validated(),
                        validation.validationSources(), Instant.now());
                if (validation.validated()) {
                    flipped++;
                }
            } catch (Exception e) {
                log.log(System.Logger.Level.WARNING,
                        () -> "revalidateStale() | failed for '" + company.name()
                                + "' — skipping. cause=" + e.getMessage());
            }
        }
        return flipped;
    }

    /**
     * Re-checks LLM-validated companies whose last check is at least {@code minAgeDays} old,
     * oldest first, at most {@code batchSize} per call, so a company that has since shut down
     * or left the curated lists does not stay "validated" forever. A single "NO" is not enough
     * to hide a company (LLM answers vary run to run): a second independent check must also
     * say NO before the company is demoted. Companies that still pass are re-stamped.
     * Hand-seeded companies (no recorded validation sources) are never re-checked.
     *
     * @return number of companies demoted to unvalidated
     */
    public int revalidateValidated(int batchSize, int minAgeDays) {
        if (batchSize <= 0 || !researchPort.isAvailable()) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(java.time.Duration.ofDays(minAgeDays));
        List<HealthcareAiCompany> due = companyPort.findValidatedStalestFirst(cutoff, batchSize);

        int demoted = 0;
        for (HealthcareAiCompany company : due) {
            try {
                CompanyResearchPort.ValidationResult check = researchPort.crossValidate(company.name());
                logCitations(company.companyId(), check.validationSources(),
                        CompanyCallType.VALIDATION, check.details());
                boolean stillValid = check.validated();
                if (!stillValid) {
                    CompanyResearchPort.ValidationResult second = researchPort.crossValidate(company.name());
                    logCitations(company.companyId(), second.validationSources(),
                            CompanyCallType.VALIDATION, second.details());
                    stillValid = second.validated();
                    check = second;
                }
                companyPort.updateValidation(company.companyId(), stillValid,
                        check.validationSources(), Instant.now());
                if (!stillValid) {
                    demoted++;
                }
            } catch (Exception e) {
                log.log(System.Logger.Level.WARNING,
                        () -> "revalidateValidated() | failed for '" + company.name()
                                + "' — skipping. cause=" + e.getMessage());
            }
        }
        return demoted;
    }

    /** A built company plus the citation data to persist once the company row is saved. */
    private record Candidate(HealthcareAiCompany company, List<String> extractionUrls,
                             List<String> validationUrls, String validationDetails) {}

    /**
     * Processes a single company: extract fields → validate → build record.
     * Writes no citations; {@link #runDiscoveryCycle()} writes them after the save.
     */
    HealthcareAiCompany processCompany(String companyName) {
        Candidate candidate = buildCandidate(companyName);
        return candidate == null ? null : candidate.company();
    }

    private Candidate buildCandidate(String companyName) {
        Instant now = Instant.now();
        String companyId = UUID.randomUUID().toString();

        // Phase 3: Structured extraction
        CompanyResearchPort.ExtractionResult extraction =
                researchPort.extractCompanyFields(companyName);

        // Phase 4: Cross-validation
        CompanyResearchPort.ValidationResult validation =
                researchPort.crossValidate(companyName);

        // Phase 5: Build domain record from extracted fields
        Map<String, Object> fields = extraction.fields();
        if (fields == null || fields.isEmpty()) {
            return null;
        }

        String name = getStringField(fields, "name", companyName);
        String normalized = normalizeName(name);

        // Double-check dedup after extraction (name may differ from discovery)
        String domain = getStringField(fields, "domain", null);
        if (companyPort.existsByNameOrDomain(normalized, domain)) {
            return null;
        }

        String description = getStringField(fields, "description", "");
        String subSector = getStringField(fields, "subSector", null);
        String category = classifier.classify(name, description, subSector);

        HealthcareAiCompany company = new HealthcareAiCompany(
                companyId,
                name,
                normalized,
                domain,
                description,
                getStringField(fields, "hqLocation", null),
                getIntegerField(fields, "foundedYear"),
                getStringField(fields, "sector", "Healthcare AI"),
                subSector,
                category,
                getStringField(fields, "fundingStage", null),
                getStringField(fields, "estimatedFunding", null),
                getStringField(fields, "foundersJson", null),
                extraction.citations(),
                validation.validated(),
                validation.validationSources(),
                now,
                now,
                classifier.classifyDefendantType(name),
                KnownTickerLookup.resolve(name)
        );
        return new Candidate(company, extraction.citations(), validation.validationSources(),
                validation.details());
    }

    /**
     * Normalizes a company name for deduplication: resolve known aliases
     * (so "AWS" and "Amazon Web Services" land on the same dedup key),
     * lowercase, strip legal suffixes (Inc, LLC, Corp, Ltd), trim whitespace.
     */
    public String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String lower = CompanyAliasResolver.resolveAlias(name).toLowerCase().trim();
        for (String suffix : NAME_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                lower = lower.substring(0, lower.length() - suffix.length()).trim();
                break;
            }
        }
        return lower;
    }

    /**
     * Extracts a domain from a URL string (e.g. "https://tempus.com/about" → "tempus.com").
     */
    String extractDomain(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            if (host != null) {
                return host.startsWith("www.") ? host.substring(4) : host;
            }
        } catch (Exception ignored) {
            // Not a valid URL
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void logCitations(String companyId, List<String> urls,
                              CompanyCallType callType, String context) {
        if (urls == null || urls.isEmpty()) {
            return;
        }
        Instant now = Instant.now();
        List<PerplexityCitation> citations = new ArrayList<>();
        for (String url : urls) {
            citations.add(new PerplexityCitation(
                    UUID.randomUUID().toString(),
                    companyId,
                    url,
                    context != null && context.length() > 500
                            ? context.substring(0, 500) : context,
                    callType,
                    now
            ));
        }
        citationPort.saveAll(citations);
    }

    private String getStringField(Map<String, Object> fields, String key, String defaultValue) {
        Object value = fields.get(key);
        if (value instanceof String s && !s.isBlank()) {
            return s;
        }
        return defaultValue;
    }

    private Integer getIntegerField(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                // Not a valid integer
            }
        }
        return null;
    }
}
