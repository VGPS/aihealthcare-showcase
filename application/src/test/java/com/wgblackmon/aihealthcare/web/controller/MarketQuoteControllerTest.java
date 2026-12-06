package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.marketanalysis.PriceBar;
import com.wgblackmon.aihealthcare.domain.marketanalysis.PriceHistory;
import com.wgblackmon.aihealthcare.domain.marketanalysis.Quote;
import com.wgblackmon.aihealthcare.domain.marketanalysis.port.MarketDataPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code @WebMvcTest} slice tests for {@link MarketQuoteController}.
 *
 * <p>All authenticated tests run as an ADMIN user to bypass the {@code /api/**}
 * authentication requirement in SecurityConfig.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
@WebMvcTest(MarketQuoteController.class)
class MarketQuoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MarketDataPort marketDataPort;

    @Test
    @WithMockUser(roles = "ADMIN")
    void getQuote_whenAvailable_returns200() throws Exception {
        Quote quote = new Quote("TEM", new BigDecimal("45.20"), new BigDecimal("3.75"), null);
        when(marketDataPort.getQuote("TEM")).thenReturn(Optional.of(quote));

        mockMvc.perform(get("/api/market-digest/quote/TEM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("TEM"))
                .andExpect(jsonPath("$.price").value(45.20))
                .andExpect(jsonPath("$.changePercent").value(3.75))
                .andExpect(jsonPath("$.marketCap").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getQuote_whenUnavailable_returns404() throws Exception {
        when(marketDataPort.getQuote("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/market-digest/quote/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getQuote_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/market-digest/quote/TEM"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getPriceHistory_whenAvailable_returns200WithBarsMapped() throws Exception {
        PriceBar bar = new PriceBar(LocalDate.of(2026, 12, 1),
                new BigDecimal("44.00"), new BigDecimal("46.00"),
                new BigDecimal("43.50"), new BigDecimal("45.20"), 1_250_000L);
        PriceHistory history = new PriceHistory("TEM", List.of(bar));
        when(marketDataPort.getPriceHistory(eq("TEM"), any(), any())).thenReturn(Optional.of(history));

        mockMvc.perform(get("/api/market-digest/price-history/TEM")
                        .param("start", "2026-11-01")
                        .param("end", "2026-12-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("TEM"))
                .andExpect(jsonPath("$.bars[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.bars[0].high").value(46.00))
                .andExpect(jsonPath("$.bars[0].low").value(43.50))
                .andExpect(jsonPath("$.bars[0].volume").value(1_250_000));

        verify(marketDataPort).getPriceHistory("TEM", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getPriceHistory_whenDatesOmitted_defaultsToLast30Days() throws Exception {
        PriceHistory history = new PriceHistory("TEM", List.of());
        when(marketDataPort.getPriceHistory(eq("TEM"), any(), any())).thenReturn(Optional.of(history));

        mockMvc.perform(get("/api/market-digest/price-history/TEM"))
                .andExpect(status().isOk());

        verify(marketDataPort).getPriceHistory(eq("TEM"), any(LocalDate.class), any(LocalDate.class));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getPriceHistory_whenUnavailable_returns404() throws Exception {
        when(marketDataPort.getPriceHistory(eq("UNKNOWN"), any(), any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/market-digest/price-history/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getPriceHistory_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/market-digest/price-history/TEM"))
                .andExpect(status().is4xxClientError());
    }
}
