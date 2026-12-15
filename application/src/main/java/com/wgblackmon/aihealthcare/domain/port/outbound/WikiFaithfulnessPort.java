package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;

import java.util.List;
import java.util.Map;

/**
 * Outbound port for checking whether freshly-compiled wiki page content is
 * actually grounded in the source excerpts it cites, catching hallucination
 * and over-expansion before a page is persisted.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public interface WikiFaithfulnessPort {

    /**
     * Checks each page's content against the source excerpts it was compiled from.
     *
     * @param pages          freshly-compiled wiki pages, keyed by {@link WikiPage#slug()}
     * @param sourcesByPage  source references available for each page, keyed by the
     *                       same slug as {@code pages}; used to build the excerpt text
     *                       shown to the judge model
     * @return one {@link FaithfulnessCheckResult} per input page; a missing or failed
     *         check for a given page should default to {@code UNCHECKED}, never throw
     */
    List<FaithfulnessCheckResult> checkFaithfulness(List<WikiPage> pages,
                                                      Map<String, List<SourceRef>> sourcesByPage);
}
