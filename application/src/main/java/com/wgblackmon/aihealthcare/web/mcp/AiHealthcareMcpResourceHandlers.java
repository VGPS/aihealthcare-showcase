package com.wgblackmon.aihealthcare.web.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Handlers for the AIHealthcare MCP server resources.
 *
 * <p>Tools (see {@link AiHealthcareMcpToolHandlers}) are actions the model decides to run.
 * Resources are read-only data the application exposes by URI, so a client can fetch one
 * known item directly. This class currently serves one templated resource,
 * {@code wiki://pages/{slug}}: the single wiki page behind {@code /wiki/{slug}}.
 * {@code search_wiki} only returns a 500-character excerpt, so this fills the
 * "fetch one page by id" gap.
 *
 * <p>The MCP endpoint needs no login, so a resource returns no more than the FREE view of the
 * website: metadata plus the same plain-text preview (about 1,500 characters) shown to anonymous
 * visitors. Sources, contradictions, related pages and the full markdown stay on the website for
 * signed-in SUBSCRIBER/DEMO users.
 *
 * <p>To add another resource: add a URI template constant and a {@code read...} method here, then
 * register both in {@code McpServerConfig} (the template via {@link #templates()}'s pattern).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-30
 * @updated 2026-12-30
 */
@Slf4j
@Component
public class AiHealthcareMcpResourceHandlers {

    /** URI template for one wiki page. */
    public static final String WIKI_PAGE_TEMPLATE = "wiki://pages/{slug}";
    static final String WIKI_PAGE_PREFIX = "wiki://pages/";
    /** Same as the preview length in WikiController. */
    static final int FREE_PREVIEW_CHARS = 1500;
    private static final String SLUG_PATTERN = "^[a-z0-9]+(-[a-z0-9]+)*$";

    private final WikiQueryPort wikiQueryPort;
    private final ObjectMapper objectMapper;

    public AiHealthcareMcpResourceHandlers(WikiQueryPort wikiQueryPort, ObjectMapper objectMapper) {
        this.wikiQueryPort = wikiQueryPort;
        this.objectMapper  = objectMapper;
    }

    /** Resource template definitions served by this class. */
    public static List<McpSchema.ResourceTemplate> templates() {
        return List.of(McpSchema.ResourceTemplate.builder()
                .uriTemplate(WIKI_PAGE_TEMPLATE)
                .name("wiki_page")
                .title("Wiki page")
                .description("One page of the AIHealthcare LLM-compiled knowledge base, by slug "
                        + "(slugs come from the search_wiki tool). Returns title, type, tags, "
                        + "revision, faithfulness status and a preview of about 1,500 characters. "
                        + "Full text and sources are on the website for signed-in members.")
                .mimeType("application/json")
                .build());
    }

    /**
     * Reads {@code wiki://pages/{slug}}.
     *
     * @throws McpError with code RESOURCE_NOT_FOUND for an unknown slug, or INVALID_PARAMS for a bad URI
     */
    public McpSchema.ReadResourceResult readWikiPage(McpSchema.ReadResourceRequest req) {
        log.debug("readWikiPage() | uri={}", req.uri());
        String uri = req.uri();
        if (uri == null || !uri.startsWith(WIKI_PAGE_PREFIX)) {
            throw invalid("Expected a URI like " + WIKI_PAGE_TEMPLATE);
        }
        String slug = uri.substring(WIKI_PAGE_PREFIX.length());
        if (!slug.matches(SLUG_PATTERN)) {
            throw invalid("Slug must be lower-case kebab-case, e.g. fda-ai-guidance");
        }
        WikiPage page = wikiQueryPort.getPage(slug);
        if (page == null) {
            log.debug("readWikiPage() | return=not found slug={}", slug);
            throw McpError.RESOURCE_NOT_FOUND.apply(uri);
        }
        McpSchema.ReadResourceResult result = new McpSchema.ReadResourceResult(List.of(
                new McpSchema.TextResourceContents(uri, "application/json", toJson(page))));
        log.debug("readWikiPage() | return=slug {}", slug);
        return result;
    }

    /** Builds the FREE-view JSON for a page. */
    String toJson(WikiPage page) {
        log.debug("toJson() | slug={}", page.slug());
        ObjectNode n = objectMapper.createObjectNode();
        n.put("slug", page.slug());
        n.put("title", page.title());
        n.put("type", String.valueOf(page.pageType()));
        var tags = n.putArray("tags");
        if (page.tags() != null) {
            page.tags().forEach(tags::add);
        }
        n.put("revision", page.revision());
        n.put("faithfulnessStatus", String.valueOf(page.faithfulnessStatus()));
        n.put("updatedAt", page.updatedAt() == null ? null : page.updatedAt().toString());
        n.put("preview", preview(page.contentMarkdown()));
        n.put("webPath", "/wiki/" + page.slug());
        n.put("note", "Preview only. Full text, sources and contradictions are on the website for signed-in members.");
        try {
            String json = objectMapper.writeValueAsString(n);
            log.debug("toJson() | return={} chars", json.length());
            return json;
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialise wiki page " + page.slug(), e);
        }
    }

    /** Plain text, markdown markers stripped, capped like the anonymous website preview. */
    static String preview(String markdown) {
        if (markdown == null) {
            return "";
        }
        String plain = markdown.replaceAll("(?s)#+ |\\*\\*?|`|\\[([^]]+)]\\([^)]+\\)", "$1")
                .replaceAll("\\s+", " ").trim();
        if (plain.length() <= FREE_PREVIEW_CHARS) {
            return plain;
        }
        int cut = plain.lastIndexOf(' ', FREE_PREVIEW_CHARS);
        return plain.substring(0, cut > 0 ? cut : FREE_PREVIEW_CHARS) + "…";
    }

    private static McpError invalid(String message) {
        return McpError.builder(McpSchema.ErrorCodes.INVALID_PARAMS).message(message).build();
    }
}
