package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.DocumentRecord;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentLibraryPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentVectorPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;

import java.util.Optional;

/**
 * Application service that deletes a document uploaded through the Document
 * Library from all three datastores it was written to: the vector store
 * (chunk embeddings), the compiled wiki page (if any), and the Postgres
 * document record itself.
 *
 * <p>Order matters: the vector store and wiki are cleaned up first, and the
 * Postgres record — the only durable trace that the document ever existed —
 * is deleted last, so a failure partway through still leaves the record
 * visible on the library page for a retry rather than silently vanishing
 * while orphaned chunks or a wiki page remain.
 *
 * <p>The vector-store {@code sourceFile} metadata value is recomputed from the
 * stored original filename via {@link FilenameSanitizer} rather than read from
 * a persisted column, since {@code DocumentLibraryController} already applies
 * the identical sanitization at upload time before chunks are stored.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public class DocumentDeletionService {

    private static final DomainLogger log = new DomainLogger(DocumentDeletionService.class);

    private final DocumentLibraryPort documentLibraryPort;
    private final DocumentVectorPort  documentVectorPort;
    private final WikiQueryPort       wikiQueryPort;

    public DocumentDeletionService(DocumentLibraryPort documentLibraryPort,
                                    DocumentVectorPort documentVectorPort,
                                    WikiQueryPort wikiQueryPort) {
        log.debug("DocumentDeletionService() | documentLibraryPort={}, documentVectorPort={}, wikiQueryPort={}",
                documentLibraryPort.getClass().getSimpleName(),
                documentVectorPort.getClass().getSimpleName(),
                wikiQueryPort.getClass().getSimpleName());
        this.documentLibraryPort = documentLibraryPort;
        this.documentVectorPort  = documentVectorPort;
        this.wikiQueryPort       = wikiQueryPort;
    }

    /**
     * Deletes the given document from the vector store, the wiki (if a page
     * was compiled from it), and the Postgres document record.
     *
     * @param docId the document to delete; no-op if no record exists with this ID
     */
    public void deleteDocument(String docId) {
        log.debug("deleteDocument() | docId={}", docId);

        Optional<DocumentRecord> found = documentLibraryPort.findById(docId);
        if (found.isEmpty()) {
            log.debug("deleteDocument() | no record found for docId={}, no-op", docId);
            log.debug("deleteDocument() | return=void");
            return;
        }

        DocumentRecord record = found.get();

        String sourceFile = FilenameSanitizer.sanitize(record.filename());
        documentVectorPort.deleteBySourceFile(sourceFile);

        if (record.wikiPageSlug() != null) {
            wikiQueryPort.deletePage(record.wikiPageSlug());
        }

        documentLibraryPort.deleteById(docId);

        log.info("deleteDocument() | deleted docId={}, filename={}, wikiPageSlug={}",
                docId, record.filename(), record.wikiPageSlug());
        log.debug("deleteDocument() | return=void");
    }
}
