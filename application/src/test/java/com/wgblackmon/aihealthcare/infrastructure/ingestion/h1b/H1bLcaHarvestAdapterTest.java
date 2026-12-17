package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link H1bLcaHarvestAdapter}, focused on the
 * employer-name-matcher Predicate it builds and hands to {@link
 * DolLcaStreamingParser#parse}.
 *
 * <p>This guards the regression where the matcher compared a raw DOL
 * employer name directly against {@code HealthcareAiCompany.nameNormalized()}
 * without first running the directory name through the same alphanumeric-only
 * normalization — silently excluding every multi-word company name (e.g.
 * {@code "unitedhealth group"}, stored with its space intact) from the
 * name-based match path.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-17
 * @updated 2026-12-17
 */
class H1bLcaHarvestAdapterTest {

    private DolLcaFileResolver fileResolver;
    private DolLcaDownloader downloader;
    private DolLcaStreamingParser parser;
    private H1bLcaPort h1bLcaPort;
    private HealthcareAiCompanyPort companyPort;
    private H1bLcaHarvestProperties properties;
    private H1bLcaHarvestAdapter adapter;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileResolver = mock(DolLcaFileResolver.class);
        downloader = mock(DolLcaDownloader.class);
        parser = mock(DolLcaStreamingParser.class);
        h1bLcaPort = mock(H1bLcaPort.class);
        companyPort = mock(HealthcareAiCompanyPort.class);
        properties = new H1bLcaHarvestProperties();
        adapter = new H1bLcaHarvestAdapter(fileResolver, downloader, parser, h1bLcaPort, companyPort, properties);
    }

    private HealthcareAiCompany company(String nameNormalized) {
        return new HealthcareAiCompany(
                "c1", "Test Co", nameNormalized, null, null, null, null,
                null, null, null, null, null, null, List.of(), false, List.of(),
                Instant.now(), null, null, null);
    }

    @SuppressWarnings("unchecked")
    private Predicate<String> captureEmployerNameMatcher() throws Exception {
        DolLcaFileResolver.DolLcaCandidate candidate =
                new DolLcaFileResolver.DolLcaCandidate("FY2026_Q4", "https://www.dol.gov/media/LCA_Disclosure_Data_FY2026_Q4.xlsx");
        when(fileResolver.candidateUrlsNewestFirst()).thenReturn(List.of(candidate));

        Path fakeFile = Files.createFile(tempDir.resolve("lca.xlsx"));
        when(downloader.download(any())).thenReturn(new DolLcaDownloader.DownloadResult(fakeFile, "hash123"));
        when(h1bLcaPort.hasAlreadyIngested(any(), any())).thenReturn(false);
        when(parser.parse(any(), anyInt(), anyInt(), anyList(), any())).thenReturn(List.of());

        adapter.harvestCurrentQuarter();

        var captor = forClass(Predicate.class);
        org.mockito.Mockito.verify(parser).parse(any(), anyInt(), anyInt(), anyList(), (Predicate<String>) captor.capture());
        return (Predicate<String>) captor.getValue();
    }

    @Test
    void employerNameMatcherMatchesAcrossSpaceDifferences() throws Exception {
        when(companyPort.findAll()).thenReturn(List.of(company("unitedhealth group")));

        Predicate<String> matcher = captureEmployerNameMatcher();

        assertThat(matcher.test("UnitedHealth Group")).isTrue();
        assertThat(matcher.test("UnitedHealth Group Inc.")).isTrue();
    }

    @Test
    void employerNameMatcherMatchesShortDirectoryNameAgainstLongerLegalEntityName() throws Exception {
        when(companyPort.findAll()).thenReturn(List.of(company("optum")));

        Predicate<String> matcher = captureEmployerNameMatcher();

        assertThat(matcher.test("Optum Services, Inc.")).isTrue();
        assertThat(matcher.test("Cigna-Evernorth Services Inc.")).isFalse();
    }

    @Test
    void employerNameMatcherFalseWhenNoCompaniesInDirectory() throws Exception {
        when(companyPort.findAll()).thenReturn(List.of());

        Predicate<String> matcher = captureEmployerNameMatcher();

        assertThat(matcher.test("Optum Services, Inc.")).isFalse();
    }
}
