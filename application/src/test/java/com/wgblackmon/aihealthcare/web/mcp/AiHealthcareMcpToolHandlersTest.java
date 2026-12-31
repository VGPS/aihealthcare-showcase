package com.wgblackmon.aihealthcare.web.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.marketanalysis.MarketDigest;
import com.wgblackmon.aihealthcare.domain.marketanalysis.MarketDigestEntry;
import com.wgblackmon.aihealthcare.domain.marketanalysis.port.ProduceMarketDigestUseCase;
import com.wgblackmon.aihealthcare.domain.model.LawCategory;
import com.wgblackmon.aihealthcare.domain.model.RegulatoryBody;
import com.wgblackmon.aihealthcare.domain.model.RegulatoryEvent;
import com.wgblackmon.aihealthcare.domain.model.RegulatoryEventType;
import com.wgblackmon.aihealthcare.domain.model.StateCode;
import com.wgblackmon.aihealthcare.domain.model.TrendSignal;
import com.wgblackmon.aihealthcare.domain.model.TrendDirection;
import com.wgblackmon.aihealthcare.domain.model.TrendSnapshot;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.domain.port.inbound.BrowseCompaniesUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.DetectTrendsUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.ManageStateLawsUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.MonitorRegulatoryEventsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the six AIHealthcare MCP tool handlers.
 *
 * Each test verifies that the handler delegates to the correct use-case method
 * and returns a non-error {@link McpSchema.CallToolResult}.  Domain objects are
 * either mocked or constructed with the minimal set of required fields.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-01
 * @updated 2026-11-08
 */
@ExtendWith(MockitoExtension.class)
class AiHealthcareMcpToolHandlersTest {

    @Mock ManageStateLawsUseCase    stateLawsUseCase;
    @Mock BrowseCompaniesUseCase    companiesUseCase;
    @Mock WikiQueryPort             wikiQueryPort;
    @Mock ProduceMarketDigestUseCase marketDigestUseCase;
    @Mock MonitorRegulatoryEventsUseCase regulatoryUseCase;
    @Mock DetectTrendsUseCase       trendsUseCase;

    AiHealthcareMcpToolHandlers handlers;

    @BeforeEach
    void setUp() {
        handlers = new AiHealthcareMcpToolHandlers(
                stateLawsUseCase, companiesUseCase, wikiQueryPort,
                marketDigestUseCase, regulatoryUseCase, trendsUseCase,
                new ObjectMapper());
    }

    // -------------------------------------------------------------------------
    // search_legislation
    // -------------------------------------------------------------------------

    @Test
    void searchLegislation_noArgs_callsGetAll() {
        when(stateLawsUseCase.getAll()).thenReturn(List.of());
        var result = handlers.searchLegislation(req(Map.of()));
        assertSuccess(result);
        verify(stateLawsUseCase).getAll();
    }

    @Test
    void searchLegislation_withQuery_callsSearch() {
        when(stateLawsUseCase.search("Epic MCP")).thenReturn(List.of());
        var result = handlers.searchLegislation(req(Map.of("query", "Epic MCP")));
        assertSuccess(result);
        verify(stateLawsUseCase).search("Epic MCP");
    }

    @Test
    void searchLegislation_withStateCode_callsGetByState() {
        when(stateLawsUseCase.getByState(StateCode.CA)).thenReturn(List.of());
        var result = handlers.searchLegislation(req(Map.of("stateCode", "CA")));
        assertSuccess(result);
        verify(stateLawsUseCase).getByState(StateCode.CA);
    }

    @Test
    void searchLegislation_withCategory_callsGetByCategory() {
        when(stateLawsUseCase.getByCategory(LawCategory.COMPREHENSIVE_AI_ACT)).thenReturn(List.of());
        var result = handlers.searchLegislation(req(Map.of("category", "COMPREHENSIVE_AI_ACT")));
        assertSuccess(result);
        verify(stateLawsUseCase).getByCategory(LawCategory.COMPREHENSIVE_AI_ACT);
    }

    @Test
    void searchLegislation_invalidEnum_returnsError() {
        var result = handlers.searchLegislation(req(Map.of("stateCode", "XX_NOT_VALID")));
        assertError(result);
    }

    // -------------------------------------------------------------------------
    // search_companies
    // -------------------------------------------------------------------------

