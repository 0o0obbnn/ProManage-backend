package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.service.IDocumentPreviewService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Document preview service implementation.
 * <p>
 * Renders text-backed content types to HTML for preview:
 * <ul>
 *   <li>markdown - basic markdown-to-HTML conversion</li>
 *   <li>html / rich_text - returned as-is</li>
 *   <li>text - wrapped in pre tags</li>
 * </ul>
 * Binary content types return an explicit unsupported result.
 * </p>
 */
@Slf4j
@Service
public class DocumentPreviewServiceImpl implements IDocumentPreviewService {

    private static final String PREVIEW_TYPE_HTML = "HTML";

    private static final Set<String> TEXT_CONTENT_TYPES = Set.of(
            "markdown", "html", "rich_text", "text"
    );

    private static final Set<String> BINARY_MIME_PREFIXES = Set.of(
            "application/pdf",
            "application/zip",
            "application/x-rar",
            "application/vnd.",
            "image/",
            "video/",
            "audio/"
    );

    private static final Pattern HEADINGS = Pattern.compile("(?m)^(#{1,6})\\s+(.+)$");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("\\*(.+?)\\*");
    private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern LINKS = Pattern.compile("\\[(.+?)]\\((.+?)\\)");
    private static final Pattern UNORDERED_LIST = Pattern.compile("(?m)^[\\s]*[-*+]\\s+(.+)$");
    private static final Pattern ORDERED_LIST = Pattern.compile("(?m)^[\\s]*\\d+\\.\\s+(.+)$");
    private static final Pattern PARAGRAPH_BREAKS = Pattern.compile("\\n\\n+");

    @Override
    public PreviewResult preview(Document document) {
        if (document == null || document.getId() == null) {
            return PreviewResult.unsupported(null, "Document is null or missing ID");
        }

        String contentType = normalizeContentType(document.getContentType());

        if (!isSupportedContent(contentType)) {
            String reason = buildUnsupportedReason(document.getContentType());
            return PreviewResult.unsupported(document.getId(), reason);
        }

        String content = document.getContent();
        if (content == null || content.isBlank()) {
            return PreviewResult.supported(document.getId(), PREVIEW_TYPE_HTML, "");
        }

        String html = switch (contentType) {
            case "markdown" -> convertMarkdownToHtml(content);
            case "html", "rich_text" -> content;
            case "text" -> wrapInPre(content);
            default -> wrapInPre(content);
        };

        return PreviewResult.supported(document.getId(), PREVIEW_TYPE_HTML, html);
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "";
        }
        String lower = contentType.toLowerCase().trim();
        // Strip MIME type prefix if present (e.g., "text/markdown" -> "markdown")
        if (lower.startsWith("text/")) {
            return lower.substring("text/".length());
        }
        // Strip "application/" prefix for known text subtypes
        if (lower.equals("application/json")) {
            return "text";
        }
        return lower;
    }

    private boolean isSupportedContent(String normalizedContentType) {
        return TEXT_CONTENT_TYPES.contains(normalizedContentType);
    }

    private String buildUnsupportedReason(String originalContentType) {
        if (originalContentType == null || originalContentType.isBlank()) {
            return "Preview not supported: content type is empty";
        }
        return "Preview not supported for binary content type: " + originalContentType;
    }

    /**
     * Basic markdown-to-HTML conversion.
     * <p>
     * Handles headings, bold, italic, inline code, links,
     * unordered and ordered lists, and paragraph breaks.
     * This is intentionally simple; a proper converter (e.g. commonmark-java)
     * should replace it when a library is added.
     * </p>
     */
    String convertMarkdownToHtml(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }

        String html = markdown;

        // Escape HTML entities to prevent injection
        html = html.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");

        // Headings: ## Title -> <h2>Title</h2>
        html = HEADINGS.matcher(html).replaceAll(match -> {
            int level = match.group(1).length();
            return "<h" + level + ">" + match.group(2) + "</h" + level + ">";
        });

        // Bold: **text** -> <strong>text</strong>
        html = BOLD.matcher(html).replaceAll("<strong>$1</strong>");

        // Italic: *text* -> <em>text</em>
        html = ITALIC.matcher(html).replaceAll("<em>$1</em>");

        // Inline code: `code` -> <code>code</code>
        html = INLINE_CODE.matcher(html).replaceAll("<code>$1</code>");

        // Links: [text](url) -> <a href="url">text</a>
        html = LINKS.matcher(html).replaceAll("<a href=\"$2\">$1</a>");

        // Unordered list items: - item -> <li>item</li>
        html = UNORDERED_LIST.matcher(html).replaceAll("<li>$1</li>");
        html = wrapConsecutiveItems(html, "<li>", "</li>", "<ul>", "</ul>");

        // Ordered list items: 1. item -> <li>item</li>
        html = ORDERED_LIST.matcher(html).replaceAll("<li>$1</li>");
        html = wrapConsecutiveItems(html, "<li>", "</li>", "<ol>", "</ol>");

        // Paragraph breaks: double newline -> </p><p>
        html = PARAGRAPH_BREAKS.matcher(html).replaceAll("</p><p>");

        // Wrap in paragraph tags
        html = "<p>" + html + "</p>";

        // Clean up empty paragraphs
        html = html.replace("<p></p>", "");

        return html;
    }

    private String wrapInPre(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String escaped = text.replace("&", "&amp;")
                             .replace("<", "&lt;")
                             .replace(">", "&gt;");
        return "<pre>" + escaped + "</pre>";
    }

    /**
     * Wrap consecutive &lt;li&gt; elements in a list container.
     */
    private String wrapConsecutiveItems(String html, String openTag, String closeTag,
                                         String listOpen, String listClose) {
        StringBuilder result = new StringBuilder();
        boolean inList = false;
        String[] lines = html.split("\n");
        for (String line : lines) {
            boolean isItem = line.trim().startsWith(openTag);
            if (isItem && !inList) {
                result.append(listOpen).append("\n");
                inList = true;
            } else if (!isItem && inList) {
                result.append(listClose).append("\n");
                inList = false;
            }
            result.append(line).append("\n");
        }
        if (inList) {
            result.append(listClose).append("\n");
        }
        return result.toString().trim();
    }
}
