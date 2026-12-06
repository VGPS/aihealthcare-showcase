package com.wgblackmon.aihealthcare.web.dto;

import java.math.BigDecimal;

/**
 * REST response record for a single real-time market quote.
 *
 * <p>Returned by {@code GET /api/market-digest/quote/{ticker}}. Mirrors
 * {@link com.wgblackmon.aihealthcare.domain.marketanalysis.Quote} field-for-field.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public record QuoteResponse(
        String tickerSymbol,
        BigDecimal price,
        BigDecimal changePercent,
        BigDecimal marketCap
) {}