    @Test
    void searchCompanies_noArgs_returnsAll() {
        when(companiesUseCase.listCompanies()).thenReturn(List.of());
        var result = handlers.searchCompanies(req(Map.of()));
        assertSuccess(result);
        verify(companiesUseCase).listCompanies();
    }

    @Test
    void searchCompanies_withNameQuery_filtersResults() {
        var company = mock(com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany.class);
        when(company.name()).thenReturn("Tempus AI");
        when(company.domain()).thenReturn("tempus.com");
        when(companiesUseCase.listCompanies()).thenReturn(List.of(company));

        var result = handlers.searchCompanies(req(Map.of("nameQuery", "tempus")));
        assertSuccess(result);
    }

    // -------------------------------------------------------------------------
    // search_wiki
    // -------------------------------------------------------------------------

    @Test
    void searchWiki_returnsPages() {
        WikiPage page = new WikiPage(
                "test-slug", "Test Title", WikiPageType.CONCEPT,
                List.of("ai", "regulation"), "# Content\n\nBody text here",
                List.of(), List.of(), Instant.now(), null, 1);
        when(wikiQueryPort.findRelevantPages(eq("FDA regulation"), anyInt())).thenReturn(List.of(page));

        var result = handlers.searchWiki(req(Map.of("query", "FDA regulation")));
        assertSuccess(result);
        verify(wikiQueryPort).findRelevantPages(eq("FDA regulation"), anyInt());
    }

    @Test
    void searchWiki_emptyQuery_returnsEmptyArray() {
        when(wikiQueryPort.findRelevantPages(eq(""), anyInt())).thenReturn(List.of());
        var result = handlers.searchWiki(req(Map.of("query", "")));
        assertSuccess(result);
    }

    // -------------------------------------------------------------------------
    // get_market_digest
    // -------------------------------------------------------------------------

    @Test
    void getMarketDigest_noDate_returnsLatestOrMessage() {
        when(marketDigestUseCase.findLatest()).thenReturn(Optional.empty());
        var result = handlers.getMarketDigest(req(Map.of()));
        assertSuccess(result);
        verify(marketDigestUseCase).findLatest();
    }

    @Test
    void getMarketDigest_withDate_callsFindByDate() {
        String dateStr = "2026-11-01";
        when(marketDigestUseCase.findByDate(LocalDate.parse(dateStr))).thenReturn(Optional.empty());
        var result = handlers.getMarketDigest(req(Map.of("date", dateStr)));
        assertSuccess(result);
        verify(marketDigestUseCase).findByDate(LocalDate.parse(dateStr));
    }

    // -------------------------------------------------------------------------
    // get_regulatory_events
    // -------------------------------------------------------------------------

    @Test
    void getRegulatoryEvents_noArgs_returnsRecentEvents() {
        when(regulatoryUseCase.getRecentEvents(5)).thenReturn(List.of());
        var result = handlers.getRegulatoryEvents(req(Map.of()));
        assertSuccess(result);
        verify(regulatoryUseCase).getRecentEvents(5);
    }

    @Test
    void getRegulatoryEvents_withBody_callsGetByBody() {
        when(regulatoryUseCase.getEventsByBody(RegulatoryBody.FDA, 5)).thenReturn(List.of());
        var result = handlers.getRegulatoryEvents(req(Map.of("regulatoryBody", "FDA")));
        assertSuccess(result);
        verify(regulatoryUseCase).getEventsByBody(RegulatoryBody.FDA, 5);
    }

    @Test
    void getRegulatoryEvents_withEventType_callsGetByEventType() {
        when(regulatoryUseCase.getEventsByType(RegulatoryEventType.FDA_510K_CLEARANCE, 5)).thenReturn(List.of());
        var result = handlers.getRegulatoryEvents(req(Map.of("eventType", "FDA_510K_CLEARANCE")));
        assertSuccess(result);
        verify(regulatoryUseCase).getEventsByType(RegulatoryEventType.FDA_510K_CLEARANCE, 5);
    }

    // -------------------------------------------------------------------------
    // get_ai_trends
    // -------------------------------------------------------------------------

