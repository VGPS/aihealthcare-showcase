package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.FeedChannel;
import com.wgblackmon.aihealthcare.domain.model.FeedEntry;

import java.util.List;

/**
 * Outbound port that renders registry feed entries into feed XML (RSS-1), so the domain and
 * web layers never depend on a feed library.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface FeedWriterPort {

    /** Renders an Atom 1.0 document (UTF-8, XML-escaped) for the channel and entries. */
    String writeAtom(FeedChannel channel, List<FeedEntry> entries);
}
