package com.wgblackmon.aihealthcare.domain.service;

import java.nio.file.Paths;

/**
 * Deterministic filename sanitization shared by the Document Library upload
 * path and its deletion path.
 *
 * <p>{@link com.wgblackmon.aihealthcare.web.controller.DocumentLibraryController}
 * uses this to derive the disk filename a document is saved under (also the
 * vector-store {@code sourceFile} metadata value chunks are stored with, since
 * {@code DocumentIngestionService} keys chunks by the saved file's name).
 * {@code DocumentDeletionService} recomputes the same value from the stored
 * original filename rather than requiring a persisted column, since this
 * function is pure and was already applied identically at upload time.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public final class FilenameSanitizer {

    private FilenameSanitizer() {
    }

    /** Strips path traversal characters and disallowed characters from a filename. */
    public static String sanitize(String filename) {
        String name = Paths.get(filename).getFileName().toString();
        return name.replaceAll("[^a-zA-Z0-9._\\-]", "_");
    }
}
