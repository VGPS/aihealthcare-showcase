# MD-1 — On-Demand Market Quote & Price History Endpoint

## Problem

`MarketDataPort` (`domain/marketanalysis/port/MarketDataPort.java`) already exposes fully
generic, ticker-parameterized methods — `getQuote(ticker)` and
`getPriceHistory(ticker, start, end)` — backed by `AlpacaMarketDataAdapter`. Nothing about
the port or the adapter is tied to the news-classification pipeline; that coupling only
exists on the *caller* side (`PriceReactionService` only ever calls it for tickers the LLM
classifier extracted from a qualifying news story).

Nobody has ever exposed these two already-generic methods as a REST endpoint. Today there is
no way to ask the app "what's ticker X trading at" or "show me ticker X's price history" on
demand — the only path to market data is waiting for a qualifying news story to trigger it.

## Goal

Add a thin REST controller that calls `MarketDataPort` directly, for any ticker, on request —
independent of the news-classification trigger. No changes to the port, the adapter, or the
existing scheduled pipeline.

---

## Files

### Create

| File | Notes |
|------|-------|
| `web/dto/QuoteResponse.java` | `(tickerSymbol, price, changePercent, marketCap)` — plain record mirroring `Quote` |
| `web/dto/PriceBarResponse.java` | `(date, open, high, low, close, volume)` — mirrors `PriceBar` |
| `web/dto/PriceHistoryResponse.java` | `(tickerSymbol, List<PriceBarResponse> bars)` — mirrors `PriceHistory` |
| `web/controller/MarketQuoteController.java` | `@RestController` at `/api/market-digest`, two endpoints (below) |
| `web/controller/MarketQuoteControllerTest.java` | `@WebMvcTest` slice, mirrors `GuidanceControllerTest` style |

### Modify

None — `MarketDataPort` is already `@Component`-backed by `AlpacaMarketDataAdapter` and
directly injectable; no new port methods, no `AppConfig` wiring needed.

---

## Endpoints

```
GET /api/market-digest/quote/{ticker}
  → 200 QuoteResponse, or 404 if MarketDataPort.getQuote() returns empty
    (untracked ticker, unknown ticker, or Alpaca credentials/outage)

GET /api/market-digest/price-history/{ticker}?start=YYYY-MM-DD&end=YYYY-MM-DD
  → start/end optional; default end=today, start=end minus 30 days
  → 200 PriceHistoryResponse, or 404 if MarketDataPort.getPriceHistory() returns empty
```

Both require authentication — same `/api/**` SecurityConfig rule already covering
`GuidanceController`, no SecurityConfig change needed. This is a paid/gated feature
(Market Analysis), consistent with existing sibling endpoints.

---

## Key constructor

```java
public MarketQuoteController(MarketDataPort marketDataPort) {
    this.marketDataPort = marketDataPort;
}
```

No `AppConfig` bean needed — `MarketDataPort` resolves to the `@Component`-annotated
`AlpacaMarketDataAdapter` automatically, same as every other direct-injected outbound port
adapter in this subsystem.

---

## Verification

```bash
mvn test -Dtest="MarketQuoteControllerTest"
```

Confirm:
- `getQuote()` returns 200 with all 4 fields mapped when the port returns a `Quote`
- `getQuote()` returns 404 when the port returns `Optional.empty()`
- `getPriceHistory()` returns 200 with bars mapped in order when the port returns data
- `getPriceHistory()` defaults start/end correctly when omitted (assert the port is called
  with a start ~30 days before end, not exact-date-brittle — assert the gap, not literal dates)
- `getPriceHistory()` returns 404 when the port returns `Optional.empty()`
- Unauthenticated request to either endpoint returns 4xx

---

## Out of scope

- No new `MarketDataPort` methods (e.g. batch-quote-for-N-tickers) — single-ticker only, matches
  the existing port surface.
- No UI page for this — REST only, matching `GuidanceController`'s precedent (no Thymeleaf view).
- No caching — Alpaca free tier already handles rate limiting reasonably; add if it becomes a
  problem in practice.
- Does not touch `analyst_rating_changes` (confirmed dead/unpopulated per prior research) — out
  of scope for this slice; a real analyst-rating source would be its own slice.
- Does not change which companies the scheduled `PriceReactionService` pipeline covers — this
  is purely an additive, independent lookup path.
