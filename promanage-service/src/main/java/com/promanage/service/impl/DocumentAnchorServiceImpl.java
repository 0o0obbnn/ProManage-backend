package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.entity.DocumentAnchor;
import com.promanage.service.mapper.DocumentAnchorMapper;
import com.promanage.service.service.IDocumentAnchorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档锚点服务实现
 * <p>
 * 提供锚点查询、生成和持久化功能。
 * 支持markdown（# 标题）和html（&lt;h1&gt;-&lt;h6&gt;）内容解析。
 * </p>
 *
 * @author ProManage Team
 * @since 1.0.13
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentAnchorServiceImpl implements IDocumentAnchorService {

    private static final String ANCHOR_TYPE_HEADING = "HEADING";
    private static final String CONTENT_TYPE_MARKDOWN = "markdown";
    private static final String CONTENT_TYPE_HTML = "html";

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^(#{1,6})\\s+(.+)$");
    private static final Pattern HTML_HEADING = Pattern.compile(
            "<h([1-6])[^>]*>(.*?)</h\\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern HTML_TAG_STRIP = Pattern.compile("<[^>]+>");

    private final DocumentAnchorMapper documentAnchorMapper;

    @Override
    public List<DocumentAnchor> listAnchors(Long documentId) {
        return documentAnchorMapper.findByDocumentId(documentId);
    }

    @Override
    public DocumentAnchor getAnchor(Long documentId, String anchorKey) {
        return documentAnchorMapper.findByDocumentIdAndAnchorKey(documentId, anchorKey);
    }

    @Override
    @Transactional
    public void generateAndSave(Long documentId, String content, String contentType) {
        if (content == null || content.isBlank()) {
            log.debug("文档内容为空，跳过锚点生成, documentId={}", documentId);
            return;
        }

        // Delete existing anchors for this document
        deleteAnchorsByDocumentId(documentId);

        List<DocumentAnchor> anchors;
        if (CONTENT_TYPE_HTML.equalsIgnoreCase(contentType)) {
            anchors = parseHtmlHeadings(documentId, content);
        } else {
            // Default to markdown
            anchors = parseMarkdownHeadings(documentId, content);
        }

        for (DocumentAnchor anchor : anchors) {
            documentAnchorMapper.insert(anchor);
        }

        log.info("生成文档锚点完成, documentId={}, count={}", documentId, anchors.size());
    }

    /**
     * 解析markdown标题行生成锚点
     */
    List<DocumentAnchor> parseMarkdownHeadings(Long documentId, String content) {
        String[] lines = content.split("\n");
        Map<String, Integer> slugCount = new LinkedHashMap<>();
        List<DocumentAnchor> anchors = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            Matcher matcher = MARKDOWN_HEADING.matcher(lines[i]);
            if (matcher.find()) {
                String headingText = matcher.group(2).trim();
                addHeadingAnchor(documentId, headingText, i + 1, slugCount, anchors);
            }
        }
        return anchors;
    }

    /**
     * 解析HTML标题标签生成锚点
     */
    List<DocumentAnchor> parseHtmlHeadings(Long documentId, String content) {
        String[] lines = content.split("\n");
        Matcher matcher = HTML_HEADING.matcher(content);
        Map<String, Integer> slugCount = new LinkedHashMap<>();
        List<DocumentAnchor> anchors = new ArrayList<>();

        while (matcher.find()) {
            String rawText = matcher.group(2).trim();
            String headingText = HTML_TAG_STRIP.matcher(rawText).replaceAll("").trim();
            if (headingText.isBlank()) {
                continue;
            }
            // Approximate line number by counting newlines before match start
            int lineNumber = countLineNumber(lines, matcher.start());
            addHeadingAnchor(documentId, headingText, lineNumber, slugCount, anchors);
        }
        return anchors;
    }

    /**
     * Create and add a heading anchor with duplicate slug normalization.
     */
    private void addHeadingAnchor(Long documentId, String headingText, int lineNumber,
                                  Map<String, Integer> slugCount, List<DocumentAnchor> anchors) {
        String baseSlug = slugify(headingText);
        if (baseSlug.isBlank()) {
            return;
        }

        String finalSlug = deduplicateSlug(baseSlug, slugCount);

        DocumentAnchor anchor = new DocumentAnchor();
        anchor.setDocumentId(documentId);
        anchor.setAnchorKey(finalSlug);
        anchor.setAnchorType(ANCHOR_TYPE_HEADING);
        anchor.setSourceText(headingText);
        anchor.setLineNumber(lineNumber);
        anchor.setDeleted(false);
        anchor.setVersion(1L);
        anchors.add(anchor);
    }

    /**
     * Convert heading text to URL-friendly slug.
     * Lowercase, replace non-alphanumeric with hyphens, strip leading/trailing hyphens, collapse repeated hyphens.
     */
    String slugify(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String slug = text.toLowerCase()
                .replaceAll("[^a-z0-9\\u4e00-\\u9fff]+", "-")
                .replaceAll("^-+|-+$", "");
        return slug;
    }

    /**
     * Handle duplicate slugs by appending -2, -3, etc.
     */
    private String deduplicateSlug(String baseSlug, Map<String, Integer> slugCount) {
        int count = slugCount.getOrDefault(baseSlug, 0) + 1;
        slugCount.put(baseSlug, count);

        if (count == 1) {
            return baseSlug;
        }
        return baseSlug + "-" + count;
    }

    private int countLineNumber(String[] lines, int charOffset) {
        int cumulative = 0;
        for (int i = 0; i < lines.length; i++) {
            cumulative += lines[i].length() + 1;
            if (cumulative > charOffset) {
                return i + 1;
            }
        }
        return lines.length;
    }

    private void deleteAnchorsByDocumentId(Long documentId) {
        LambdaQueryWrapper<DocumentAnchor> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DocumentAnchor::getDocumentId, documentId);
        documentAnchorMapper.delete(wrapper);
    }
}
