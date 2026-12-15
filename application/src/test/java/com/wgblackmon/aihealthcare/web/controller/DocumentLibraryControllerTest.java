package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AiSearchSynthesis;
import com.wgblackmon.aihealthcare.domain.model.DocumentChunkMatch;
import com.wgblackmon.aihealthcare.domain.model.DocumentRecord;
import com.wgblackmon.aihealthcare.domain.model.DocumentStatus;
import com.wgblackmon.aihealthcare.domain.port.outbound.AiSearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentLibraryPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentVectorSearchPort;
import com.wgblackmon.aihealthcare.domain.service.DocumentDeletionService;
import com.wgblackmon.aihealthcare.domain.service.DocumentUploadService;
import com.wgblackmon.aihealthcare.infrastructure.config.NewsTopicProperties;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc tests for {@link DocumentLibraryController}.
 *
 * <p>Covers GET library listing, POST upload happy path (pdf/txt/docx/md), POST
 * zero-chunk PDF failure (scanned/image-only guard), POST invalid extension,
 * POST oversized file guard, POST blank source label (defaults to "Unspecified"),
 * POST blank topic (passes null through, skipping wiki grouping), POST delete
 * (single/multiple/none-selected), redirect after success, unauthenticated access
 * redirect, and admin-only access.
 *
 * @author  Bill Blackmon
 * @version 1.4
 * @since   2026-08-25
 * @updated 2026-12-15
 */
