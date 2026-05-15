package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.service.IDocumentPreviewService;
import com.promanage.service.service.IDocumentPreviewService.PreviewResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentPreviewServiceImpl")
class DocumentPreviewServiceImplTest {

    private IDocumentPreviewService previewService;

    @BeforeEach
    void setUp() {
        previewService = new DocumentPreviewServiceImpl();
    }

    private Document buildDocument(Long id, String contentType, String content) {
        Document doc = new Document();
        doc.setId(id);
        doc.setContentType(contentType);
        doc.setContent(content);
        return doc;
    }

    @Nested
    @DisplayName("supported text content types")
    class SupportedContentTypes {

        @Test
        @DisplayName("markdown converts to HTML")
        void markdown_convertsToHtml() {
            Document doc = buildDocument(1L, "markdown", "## Hello\n\n**bold** text");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.documentId()).isEqualTo(1L);
            assertThat(result.previewType()).isEqualTo("HTML");
            assertThat(result.content()).contains("<h2>Hello</h2>");
            assertThat(result.content()).contains("<strong>bold</strong>");
            assertThat(result.reason()).isNull();
        }

        @Test
        @DisplayName("markdown with italic renders em tags")
        void markdown_italic() {
            Document doc = buildDocument(2L, "markdown", "*italic*");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).contains("<em>italic</em>");
        }

        @Test
        @DisplayName("markdown with inline code renders code tags")
        void markdown_inlineCode() {
            Document doc = buildDocument(3L, "markdown", "Use `var` keyword");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).contains("<code>var</code>");
        }

        @Test
        @DisplayName("markdown with link renders anchor tag")
        void markdown_link() {
            Document doc = buildDocument(4L, "markdown", "[click here](https://example.com)");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).contains("<a href=\"https://example.com\">click here</a>");
        }

        @Test
        @DisplayName("markdown escapes HTML entities")
        void markdown_escapesHtml() {
            Document doc = buildDocument(5L, "markdown", "<script>alert('xss')</script>");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).doesNotContain("<script>");
            assertThat(result.content()).contains("&lt;script&gt;");
        }

        @Test
        @DisplayName("html content returned as-is")
        void html_returnedAsIs() {
            String htmlContent = "<div><h1>Title</h1><p>Paragraph</p></div>";
            Document doc = buildDocument(10L, "html", htmlContent);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).isEqualTo(htmlContent);
        }

        @Test
        @DisplayName("rich_text content returned as-is")
        void richText_returnedAsIs() {
            String richText = "<p>Hello <strong>world</strong></p>";
            Document doc = buildDocument(11L, "rich_text", richText);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).isEqualTo(richText);
        }

        @Test
        @DisplayName("text content wrapped in pre tags")
        void text_wrappedInPre() {
            Document doc = buildDocument(20L, "text", "Line 1\nLine 2\nLine 3");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).startsWith("<pre>");
            assertThat(result.content()).endsWith("</pre>");
            assertThat(result.content()).contains("Line 1");
            assertThat(result.content()).contains("Line 2");
        }

        @Test
        @DisplayName("text content escapes HTML entities")
        void text_escapesHtml() {
            Document doc = buildDocument(21L, "text", "<div>test</div>");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).contains("&lt;div&gt;");
        }

        @Test
        @DisplayName("text/markdown MIME type normalized to markdown")
        void textMarkdownMime_normalized() {
            Document doc = buildDocument(30L, "text/markdown", "# Hello");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).contains("<h1>Hello</h1>");
        }

        @Test
        @DisplayName("application/json treated as text")
        void applicationJson_treatedAsText() {
            Document doc = buildDocument(31L, "application/json", "{\"key\": \"value\"}");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).startsWith("<pre>");
        }

        @Test
        @DisplayName("empty content returns empty HTML string")
        void emptyContent_returnsEmpty() {
            Document doc = buildDocument(40L, "markdown", "");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).isEmpty();
        }

        @Test
        @DisplayName("null content returns empty HTML string")
        void nullContent_returnsEmpty() {
            Document doc = buildDocument(41L, "markdown", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isTrue();
            assertThat(result.content()).isEmpty();
        }
    }

    @Nested
    @DisplayName("unsupported binary content types")
    class UnsupportedBinaryTypes {

        @Test
        @DisplayName("PDF returns unsupported")
        void pdf_unsupported() {
            Document doc = buildDocument(50L, "application/pdf", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
            assertThat(result.documentId()).isEqualTo(50L);
            assertThat(result.previewType()).isNull();
            assertThat(result.content()).isNull();
            assertThat(result.reason()).contains("application/pdf");
        }

        @Test
        @DisplayName("Word document returns unsupported")
        void word_unsupported() {
            Document doc = buildDocument(51L, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
            assertThat(result.reason()).contains("application/vnd.");
        }

        @Test
        @DisplayName("image returns unsupported")
        void image_unsupported() {
            Document doc = buildDocument(52L, "image/png", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
            assertThat(result.reason()).contains("image/png");
        }

        @Test
        @DisplayName("null document returns unsupported")
        void nullDocument_unsupported() {
            PreviewResult result = previewService.preview(null);

            assertThat(result.supported()).isFalse();
            assertThat(result.documentId()).isNull();
        }

        @Test
        @DisplayName("document without ID returns unsupported")
        void documentWithoutId_unsupported() {
            Document doc = new Document();
            doc.setContentType("markdown");
            doc.setContent("test");

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
        }

        @Test
        @DisplayName("unknown binary type returns unsupported")
        void unknownBinary_unsupported() {
            Document doc = buildDocument(53L, "application/zip", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
            assertThat(result.reason()).contains("application/zip");
        }

        @Test
        @DisplayName("empty content type returns unsupported")
        void emptyContentType_unsupported() {
            Document doc = buildDocument(54L, "", null);

            PreviewResult result = previewService.preview(doc);

            assertThat(result.supported()).isFalse();
        }
    }
}
