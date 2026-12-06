package com.wgblackmon.aihealthcare.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * REST response record for a single OHLCV price bar.
 *
 * <p>Returned as an element of {@link PriceHistoryResponse}. Mirrors
 * {@link com.wgblackmon.aihealthcare.domain.marketanalysis.PriceBar} field-for-field.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public record PriceBarResponse(
        LocalDate date,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        long volume
) {}