@Import(SecurityConfig.class)
@WebMvcTest(DocumentLibraryController.class)
@TestPropertySource(properties = "aihealthcare.documents.upload-dir=/tmp/aihealthcare-test")
class DocumentLibraryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentUploadService uploadService;

    @MockitoBean
    private DocumentDeletionService deletionService;

    @MockitoBean
    private DocumentLibraryPort documentLibraryPort;

    @MockitoBean
    private DocumentVectorSearchPort chunkSearchPort;

    @MockitoBean
    private AiSearchPort aiSearchPort;

    @MockitoBean
    private AppUserPort appUserPort;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private NewsArticleRepository articleRepository;

    @MockitoBean
    private NewsTopicProperties newsTopicProperties;

    private DocumentRecord sampleRecord() {
        return new DocumentRecord(
                "doc-1", "research.pdf", "Dr Smith", "AI Healthcare Legal", null, null, Instant.now(),
                42, "ai-drug-discovery", DocumentStatus.WIKI_COMPILED, null);
    }

    @Test
    @DisplayName("GET /admin/documents renders library page with documents")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_rendersPage() throws Exception {
        when(documentLibraryPort.findAll()).thenReturn(List.of(sampleRecord()));

        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isOk())
                .andExpect(view().name("document-library"))
                .andExpect(model().attributeExists("documents"))
                .andExpect(model().attribute("documentCount", 1));
    }

    @Test
    @DisplayName("GET /admin/documents with no documents shows empty list")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_emptyList() throws Exception {
        when(documentLibraryPort.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("documentCount", 0));
    }

    @Test
    @DisplayName("POST upload with valid TXT redirects to list with success message")
    @WithMockUser(roles = "ADMIN")
    void postUpload_validTxt_redirectsWithSuccess() throws Exception {
        DocumentRecord rec = sampleRecord();
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), anyString())).thenReturn(rec);

        MockMultipartFile file = new MockMultipartFile(
                "file", "study.txt", MediaType.TEXT_PLAIN_VALUE,
                "Plain text content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith — 2026 Study")
                        .param("topic", "AI Healthcare Legal")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));
    }

    @Test
    @DisplayName("POST upload with valid PDF redirects to list with success message")
    @WithMockUser(roles = "ADMIN")
    void postUpload_validPdf_redirectsWithSuccess() throws Exception {
        DocumentRecord rec = sampleRecord();
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), anyString())).thenReturn(rec);

        MockMultipartFile file = new MockMultipartFile(
                "file", "study.pdf", MediaType.APPLICATION_PDF_VALUE,
                "PDF content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith — 2026 Study")
                        .param("topic", "AI Healthcare Legal")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));
    }

    @Test
    @DisplayName("POST upload with scanned/image-only PDF (zero chunks) redirects with error")
    @WithMockUser(roles = "ADMIN")
    void postUpload_pdfZeroChunks_redirectsWithError() throws Exception {
        DocumentRecord failed = new DocumentRecord(
                "doc-3", "scanned.pdf", "Dr Smith", "AI Healthcare Legal", null, null, Instant.now(),
                0, null, DocumentStatus.FAILED,
                "No extractable text found in 'scanned.pdf' — it may be a scanned/image-only PDF, empty, or corrupted.");
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), anyString())).thenReturn(failed);

        MockMultipartFile file = new MockMultipartFile(
                "file", "scanned.pdf", MediaType.APPLICATION_PDF_VALUE,
                "PDF content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith — 2026 Study")
                        .param("topic", "AI Healthcare Legal")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?error=*"));
    }

    @Test
    @DisplayName("POST upload where service reports FAILED status redirects with error, not success")
    @WithMockUser(roles = "ADMIN")
    void postUpload_serviceReturnsFailedStatus_redirectsWithError() throws Exception {
        DocumentRecord failed = new DocumentRecord(
                "doc-2", "study.pdf", "Dr Smith", "AI Healthcare Legal", null, null, Instant.now(),
                0, null, DocumentStatus.FAILED, "vector store unavailable");
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), anyString())).thenReturn(failed);

        MockMultipartFile file = new MockMultipartFile(
                "file", "study.pdf", MediaType.APPLICATION_PDF_VALUE,
                "PDF content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith — 2026 Study")
                        .param("topic", "AI Healthcare Legal")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?error=*"));
    }

    @Test
    @DisplayName("handleMaxUploadSizeExceeded redirects with a friendly error, not a raw 413")
    void handleMaxUploadSizeExceeded_redirectsWithError() {
        DocumentLibraryController controller =
                new DocumentLibraryController(uploadService, deletionService, documentLibraryPort, chunkSearchPort,
                        List.of(aiSearchPort), newsTopicProperties, "/tmp/aihealthcare-test");
        RedirectAttributesModelMap redirectAttrs = new RedirectAttributesModelMap();

        String view = controller.handleMaxUploadSizeExceeded(
                new MaxUploadSizeExceededException(52_428_800L), redirectAttrs);

        assertThat(view).isEqualTo("redirect:/admin/documents");
        assertThat(redirectAttrs)
                .containsEntry("error", "File exceeds maximum size of 50 MB.");
    }

    @Test
    @DisplayName("POST upload with unsupported extension redirects with error")
    @WithMockUser(roles = "ADMIN")
    void postUpload_unsupportedExtension_redirectsWithError() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "image.png", "image/png",
                "PNG content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Some Label")
                        .param("topic", "General AI Healthcare News")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?error=*"));
    }

    @Test
    @DisplayName("POST upload with blank source label defaults to 'Unspecified' and proceeds")
    @WithMockUser(roles = "ADMIN")
    void postUpload_blankSourceLabel_defaultsToUnspecified() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "paper.pdf", MediaType.APPLICATION_PDF_VALUE,
                "content".getBytes());
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), any()))
                .thenReturn(new DocumentRecord("doc-1", "paper.pdf", "Unspecified", "General AI Healthcare News",
                        null, null, Instant.now(), 3, null, DocumentStatus.INDEXED, null));

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "  ")
                        .param("topic", "General AI Healthcare News")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));

        verify(uploadService).uploadAndIngest(any(), eq("paper.pdf"), eq("Unspecified"), eq("General AI Healthcare News"));
    }

    @Test
    @DisplayName("POST upload with blank topic passes null topic through (skips wiki grouping)")
    @WithMockUser(roles = "ADMIN")
    void postUpload_blankTopic_passesNullTopic() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "paper.pdf", MediaType.APPLICATION_PDF_VALUE,
                "content".getBytes());
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), any()))
                .thenReturn(new DocumentRecord("doc-1", "paper.pdf", "Dr Smith", null,
                        null, null, Instant.now(), 3, null, DocumentStatus.INDEXED, null));

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith")
                        .param("topic", "  ")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));

        verify(uploadService).uploadAndIngest(any(), eq("paper.pdf"), eq("Dr Smith"), isNull());
    }

    @Test
    @DisplayName("POST upload with empty file redirects with error")
    @WithMockUser(roles = "ADMIN")
    void postUpload_emptyFile_redirectsWithError() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.pdf", MediaType.APPLICATION_PDF_VALUE,
                new byte[0]);

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Label")
                        .param("topic", "General AI Healthcare News")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?error=*"));
    }

    @Test
    @DisplayName("GET /admin/documents as non-admin USER returns 403")
    @WithMockUser(roles = "USER")
    void getLibrary_nonAdmin_returns403() throws Exception {
        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /admin/documents unauthenticated redirects to login")
    void getLibrary_unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("Library page shows wiki link when wikiPageSlug is present")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_documentWithWikiSlug_showsInModel() throws Exception {
        DocumentRecord rec = sampleRecord();
        when(documentLibraryPort.findAll()).thenReturn(List.of(rec));

        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("uploadedAtMap"));
    }

    @Test
    @DisplayName("POST upload success redirect includes uploadedFile flash attribute")
    @WithMockUser(roles = "ADMIN")
    void postUpload_success_includesUploadedFileAttribute() throws Exception {
        DocumentRecord rec = sampleRecord();
        when(uploadService.uploadAndIngest(any(), anyString(), anyString(), anyString())).thenReturn(rec);

        MockMultipartFile file = new MockMultipartFile(
                "file", "study.txt", MediaType.TEXT_PLAIN_VALUE,
                "Plain text content".getBytes());

        mockMvc.perform(multipart("/admin/documents/upload")
                        .file(file)
                        .param("sourceLabel", "Dr Smith — 2026 Study")
                        .param("topic", "AI Healthcare Legal")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*&uploadedFile=*"));
    }

    @Test
    @DisplayName("GET /admin/documents with uploadedFile param exposes it in the model")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_withUploadedFileParam_exposesInModel() throws Exception {
        when(documentLibraryPort.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/admin/documents").param("uploadedFile", "study.txt"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("uploadedFile", "study.txt"));
    }

    @Test
    @DisplayName("GET /admin/documents/verify-search returns matching chunks as JSON")
    @WithMockUser(roles = "ADMIN")
    void verifySearch_returnsMatchesAsJson() throws Exception {
        DocumentChunkMatch match = new DocumentChunkMatch(
                "chunk-1", "relevant content", "study.txt", "Dr Smith", 0, 0.88);
        when(chunkSearchPort.searchChunks(eq("some phrase"), eq("study.txt"), eq(10)))
                .thenReturn(List.of(match));

        mockMvc.perform(get("/admin/documents/verify-search")
                        .param("sourceFile", "study.txt")
                        .param("query", "some phrase"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$[0].chunkId").value("chunk-1"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$[0].content").value("relevant content"));
    }

    @Test
    @DisplayName("GET /admin/documents/verify-search as non-admin USER returns 403")
    @WithMockUser(roles = "USER")
    void verifySearch_nonAdmin_returns403() throws Exception {
        mockMvc.perform(get("/admin/documents/verify-search")
                        .param("sourceFile", "study.txt")
                        .param("query", "phrase"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /admin/documents/verify-ask synthesizes an answer from matching chunks")
    @WithMockUser(roles = "ADMIN")
    void verifyAsk_returnsSynthesisAsJson() throws Exception {
        DocumentChunkMatch match = new DocumentChunkMatch(
                "chunk-1", "relevant content", "study.txt", "Dr Smith", 0, 0.88);
        when(chunkSearchPort.searchChunks(eq("some phrase"), eq("study.txt"), eq(10)))
                .thenReturn(List.of(match));
        when(aiSearchPort.isAvailable()).thenReturn(true);
        when(aiSearchPort.modelName()).thenReturn("Claude");
        when(aiSearchPort.synthesize(eq("some phrase"), any()))
                .thenReturn(new AiSearchSynthesis("Claude", "Summary text", List.of("finding 1"), Instant.now()));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/admin/documents/verify-ask")
                        .param("sourceFile", "study.txt")
                        .param("query", "some phrase")
                        .param("modelName", "Claude")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.modelName").value("Claude"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.summary").value("Summary text"));
    }

    @Test
    @DisplayName("POST /admin/documents/verify-ask when the model reports NO_MATCH (null) returns a stub, not an empty body")
    @WithMockUser(roles = "ADMIN")
    void verifyAsk_modelReturnsNull_returnsStubNotEmptyBody() throws Exception {
        DocumentChunkMatch match = new DocumentChunkMatch(
                "chunk-1", "relevant content", "study.txt", "Dr Smith", 0, 0.88);
        when(chunkSearchPort.searchChunks(eq("some phrase"), eq("study.txt"), eq(10)))
                .thenReturn(List.of(match));
        when(aiSearchPort.isAvailable()).thenReturn(true);
        when(aiSearchPort.modelName()).thenReturn("GPT");
        when(aiSearchPort.synthesize(eq("some phrase"), any())).thenReturn(null);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/admin/documents/verify-ask")
                        .param("sourceFile", "study.txt")
                        .param("query", "some phrase")
                        .param("modelName", "GPT")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.modelName").value("GPT"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.summary").value("The model reported these chunks as not relevant to the query."));
    }

    @Test
    @DisplayName("POST /admin/documents/verify-ask with no matching chunks skips the LLM call")
    @WithMockUser(roles = "ADMIN")
    void verifyAsk_noChunks_returnsEmptyStubWithoutCallingModel() throws Exception {
        when(chunkSearchPort.searchChunks(eq("nothing"), eq("study.txt"), eq(10)))
                .thenReturn(List.of());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/admin/documents/verify-ask")
                        .param("sourceFile", "study.txt")
                        .param("query", "nothing")
                        .param("modelName", "Claude")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.keyFindings").isEmpty());

        org.mockito.Mockito.verifyNoInteractions(aiSearchPort);
    }

    @Test
    @DisplayName("POST /admin/documents/verify-ask with unavailable model returns a stub, not an error")
    @WithMockUser(roles = "ADMIN")
    void verifyAsk_modelUnavailable_returnsStub() throws Exception {
        DocumentChunkMatch match = new DocumentChunkMatch(
                "chunk-1", "relevant content", "study.txt", "Dr Smith", 0, 0.88);
        when(chunkSearchPort.searchChunks(eq("phrase"), eq("study.txt"), eq(10)))
                .thenReturn(List.of(match));
        when(aiSearchPort.isAvailable()).thenReturn(false);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/admin/documents/verify-ask")
                        .param("sourceFile", "study.txt")
                        .param("query", "phrase")
                        .param("modelName", "Claude")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.summary").value("Model not currently available."));
    }

    @Test
    @DisplayName("POST /admin/documents/verify-ask as non-admin USER returns 403")
    @WithMockUser(roles = "USER")
    void verifyAsk_nonAdmin_returns403() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/admin/documents/verify-ask")
                        .param("sourceFile", "study.txt")
                        .param("query", "phrase")
                        .param("modelName", "Claude")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /admin/documents exposes availableModels and defaultAskModel in the model")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_exposesAvailableModelsAndDefault() throws Exception {
        when(documentLibraryPort.findAll()).thenReturn(List.of());
        when(aiSearchPort.isAvailable()).thenReturn(true);
        when(aiSearchPort.modelName()).thenReturn("Claude");
        when(aiSearchPort.modelId()).thenReturn("claude-sonnet-5-5");

        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("availableModels"))
                .andExpect(model().attribute("defaultAskModel", "Claude"));
    }

    @Test
    @DisplayName("GET /admin/documents hides unreliable models (GPT, Gemini, Perplexity, Amazon/AWS) from availableModels even when available")
    @WithMockUser(roles = "ADMIN")
    void getLibrary_hidesUnreliableModelsFromAvailableModels() throws Exception {
        when(documentLibraryPort.findAll()).thenReturn(List.of());
        when(aiSearchPort.isAvailable()).thenReturn(true);
        when(aiSearchPort.modelName()).thenReturn("GPT");
        when(aiSearchPort.modelId()).thenReturn("gpt-5");

        mockMvc.perform(get("/admin/documents"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("availableModels", List.of()));
    }

    @Test
    @DisplayName("POST /admin/documents/delete with one docId deletes it and redirects with message")
    @WithMockUser(roles = "ADMIN")
    void postDelete_singleDocId_deletesAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/documents/delete")
                        .param("docIds", "doc-1")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));

        verify(deletionService).deleteDocument("doc-1");
    }

    @Test
    @DisplayName("POST /admin/documents/delete with multiple docIds deletes each one")
    @WithMockUser(roles = "ADMIN")
    void postDelete_multipleDocIds_deletesEachOne() throws Exception {
        mockMvc.perform(post("/admin/documents/delete")
                        .param("docIds", "doc-1", "doc-2", "doc-3")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?message=*"));

        verify(deletionService).deleteDocument("doc-1");
        verify(deletionService).deleteDocument("doc-2");
        verify(deletionService).deleteDocument("doc-3");
    }

    @Test
    @DisplayName("POST /admin/documents/delete with no docIds redirects with error and deletes nothing")
    @WithMockUser(roles = "ADMIN")
    void postDelete_noDocIds_redirectsWithError() throws Exception {
        mockMvc.perform(post("/admin/documents/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/documents?error=*"));

        org.mockito.Mockito.verifyNoInteractions(deletionService);
    }

    @Test
    @DisplayName("POST /admin/documents/delete as non-admin USER returns 403")
    @WithMockUser(roles = "USER")
    void postDelete_nonAdmin_returns403() throws Exception {
        mockMvc.perform(post("/admin/documents/delete")
                        .param("docIds", "doc-1")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }
}
