package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AiSearchSynthesis;
import com.wgblackmon.aihealthcare.domain.model.DocumentChunkMatch;
import com.wgblackmon.aihealthcare.domain.model.DocumentRecord;
import com.wgblackmon.aihealthcare.domain.model.DocumentStatus;
import com.wgblackmon.aihealthcare.domain.model.ModelInfo;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.AiSearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentLibraryPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentVectorSearchPort;
import com.wgblackmon.aihealthcare.domain.service.DocumentDeletionService;
import com.wgblackmon.aihealthcare.domain.service.DocumentUploadService;
import com.wgblackmon.aihealthcare.domain.service.FilenameSanitizer;
import com.wgblackmon.aihealthcare.infrastructure.config.NewsTopicProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ADMIN-only Thymeleaf controller for the Document Library — a browser-based
 * upload interface that accepts PDF, DOCX, TXT, and MD files, ingests them into
 * the vector store with paragraph-aware chunking, and compiles them into the
 * public wiki knowledge base. PDF receives no bespoke parsing beyond
 * {@code PdfParser}'s page-by-page, position-sorted text extraction; the one
 * PDF-specific safety net is in {@code DocumentUploadService.uploadAndIngest()},
 * which fails the upload with an explicit "may be a scanned/image-only PDF"
 * message whenever extraction yields zero chunks, rather than silently indexing
 * nothing. A second safety net in the same method runs
 * {@code com.wgblackmon.aihealthcare.domain.service.PiiDetector} against the
 * extracted text before wiki compilation — a match holds the document at
 * {@code PII_HOLD} instead of publishing it to the public wiki, pending manual
 * admin review.
 *
 * <p>Exposes five endpoints:
 * <ul>
 *   <li>{@code GET /admin/documents} — library page listing all uploaded documents
 *       with status badges and wiki deep-links.</li>
 *   <li>{@code POST /admin/documents/upload} — multipart file upload; validates,
 *       saves to disk, triggers the ingestion pipeline, then PRG-redirects.</li>
 *   <li>{@code GET /admin/documents/verify-search} — JSON endpoint backing the
 *       "verify ingestion" panel: runs a vector-store similarity search scoped to
 *       a single just-uploaded file's {@code sourceFile} metadata, letting an
 *       admin confirm the file's content is actually retrievable.</li>
 *   <li>{@code POST /admin/documents/verify-ask} — JSON endpoint that re-runs the
 *       same scoped chunk search, wraps each matching chunk as a synthetic
 *       {@link NewsArticle} (the same wrapping technique {@link DocumentUploadService}
 *       already uses for wiki compilation), and feeds them to the existing
 *       {@link AiSearchPort} for the requested model — reusing the same
 *       synthesis machinery that powers {@code /research/ai-search}, so an admin
 *       can see an LLM's answer grounded only in this one document's retrieved
 *       chunks. A real, billed API call per click; POST (not GET) deliberately,
 *       since this isn't a free, cacheable read like verify-search.</li>
 *   <li>{@code POST /admin/documents/delete} — deletes one or more documents
 *       (vector-store chunks, compiled wiki page, Postgres record) via
 *       {@link DocumentUploadService}'s sibling {@link DocumentDeletionService};
 *       the browser confirms with the admin before submitting.</li>
 * </ul>
 *
 * <p>Access is restricted to the {@code ADMIN} role via the {@code /admin/**}
 * rule already present in {@code SecurityConfig}; neither JSON endpoint needs
 * tier gating or usage metering of its own.
 *
 * @author  Bill Blackmon
 * @version 1.7
 * @since   2026-08-25
 * @updated 2026-12-15
 */
@Slf4j
@Controller
@RequestMapping("/admin/documents")
public class DocumentLibraryController {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "txt", "md");
    private static final long MAX_BYTES = 50L * 1024 * 1024; // 50 MB
    private static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("America/Chicago"));

    private static final int    VERIFY_SEARCH_TOP_K = 10;
    private static final String DEFAULT_ASK_MODEL   = "Claude";

    // Models that unreliably returned results in this panel's testing — hidden from the
    // Ask LLM radio list here only; unaffected elsewhere (e.g. /research/ai-search).
    private static final Set<String> UNRELIABLE_MODELS =
            Set.of("Amazon/AWS", "Gemini", "GPT", "Perplexity");

    private final DocumentUploadService    uploadService;
    private final DocumentDeletionService  deletionService;
    private final DocumentLibraryPort      documentLibraryPort;
    private final DocumentVectorSearchPort chunkSearchPort;
    private final List<AiSearchPort>       aiSearchPorts;
    private final NewsTopicProperties      newsTopicProperties;
    private final String                   uploadDir;

    public DocumentLibraryController(DocumentUploadService uploadService,
                                      DocumentDeletionService deletionService,
                                      DocumentLibraryPort documentLibraryPort,
                                      DocumentVectorSearchPort chunkSearchPort,
                                      List<AiSearchPort> aiSearchPorts,
                                      NewsTopicProperties newsTopicProperties,
                                      @Value("${aihealthcare.documents.upload-dir:/tmp/aihealthcare-documents}")
                                      String uploadDir) {
        log.debug("DocumentLibraryController() | uploadService={}, deletionService={}, documentLibraryPort={}, chunkSearchPort={}, aiSearchPorts={}, newsTopicProperties={}, uploadDir={}",
                uploadService.getClass().getSimpleName(),
                deletionService.getClass().getSimpleName(),
                documentLibraryPort.getClass().getSimpleName(),
                chunkSearchPort.getClass().getSimpleName(),
                aiSearchPorts.size(),
                newsTopicProperties.getClass().getSimpleName(),
                uploadDir);
        this.uploadService       = uploadService;
        this.deletionService     = deletionService;
        this.documentLibraryPort = documentLibraryPort;
        this.chunkSearchPort     = chunkSearchPort;
        this.aiSearchPorts       = aiSearchPorts;
        this.newsTopicProperties = newsTopicProperties;
        this.uploadDir           = uploadDir;
    }

    /**
     * Renders the Document Library page with all uploaded documents.
     *
     * @param model        Thymeleaf model.
     * @param message      Optional success message from a redirect.
     * @param error        Optional error message from a redirect.
     * @param uploadedFile Optional sanitized disk filename of the document that was
     *                     just uploaded (matches the {@code sourceFile} vector-store
     *                     metadata) — drives the "verify ingestion" panel.
     * @return the "document-library" view name.
     */
    @GetMapping
    public String library(Model model,
                          @RequestParam(required = false) String message,
                          @RequestParam(required = false) String error,
                          @RequestParam(required = false) String uploadedFile) {
        log.debug("library() | message={}, error={}, uploadedFile={}", message, error, uploadedFile);

        List<DocumentRecord> documents = documentLibraryPort.findAll();

        Map<String, String> uploadedAtMap = new LinkedHashMap<>();
        for (DocumentRecord doc : documents) {
            uploadedAtMap.put(doc.docId(), DISPLAY_FMT.format(doc.uploadedAt()));
        }

        model.addAttribute("documents", documents);
        model.addAttribute("documentCount", documents.size());
        model.addAttribute("uploadedAtMap", uploadedAtMap);
        model.addAttribute("topicOptions", newsTopicProperties.getTopics());
        model.addAttribute("message", message);
        model.addAttribute("error", error);
        model.addAttribute("uploadedFile", uploadedFile);
        model.addAttribute("availableModels", availableModels());
        model.addAttribute("defaultAskModel", DEFAULT_ASK_MODEL);

        log.debug("library() | return=document-library, documents={}", documents.size());
        return "document-library";
    }

    /**
     * Accepts a multipart file upload, validates it, saves it to disk,
     * and runs the full ingestion pipeline.  Redirects to the library list
     * page (PRG pattern) with a success or error flash parameter.
     *
     * @param file         The uploaded file.
     * @param sourceLabel  Optional attribution label from the upload form; defaults to
     *                     "Unspecified" when left blank. Never used in topic-based
     *                     filtering/grouping — attribution only.
     * @param topic        Optional topic to group this document under (drives wiki/news
     *                     grouping and app-wide topic filtering); left as {@code null}
     *                     when blank, which skips wiki compilation entirely.
     * @param redirectAttrs Spring MVC redirect attributes for flash messages.
     * @return Redirect to {@code GET /admin/documents}.
     */
    @PostMapping("/upload")
    public String upload(@RequestParam("file") MultipartFile file,
                         @RequestParam(value = "sourceLabel", required = false) String sourceLabel,
                         @RequestParam(value = "topic", required = false) String topic,
                         RedirectAttributes redirectAttrs) {
        log.debug("upload() | filename={}, sourceLabel={}, topic={}, size={}",
                file.getOriginalFilename(), sourceLabel, topic, file.getSize());

        String filename = file.getOriginalFilename();

        if (file.isEmpty() || filename == null || filename.isBlank()) {
            log.warn("upload() | rejected: empty file");
            redirectAttrs.addAttribute("error", "No file selected.");
            return "redirect:/admin/documents";
        }

        // Both fields are optional — Source Label defaults to "Unspecified" (attribution
        // only; never used in topic-based filtering/grouping). Topic is passed through as
        // null when left unspecified, which skips wiki compilation/grouping entirely
        // (see DocumentUploadService.uploadAndIngest()).
        String effectiveSourceLabel = (sourceLabel == null || sourceLabel.isBlank())
                ? "Unspecified" : sourceLabel.trim();
        String effectiveTopic = (topic == null || topic.isBlank()) ? null : topic.trim();

        String ext = extension(filename).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            log.warn("upload() | rejected: unsupported extension={}", ext);
            redirectAttrs.addAttribute("error",
                    "Unsupported file type '" + ext + "'. Allowed: pdf, docx, txt, md.");
            return "redirect:/admin/documents";
        }

        if (file.getSize() > MAX_BYTES) {
            log.warn("upload() | rejected: file too large, size={}", file.getSize());
            redirectAttrs.addAttribute("error",
                    "File exceeds maximum size of 50 MB.");
            return "redirect:/admin/documents";
        }

        Path savedPath;
        try {
            savedPath = saveToUploadDir(file, filename);
        } catch (IOException e) {
            log.error("upload() | disk save failed: {}", e.getMessage());
            redirectAttrs.addAttribute("error", "Failed to save file: " + e.getMessage());
            return "redirect:/admin/documents";
        }

        try {
            DocumentRecord result = uploadService.uploadAndIngest(savedPath, filename, effectiveSourceLabel, effectiveTopic);
            if (result.status() == DocumentStatus.FAILED) {
                log.warn("upload() | upload failed docId={}, filename={}, errorMessage={}",
                        result.docId(), filename, result.errorMessage());
                redirectAttrs.addAttribute("error",
                        "'" + filename + "' upload failed: " + result.errorMessage());
            } else {
                log.info("upload() | upload succeeded docId={}, filename={}, status={}",
                        result.docId(), filename, result.status());
                redirectAttrs.addAttribute("message",
                        "'" + filename + "' uploaded and ingested successfully (" + result.chunkCount() + " chunks).");
                // Vector-store chunks are keyed by the sanitized disk filename (see
                // DocumentIngestionService.ingestFile()), not the raw browser filename —
                // the verify-search filter must use the same value chunks were stored with.
                redirectAttrs.addAttribute("uploadedFile", savedPath.getFileName().toString());
            }
        } catch (Exception e) {
            log.error("upload() | ingestion failed for file={}: {}", filename, e.getMessage());
            redirectAttrs.addAttribute("error", "Ingestion failed: " + e.getMessage());
        }

        log.debug("upload() | return=redirect:/admin/documents");
        return "redirect:/admin/documents";
    }

    /**
     * Deletes one or more documents — from the vector store, the wiki (if a
     * page was compiled), and the Postgres document record — via
     * {@link DocumentDeletionService}. The browser confirms with the admin
     * before submitting this form; the server performs no confirmation step
     * of its own.
     *
     * @param docIds        IDs of the documents to delete, from the checked row
     *                      checkboxes; redirects with an error if none were selected.
     * @param redirectAttrs Spring MVC redirect attributes for flash messages.
     * @return Redirect to {@code GET /admin/documents}.
     */
    @PostMapping("/delete")
    public String delete(@RequestParam(value = "docIds", required = false) List<String> docIds,
                         RedirectAttributes redirectAttrs) {
        log.debug("delete() | docIds={}", docIds);

        if (docIds == null || docIds.isEmpty()) {
            log.warn("delete() | rejected: no documents selected");
            redirectAttrs.addAttribute("error", "No documents selected to delete.");
            log.debug("delete() | return=redirect:/admin/documents");
            return "redirect:/admin/documents";
        }

        for (String docId : docIds) {
            deletionService.deleteDocument(docId);
        }

        log.info("delete() | deleted {} document(s)", docIds.size());
        redirectAttrs.addAttribute("message", docIds.size() + " document(s) deleted.");
        log.debug("delete() | return=redirect:/admin/documents");
        return "redirect:/admin/documents";
    }

    /**
     * Catches uploads that exceed {@code spring.servlet.multipart.max-file-size}
     * (50 MB) at the servlet-container level, before {@link #upload} ever runs.
     * Without this handler the browser would see a raw container 413 page
     * instead of the same friendly error redirect used elsewhere in this
     * controller.
     *
     * @param ex            The container-level size violation.
     * @param redirectAttrs Spring MVC redirect attributes for flash messages.
     * @return Redirect to {@code GET /admin/documents}.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex, RedirectAttributes redirectAttrs) {
        log.warn("handleMaxUploadSizeExceeded() | rejected: file exceeds container limit: {}", ex.getMessage());
        redirectAttrs.addAttribute("error", "File exceeds maximum size of 50 MB.");
        log.debug("handleMaxUploadSizeExceeded() | return=redirect:/admin/documents");
        return "redirect:/admin/documents";
    }

    /**
     * Runs a vector-store similarity search scoped to a single uploaded file's
     * chunks, so an admin can confirm the file's content was actually ingested.
     *
     * @param sourceFile Sanitized disk filename to scope the search to (as echoed
     *                   back by {@link #library} via the {@code uploadedFile} flash
     *                   attribute after a successful upload).
     * @param query      Free-text query to search for within that file's chunks.
     * @return Matching chunks ordered by similarity score, descending; empty if
     *         nothing matches.
     */
    @GetMapping("/verify-search")
    @ResponseBody
    public List<DocumentChunkMatch> verifySearch(@RequestParam String sourceFile,
                                                  @RequestParam String query) {
        log.debug("verifySearch() | sourceFile={}, query={}", sourceFile, query);

        List<DocumentChunkMatch> result = chunkSearchPort.searchChunks(query, sourceFile, VERIFY_SEARCH_TOP_K);

        log.debug("verifySearch() | return={} matches", result.size());
        return result;
    }

    /**
     * Re-runs the same scoped chunk search as {@link #verifySearch}, wraps the
     * matching chunks as synthetic {@link NewsArticle}s, and feeds them to the
     * {@link AiSearchPort} for the requested model — reusing the same synthesis
     * machinery that powers {@code /research/ai-search}, scoped to only this
     * document's retrieved chunks.
     *
     * @param sourceFile Sanitized disk filename to scope the search to.
     * @param query      Free-text query to search for within that file's chunks.
     * @param modelName  Human-readable model name (e.g. "Claude", "GPT") matching
     *                   {@link AiSearchPort#modelName()} of an available port.
     * @return The model's synthesis, or a "Model not currently available." stub
     *         if the requested model is unavailable or synthesis fails; a stub
     *         with an empty summary if no chunks matched the query.
     */
    @PostMapping("/verify-ask")
    @ResponseBody
    public AiSearchSynthesis verifyAsk(@RequestParam String sourceFile,
                                        @RequestParam String query,
                                        @RequestParam String modelName) {
        log.debug("verifyAsk() | sourceFile={}, query={}, modelName={}", sourceFile, query, modelName);

        List<DocumentChunkMatch> chunks = chunkSearchPort.searchChunks(query, sourceFile, VERIFY_SEARCH_TOP_K);
        if (chunks.isEmpty()) {
            AiSearchSynthesis empty = new AiSearchSynthesis(
                    modelName, "No matching chunks found for this query — nothing to ask the model about.",
                    Collections.emptyList(), Instant.now());
            log.debug("verifyAsk() | return={} (no chunks)", empty);
            return empty;
        }

        List<NewsArticle> pseudoArticles = new ArrayList<>();
        for (DocumentChunkMatch chunk : chunks) {
            pseudoArticles.add(toPseudoArticle(chunk));
        }

        AiSearchPort port = null;
        for (AiSearchPort candidate : aiSearchPorts) {
            if (candidate.isAvailable() && candidate.modelName().equalsIgnoreCase(modelName)) {
                port = candidate;
                break;
            }
        }

        if (port == null) {
            AiSearchSynthesis unavailable = new AiSearchSynthesis(
                    modelName, "Model not currently available.", Collections.emptyList(), Instant.now());
            log.warn("verifyAsk() | requested model '{}' not available", modelName);
            log.debug("verifyAsk() | return={} (model unavailable)", unavailable);
            return unavailable;
        }

        AiSearchSynthesis result;
        try {
            result = port.synthesize(query, pseudoArticles);
            if (result == null) {
                // NO_MATCH — the model judged the retrieved chunks not relevant to the query.
                result = new AiSearchSynthesis(
                        modelName, "The model reported these chunks as not relevant to the query.",
                        Collections.emptyList(), Instant.now());
            }
        } catch (Exception e) {
            log.error("verifyAsk() | synthesis failed for model '{}': {}", modelName, e.getMessage(), e);
            result = new AiSearchSynthesis(
                    modelName, "Model not currently available.", Collections.emptyList(), Instant.now());
        }

        log.debug("verifyAsk() | return={}", result);
        return result;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private List<ModelInfo> availableModels() {
        log.debug("availableModels() | aiSearchPortCount={}", aiSearchPorts.size());
        List<ModelInfo> result = new ArrayList<>();
        for (AiSearchPort port : aiSearchPorts) {
            if (port.isAvailable() && !UNRELIABLE_MODELS.contains(port.modelName())) {
                result.add(new ModelInfo(port.modelName(), port.modelId()));
            }
        }
        log.debug("availableModels() | return={}", result);
        return result;
    }

    private NewsArticle toPseudoArticle(DocumentChunkMatch chunk) {
        log.debug("toPseudoArticle() | chunkId={}, chunkIndex={}", chunk.chunkId(), chunk.chunkIndex());
        String label = chunk.sourceLabel() != null ? chunk.sourceLabel() : chunk.sourceFile();
        NewsArticle result = new NewsArticle(
                chunk.chunkId(),
                label + " — Chunk #" + chunk.chunkIndex(),
                URI.create("https://app.bigskylabs.ai/admin/documents"),
                chunk.content(),
                "Document Verification", null, null,
                label,
                "ACADEMIC",
                0.85,
                Instant.now()
        );
        log.debug("toPseudoArticle() | return={}", result.articleId());
        return result;
    }

    private Path saveToUploadDir(MultipartFile file, String filename) throws IOException {
        log.debug("saveToUploadDir() | filename={}, uploadDir={}", filename, uploadDir);
        String subDir = UUID.randomUUID().toString();
        Path destDir = Paths.get(uploadDir, subDir);
        Files.createDirectories(destDir);
        Path dest = destDir.resolve(sanitizeFilename(filename));
        file.transferTo(dest.toFile());
        log.debug("saveToUploadDir() | return={}", dest);
        return dest;
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(dot + 1) : "";
    }

    /** Strips path traversal characters from the original filename. */
    private String sanitizeFilename(String filename) {
        return FilenameSanitizer.sanitize(filename);
    }
}
