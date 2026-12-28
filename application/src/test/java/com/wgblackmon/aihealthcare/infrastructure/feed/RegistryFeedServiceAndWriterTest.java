package com.wgblackmon.aihealthcare.infrastructure.feed;

import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import com.wgblackmon.aihealthcare.domain.model.FeedEntry;
import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import com.wgblackmon.aihealthcare.domain.service.RegistryFeedService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link RegistryFeedService} entry building and {@link RomeAtomFeedWriter} output (RSS-1).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class RegistryFeedServiceAndWriterTest {

    private static final String BASE = "https://example.test";
    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-10T00:00:00Z");

    private final LiabilityIncidentPort liability = mock(LiabilityIncidentPort.class);
    private final PayerLitigationPort payer = mock(PayerLitigationPort.class);
    private final WorkforceDisplacementPort workforce = mock(WorkforceDisplacementPort.class);
    private final RegistryFeedService service = new RegistryFeedService(liability, payer, workforce, BASE + "/");
    private final RomeAtomFeedWriter writer = new RomeAtomFeedWriter();

    private static LiabilityIncident incident(String id, IncidentStatus status, String title, Instant updated) {
        return new LiabilityIncident(id, IncidentType.LAWSUIT, HarmType.MISDIAGNOSIS, status, title,
                "Plaintiff", "Defendant Inc", null, "N.D. Cal.", null, null, LocalDate.of(2026, 10, 27),
                null, "https://source.example/" + id, "SECRET NOTES TEXT", T1, updated, null, null);
    }

    @Test
    void pendingReviewRecordsAreExcludedFromAllThreeFeeds() {
        when(liability.findAll()).thenReturn(List.of(
                incident("a", IncidentStatus.FILED, "Public", T1),
                incident("b", IncidentStatus.PENDING_REVIEW, "Hidden", T2)));
        when(payer.findAll()).thenReturn(List.of(
                new PayerLitigationEvent("p1", "Case P1", "Court", null, null, null, "Payer", null, null, null,
                        null, PayerCaseStatus.PENDING_REVIEW, null, null, null, null, T1, T1)));
        when(workforce.findAll()).thenReturn(List.of(
                new WorkforceDisplacementEvent("w1", WorkforceEventType.LAYOFF, WorkforceEventStatus.PENDING_REVIEW,
                        "Hidden W", "Co", null, null, null, null, null, null, null, T1, T1)));

        assertThat(service.liabilityEntries()).extracting(FeedEntry::title).containsExactly("Public");
        assertThat(service.payerLitigationEntries()).isEmpty();
        assertThat(service.workforceDisplacementEntries()).isEmpty();
    }

    @Test
    void entriesNeverContainNotesAndLinksCarryCampaignTags() {
        when(liability.findAll()).thenReturn(List.of(incident("a", IncidentStatus.FILED, "Public", T1)));

        FeedEntry e = service.liabilityEntries().get(0);

        assertThat(e.summary()).doesNotContain("SECRET NOTES TEXT").contains("Defendant Inc").contains("N.D. Cal.");
        assertThat(e.linkUrl()).isEqualTo(BASE + "/liability?utm_source=rss&utm_medium=feed&utm_campaign=liability");
        assertThat(e.relatedUrl()).isEqualTo("https://source.example/a");
        assertThat(e.id()).isEqualTo(BASE + "/liability#a");
    }

    @Test
    void newestFirstAndCappedAtFifty() {
        List<LiabilityIncident> many = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            many.add(incident("id" + i, IncidentStatus.FILED, "T" + i, T1.plusSeconds(i)));
        }
        when(liability.findAll()).thenReturn(many);

        List<FeedEntry> entries = service.liabilityEntries();

        assertThat(entries).hasSize(RegistryFeedService.MAX_ENTRIES);
        assertThat(entries.get(0).title()).isEqualTo("T59");
    }

    @Test
    void nonHttpSourceUrlIsNotLinked() {
        when(liability.findAll()).thenReturn(List.of(
                new LiabilityIncident("a", IncidentType.LAWSUIT, HarmType.OTHER, IncidentStatus.FILED, "T",
                        null, "D", null, null, null, null, null, null, "javascript:alert(1)", null, T1, T1,
                        null, null)));

        assertThat(service.liabilityEntries().get(0).relatedUrl()).isNull();
    }

    @Test
    void atomOutputParsesBackAndEscapesMarkup() throws Exception {
        when(liability.findAll()).thenReturn(List.of(
                incident("a", IncidentStatus.FILED, "Tom & Jerry <script>x</script> \"q\"", T2)));

        String xml = writer.writeAtom(service.liabilityChannel(), service.liabilityEntries());

        assertThat(xml).contains("http://www.w3.org/2005/Atom").doesNotContain("<script>");
        SyndFeed parsed = new SyndFeedInput().build(
                new XmlReader(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));
        assertThat(parsed.getFeedType()).isEqualTo("atom_1.0");
        assertThat(parsed.getTitle()).isEqualTo("AI Healthcare Liability Registry");
        assertThat(parsed.getEntries()).hasSize(1);
        SyndEntry entry = parsed.getEntries().get(0);
        assertThat(entry.getTitle()).isEqualTo("Tom & Jerry <script>x</script> \"q\"");
        assertThat(entry.getUri()).isEqualTo(BASE + "/liability#a");
        assertThat(xml).doesNotContain("<name />").contains("<name>AI Healthcare Intelligence</name>");
        assertThat(entry.getUpdatedDate().toInstant()).isEqualTo(T2);
        assertThat(parsed.getLinks()).anyMatch(l -> "self".equals(l.getRel())
                && l.getHref().equals(BASE + "/feed/liability.xml"));
    }

    @Test
    void sameInputGivesSameOutput() {
        when(liability.findAll()).thenReturn(List.of(incident("a", IncidentStatus.FILED, "T", T1)));

        String first = writer.writeAtom(service.liabilityChannel(), service.liabilityEntries());
        String second = writer.writeAtom(service.liabilityChannel(), service.liabilityEntries());

        assertThat(first).isEqualTo(second);
    }
}
