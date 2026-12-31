package com.wgblackmon.aihealthcare.web.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the {@code wiki://pages/{slug}} MCP resource handler.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-30
 * @updated 2026-12-30
 */
@ExtendWith(MockitoExtension.class)
class AiHealthcareMcpResourceHandlersTest {

    @Mock WikiQueryPort wikiQueryPort;
    private final ObjectMapper mapper = new ObjectMapper();
    private AiHealthcareMcpResourceHandlers handlers;

    @BeforeEach
    void setUp() {
        handlers = new AiHealthcareMcpResourceHandlers(wikiQueryPort, mapper);
    }

    private static WikiPage page(String content) {
        return new WikiPage("fda-ai-guidance", "FDA AI Guidance", WikiPageType.OVERVIEW,
                List.of("fda", "ai"), content, List.of(), List.of("other-page"),
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-02T00:00:00Z"), 3);
    }

    @Test
    void templateAdvertisesWikiPageUri() {
        var t = AiHealthcareMcpResourceHandlers.templates();
        assertThat(t).hasSize(1);
        assertThat(t.get(0).uriTemplate()).isEqualTo("wiki://pages/{slug}");
        assertThat(t.get(0).mimeType()).isEqualTo("application/json");
    }

    @Test
    void readsPageAsFreeViewJson() throws Exception {
        when(wikiQueryPort.getPage("fda-ai-guidance")).thenReturn(page("# Heading\nSome **bold** text."));
        var res = handlers.readWikiPage(new McpSchema.ReadResourceRequest("wiki://pages/fda-ai-guidance"));

        var c = (McpSchema.TextResourceContents) res.contents().get(0);
        assertThat(c.uri()).isEqualTo("wiki://pages/fda-ai-guidance");
        JsonNode n = mapper.readTree(c.text());
        assertThat(n.get("title").asText()).isEqualTo("FDA AI Guidance");
        assertThat(n.get("preview").asText()).isEqualTo("Heading Some bold text.");
        assertThat(n.get("revision").asInt()).isEqualTo(3);
        assertThat(n.get("webPath").asText()).isEqualTo("/wiki/fda-ai-guidance");
        assertThat(n.has("sources")).isFalse();
        assertThat(n.has("contentMarkdown")).isFalse();
        assertThat(n.has("relatedSlugs")).isFalse();
    }

    @Test
    void longContentIsCappedAtPreviewLength() throws Exception {
        when(wikiQueryPort.getPage("fda-ai-guidance")).thenReturn(page("word ".repeat(2000)));
        var res = handlers.readWikiPage(new McpSchema.ReadResourceRequest("wiki://pages/fda-ai-guidance"));
        var c = (McpSchema.TextResourceContents) res.contents().get(0);
        String preview = mapper.readTree(c.text()).get("preview").asText();
        assertThat(preview.length()).isLessThanOrEqualTo(AiHealthcareMcpResourceHandlers.FREE_PREVIEW_CHARS + 1);
        assertThat(preview).endsWith("…");
    }

    @Test
    void nullContentGivesEmptyPreview() {
        assertThat(AiHealthcareMcpResourceHandlers.preview(null)).isEmpty();
    }

    @Test
    void unknownSlugIsResourceNotFound() {
        when(wikiQueryPort.getPage("missing-page")).thenReturn(null);
        assertThatThrownBy(() -> handlers.readWikiPage(new McpSchema.ReadResourceRequest("wiki://pages/missing-page")))
                .isInstanceOfSatisfying(McpError.class, e ->
                        assertThat(e.getJsonRpcError().code()).isEqualTo(McpSchema.ErrorCodes.RESOURCE_NOT_FOUND));
    }

    @Test
    void badSlugIsRejectedWithoutTouchingTheStore() {
        for (String uri : List.of("wiki://pages/Bad_Slug", "wiki://pages/", "wiki://pages/../x", "other://pages/a")) {
            assertThatThrownBy(() -> handlers.readWikiPage(new McpSchema.ReadResourceRequest(uri)))
                    .isInstanceOfSatisfying(McpError.class, e ->
                            assertThat(e.getJsonRpcError().code()).isEqualTo(McpSchema.ErrorCodes.INVALID_PARAMS));
        }
        verifyNoInteractions(wikiQueryPort);
    }
}
