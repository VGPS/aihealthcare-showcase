package com.wgblackmon.aihealthcare.web.dto;

import java.util.List;

/**
 * REST response record for a ticker's historical OHLCV price series.
 *
 * <p>Returned by {@code GET /api/market-digest/price-history/{ticker}}. Mirrors
 * {@link com.wgblackmon.aihealthcare.domain.marketanalysis.PriceHistory} field-for-field.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public record PriceHistoryResponse(
        String tickerSymbol,
        List<PriceBarResponse> bars
) {}