    @Test
    void getTrends_emptySnapshot_returnsMessage() {
        when(trendsUseCase.getLatestSnapshot()).thenReturn(Optional.empty());
        // getTrends() never reads req.arguments(), so pass a plain mock
        var result = handlers.getTrends(mock(McpSchema.CallToolRequest.class));
        assertSuccess(result);
    }

    @Test
    void getTrends_withSnapshot_returnsKeywords() {
        TrendSignal signal = new TrendSignal(
                "large language model", 45L, 20L, 5L,
                45.0 / 30 / (20.0 / 60), TrendDirection.RISING,
                Instant.now());
        TrendSnapshot snapshot = new TrendSnapshot(
                Instant.now(), 30, List.of(signal), List.of(), List.of(), 120);
        when(trendsUseCase.getLatestSnapshot()).thenReturn(Optional.of(snapshot));

        var result = handlers.getTrends(mock(McpSchema.CallToolRequest.class));
        assertSuccess(result);
    }

    @Test
    void getRegulatoryEvents_limitAboveFreeCap_isClampedToFive() {
        when(regulatoryUseCase.getRecentEvents(5)).thenReturn(List.of());
        var result = handlers.getRegulatoryEvents(req(Map.of("limit", 100)));
        assertSuccess(result);
        verify(regulatoryUseCase).getRecentEvents(5);
    }

    @Test
    void getRegulatoryEvents_nonPositiveLimit_isRaisedToOne() {
        when(regulatoryUseCase.getRecentEvents(1)).thenReturn(List.of());
        var result = handlers.getRegulatoryEvents(req(Map.of("limit", -3)));
        assertSuccess(result);
        verify(regulatoryUseCase).getRecentEvents(1);
    }

    @Test
    void capDigestEntries_trimsToFreeLimit() {
        List<MarketDigestEntry> entries = List.of(
                mock(MarketDigestEntry.class), mock(MarketDigestEntry.class), mock(MarketDigestEntry.class),
                mock(MarketDigestEntry.class), mock(MarketDigestEntry.class));
        MarketDigest digest = new MarketDigest(LocalDate.of(2026, 12, 1), entries, Instant.now());
        assertThat(AiHealthcareMcpToolHandlers.capDigestEntries(digest).entries()).hasSize(3);
    }

    @Test
    void capDigestEntries_leavesSmallDigestUntouched() {
        MarketDigest digest = new MarketDigest(LocalDate.of(2026, 12, 1),
                List.of(mock(MarketDigestEntry.class)), Instant.now());
        assertThat(AiHealthcareMcpToolHandlers.capDigestEntries(digest)).isSameAs(digest);
    }

    @Test
    void capTopics_trimsToFreeLimit() {
        assertThat(AiHealthcareMcpToolHandlers.capTopics(List.of(1, 2, 3, 4, 5, 6, 7))).containsExactly(1, 2, 3, 4, 5);
        assertThat(AiHealthcareMcpToolHandlers.capTopics(List.of(1, 2))).containsExactly(1, 2);
    }

    @Test
    void getTrends_moreThanFreeLimit_returnsOnlyFiveRising() throws Exception {
        List<TrendSignal> many = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            many.add(new TrendSignal("topic " + i, 45L, 20L, 5L, 2.0, TrendDirection.RISING, Instant.now()));
        }
        TrendSnapshot snapshot = new TrendSnapshot(Instant.now(), 30, many, List.of(), List.of(), 120);
        when(trendsUseCase.getLatestSnapshot()).thenReturn(Optional.of(snapshot));

        var result = handlers.getTrends(mock(McpSchema.CallToolRequest.class));
        assertSuccess(result);
        String json = ((McpSchema.TextContent) result.content().get(0)).text();
        assertThat(new ObjectMapper().readTree(json).get("risingTopics")).hasSize(5);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static McpSchema.CallToolRequest req(Map<String, Object> args) {
        McpSchema.CallToolRequest r = mock(McpSchema.CallToolRequest.class);
        when(r.arguments()).thenReturn(args);
        return r;
    }

    private static void assertSuccess(McpSchema.CallToolResult result) {
        assertThat(result).isNotNull();
        assertThat(result.isError()).isNotEqualTo(Boolean.TRUE);
    }

    private static void assertError(McpSchema.CallToolResult result) {
        assertThat(result).isNotNull();
        assertThat(result.isError()).isEqualTo(Boolean.TRUE);
    }
}
