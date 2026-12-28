package com.wgblackmon.aihealthcare.infrastructure.feed;

import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndContentImpl;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndEntryImpl;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.feed.synd.SyndFeedImpl;
import com.rometools.rome.feed.synd.SyndLink;
import com.rometools.rome.feed.synd.SyndLinkImpl;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedOutput;
import com.wgblackmon.aihealthcare.domain.model.FeedChannel;
import com.wgblackmon.aihealthcare.domain.model.FeedEntry;
import com.wgblackmon.aihealthcare.domain.port.outbound.FeedWriterPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Rome-based {@link FeedWriterPort} that renders Atom 1.0 (RSS-1).
 *
 * Rome escapes all text, so titles or summaries holding markup characters cannot break the
 * XML. Output is deterministic for the same input (the feed's updated time is the newest entry
 * time, never "now"), which keeps ETags stable between requests.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class RomeAtomFeedWriter implements FeedWriterPort {

    /** Atom requires an author; the feeds are published by the site itself. */
    private static final String AUTHOR = "AI Healthcare Intelligence";

    @Override
    public String writeAtom(FeedChannel channel, List<FeedEntry> entries) {
        log.debug("writeAtom() | channel={}, entries={}", channel.id(), entries.size());
        SyndFeed feed = new SyndFeedImpl();
        feed.setFeedType("atom_1.0");
        feed.setEncoding("UTF-8");
        feed.setUri(channel.id());
        feed.setTitle(channel.title());
        feed.setDescription(channel.subtitle());
        feed.setLink(channel.htmlUrl());
        feed.setAuthor(AUTHOR);
        SyndLink self = new SyndLinkImpl();
        self.setRel("self");
        self.setType("application/atom+xml");
        self.setHref(channel.selfUrl());
        List<SyndLink> feedLinks = new ArrayList<>();
        feedLinks.add(self);
        feed.setLinks(feedLinks);

        List<SyndEntry> out = new ArrayList<>();
        Date newest = new Date(0);
        for (FeedEntry e : entries) {
            SyndEntry se = new SyndEntryImpl();
            se.setUri(e.id());
            se.setTitle(e.title());
            se.setLink(e.linkUrl());
            se.setAuthor(AUTHOR);
            if (e.relatedUrl() != null) {
                SyndLink related = new SyndLinkImpl();
                related.setRel("related");
                related.setHref(e.relatedUrl());
                se.getLinks().add(related);
            }
            Date updated = Date.from(e.updated());
            se.setUpdatedDate(updated);
            se.setPublishedDate(e.published() != null ? Date.from(e.published()) : updated);
            if (e.summary() != null && !e.summary().isBlank()) {
                SyndContent summary = new SyndContentImpl();
                summary.setType("text");
                summary.setValue(e.summary());
                se.setDescription(summary);
            }
            if (updated.after(newest)) {
                newest = updated;
            }
            out.add(se);
        }
        feed.setEntries(out);
        feed.setPublishedDate(newest);

        try {
            String xml = new SyndFeedOutput().outputString(feed);
            log.debug("writeAtom() | return={} chars", xml.length());
            return xml;
        } catch (FeedException ex) {
            log.error("writeAtom() | failed to render feed {}", channel.id(), ex);
            throw new IllegalStateException("Could not render feed " + channel.id(), ex);
        }
    }
}
