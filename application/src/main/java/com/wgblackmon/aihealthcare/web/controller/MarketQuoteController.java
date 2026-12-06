package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.marketanalysis.PriceBar;
import com.wgblackmon.aihealthcare.domain.marketanalysis.PriceHistory;
import com.wgblackmon.aihealthcare.domain.marketanalysis.Quote;
import com.wgblackmon.aihealthcare.domain.marketanalysis.port.MarketDataPort;
import com.wgblackmon.aihealthcare.web.dto.PriceBarResponse;
import com.wgblackmon.aihealthcare.web.dto.PriceHistoryResponse;
import com.wgblackmon.aihealthcare.web.dto.QuoteResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * REST controller exposing on-demand market quote and price-history lookups for any
 * ticker, independent of the scheduled news-classification pipeline.
 *
 * <p>{@link MarketDataPort} (backed by {@code AlpacaMarketDataAdapter}) is already
 * generic and ticker-parameterized — the only thing missing was a way to call it on
 * request rather than waiting for {@code PriceReactionService} to call it opportunistically
 * for whichever tickers a news story happened to mention. This controller adds that path
 * without changing the port, the adapter, or the existing scheduled pipeline.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET /api/market-digest/quote/{ticker}} — latest real-time quote;
 *       404 if the ticker is untracked, unknown, or the provider is unavailable</li>
 *   <li>{@code GET /api/market-digest/price-history/{ticker}?start=&end=} — daily OHLCV
 *       bars over the given range (defaults to the last 30 days); 404 under the same
 *       conditions as above</li>
 * </ul>
 *
 * <p>All endpoints require authentication ({@code /api/**} rule in SecurityConfig),
 * consistent with the sibling {@link GuidanceController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
@Slf4j
@RestController
@RequestMapping("/api/market-digest")
public class MarketQuoteController {

    private static final long DEFAULT_LOOKBACK_DAYS = 30;

    private final MarketDataPort marketDataPort;

    public MarketQuoteController(MarketDataPort marketDataPort) {
        log.debug("MarketQuoteController() | marketDataPort={}", marketDataPort.getClass().getSimpleName());
        this.marketDataPort = marketDataPort;
        log.debug("MarketQuoteController() | return=void");
    }

    /**
     * Returns the latest real-time quote for the given ticker.
     *
     * @param ticker exchange ticker symbol (e.g. "TEM")
     * @return 200 with the quote, or 404 if unavailable
     */
    @GetMapping("/quote/{ticker}")
    public ResponseEntity<QuoteResponse> getQuote(@PathVariable String ticker) {
        log.debug("getQuote() | ticker={}", ticker);

        Optional<Quote> quote = marketDataPort.getQuote(ticker);

        if (quote.isEmpty()) {
            log.debug("getQuote() | return=404");
            return ResponseEntity.notFound().build();
        }

        QuoteResponse response = toResponse(quote.get());
        log.debug("getQuote() | return=200, ticker={}", response.tickerSymbol());
        return ResponseEntity.ok(response);
    }

    /**
     * Returns daily OHLCV bars for the given ticker over the requested date range.
     *
     * @param ticker exchange ticker symbol (e.g. "TEM")
     * @param start  first date in the range, inclusive; defaults to {@code end} minus
     *               {@value #DEFAULT_LOOKBACK_DAYS} days if omitted
     * @param end    last date in the range, inclusive; defaults to today if omitted
     * @return 200 with the price history, or 404 if unavailable
     */
    @GetMapping("/price-history/{ticker}")
    public ResponseEntity<PriceHistoryResponse> getPriceHistory(
            @PathVariable String ticker,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        log.debug("getPriceHistory() | ticker={}, start={}, end={}", ticker, start, end);

        LocalDate resolvedEnd = end != null ? end : LocalDate.now();
        LocalDate resolvedStart = start != null ? start : resolvedEnd.minusDays(DEFAULT_LOOKBACK_DAYS);

        Optional<PriceHistory> history = marketDataPort.getPriceHistory(ticker, resolvedStart, resolvedEnd);

        if (history.isEmpty()) {
            log.debug("getPriceHistory() | return=404");
            return ResponseEntity.notFound().build();
        }

        PriceHistoryResponse response = toResponse(history.get());
        log.debug("getPriceHistory() | return=200, ticker={}, bars={}",
                response.tickerSymbol(), response.bars().size());
        return ResponseEntity.ok(response);
    }

    // ─── mapping helpers ────────────────────────────────────────────────────

    private QuoteResponse toResponse(Quote q) {
        return new QuoteResponse(q.tickerSymbol(), q.price(), q.changePercent(), q.marketCap());
    }

    private PriceHistoryResponse toResponse(PriceHistory history) {
        List<PriceBarResponse> bars = history.bars().stream()
                .map(this::toResponse)
                .toList();
        return new PriceHistoryResponse(history.tickerSymbol(), bars);
    }

    private PriceBarResponse toResponse(PriceBar bar) {
        return new PriceBarResponse(bar.date(), bar.open(), bar.high(), bar.low(), bar.close(), bar.volume());
    }
}
