package com.promanage.service.preview;

import java.util.Locale;
import com.promanage.service.entity.Document;
import com.promanage.service.IDocumentPreviewService.PreviewResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Renders text-backed content types to HTML for preview:
 * <ul>
 *   <li>markdown - basic markdown-to-HTML conversion</li>
 *   <li>html / rich_text - returned as-is</li>
 *   <li>text - wrapped in pre tags</li>
 * </ul>
 */
@Slf4j
@Component
public class TextPreviewRenderer implements DocumentPreviewRenderer {

    private static final String PREVIEW_TYPE_HTML = "HTML";

    private static final Set<String> TEXT_CONTENT_TYPES = Set.of(
            "markdown", "html", "rich_text", "text"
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
    public PreviewResult render(final Document document) {
        if (document == null || document.getId() == null) {
            return null;
        }

        final String contentType = normalizeContentType(document.getContentType());

        if (!TEXT_CONTENT_TYPES.contains(contentType)) {
            return null;
        }

        final String content = document.getContent();
        if (content == null || content.isBlank()) {
            return PreviewResult.supported(document.getId(), PREVIEW_TYPE_HTML, "");
        }

        final String html = switch (contentType) {
            case "markdown" -> convertMarkdownToHtml(content);
            case "html", "rich_text" -> content;
            case "text" -> wrapInPre(content);
            default -> wrapInPre(content);
        };

        return PreviewResult.supported(document.getId(), PREVIEW_TYPE_HTML, html);
    }

    private String normalizeContentType(final String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "";
        }
        final String lower = contentType.toLowerCase(Locale.ROOT).trim();
        if (lower.startsWith("text/")) {
            return lower.substring("text/".length());
        }
        if ("application/json".equals(lower)) {
            return "text";
        }
        return lower;
    }

    String convertMarkdownToHtml(final String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }

        String html = markdown;

        html = html.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");

        html = HEADINGS.matcher(html).replaceAll(match -> {
            final int level = match.group(1).length();
            return "<h" + level + ">" + match.group(2) + "</h" + level + ">";
        });

        html = BOLD.matcher(html).replaceAll("<strong>$1</strong>");
        html = ITALIC.matcher(html).replaceAll("<em>$1</em>");
        html = INLINE_CODE.matcher(html).replaceAll("<code>$1</code>");
        html = LINKS.matcher(html).replaceAll("<a href=\"$2\">$1</a>");

        html = UNORDERED_LIST.matcher(html).replaceAll("<li>$1</li>");
        html = wrapConsecutiveItems(html, "<li>", "<ul>", "</ul>");

        html = ORDERED_LIST.matcher(html).replaceAll("<li>$1</li>");
        html = wrapConsecutiveItems(html, "<li>", "<ol>", "</ol>");

        html = PARAGRAPH_BREAKS.matcher(html).replaceAll("</p><p>");
        html = "<p>" + html + "</p>";
        html = html.replace("<p></p>", "");

        return html;
    }

    private String wrapInPre(final String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        final String escaped = text.replace("&", "&amp;")
                             .replace("<", "&lt;")
                             .replace(">", "&gt;");
        return "<pre>" + escaped + "</pre>";
    }

    private String wrapConsecutiveItems(final String html, final String openTag,
                                         final String listOpen, final String listClose) {
        final StringBuilder result = new StringBuilder();
        boolean inList = false;
        final String[] lines = html.split("\n");
        for (final String line : lines) {
            final boolean isItem = line.trim().startsWith(openTag);
            if (isItem && !inList) {
                result.append(listOpen).append('\n');
                inList = true;
            } else if (!isItem && inList) {
                result.append(listClose).append('\n');
                inList = false;
            }
            result.append(line).append('\n');
        }
        if (inList) {
            result.append(listClose).append('\n');
        }
        return result.toString().trim();
    }
}
