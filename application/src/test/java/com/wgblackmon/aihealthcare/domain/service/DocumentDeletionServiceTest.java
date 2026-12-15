package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.DocumentRecord;
import com.wgblackmon.aihealthcare.domain.model.DocumentStatus;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentLibraryPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentVectorPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DocumentDeletionService}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
class DocumentDeletionServiceTest {

    private final DocumentLibraryPort documentLibraryPort = mock(DocumentLibraryPort.class);
    private final DocumentVectorPort  documentVectorPort  = mock(DocumentVectorPort.class);
    private final WikiQueryPort       wikiQueryPort       = mock(WikiQueryPort.class);

    @Test
    void deleteDocument_withWikiPage_deletesFromAllThreeDatastores() {
        DocumentDeletionService service =
                new DocumentDeletionService(documentLibraryPort, documentVectorPort, wikiQueryPort);
        DocumentRecord record = new DocumentRecord(
                "doc-1", "Study Report.pdf", "Dr Smith", "AI Healthcare Legal",
                null, null, Instant.now(), 5, "ai-healthcare-legal-update",
                DocumentStatus.WIKI_COMPILED, null);
        when(documentLibraryPort.findById("doc-1")).thenReturn(Optional.of(record));

        service.deleteDocument("doc-1");

        verify(documentVectorPort).deleteBySourceFile("Study_Report.pdf");
        verify(wikiQueryPort).deletePage(eq("ai-healthcare-legal-update"));
        verify(documentLibraryPort).deleteById("doc-1");
    }

    @Test
    void deleteDocument_withoutWikiPage_skipsWikiDeletion() {
        DocumentDeletionService service =
                new DocumentDeletionService(documentLibraryPort, documentVectorPort, wikiQueryPort);
        DocumentRecord record = new DocumentRecord(
                "doc-2", "notes.txt", "Unspecified", null,
                null, null, Instant.now(), 2, null,
                DocumentStatus.INDEXED, null);
        when(documentLibraryPort.findById("doc-2")).thenReturn(Optional.of(record));

        service.deleteDocument("doc-2");

        verify(documentVectorPort).deleteBySourceFile("notes.txt");
        verify(wikiQueryPort, never()).deletePage(org.mockito.ArgumentMatchers.anyString());
        verify(documentLibraryPort).deleteById("doc-2");
    }

    @Test
    void deleteDocument_recordNotFound_isNoOp() {
        DocumentDeletionService service =
                new DocumentDeletionService(documentLibraryPort, documentVectorPort, wikiQueryPort);
        when(documentLibraryPort.findById("missing")).thenReturn(Optional.empty());

        service.deleteDocument("missing");

        verify(documentVectorPort, never()).deleteBySourceFile(org.mockito.ArgumentMatchers.anyString());
        verify(wikiQueryPort, never()).deletePage(org.mockito.ArgumentMatchers.anyString());
        verify(documentLibraryPort, never()).deleteById(org.mockito.ArgumentMatchers.anyString());
    }
}
