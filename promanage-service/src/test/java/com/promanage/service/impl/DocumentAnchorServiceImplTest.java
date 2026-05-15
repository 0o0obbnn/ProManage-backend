package com.promanage.service.impl;

import com.promanage.service.entity.DocumentAnchor;
import com.promanage.service.mapper.DocumentAnchorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentAnchorServiceImpl 单元测试")
class DocumentAnchorServiceImplTest {

    @Mock
    private DocumentAnchorMapper documentAnchorMapper;

    @InjectMocks
    private DocumentAnchorServiceImpl documentAnchorService;

    private static final Long DOCUMENT_ID = 1L;

    @Nested
    @DisplayName("Markdown 标题锚点生成")
    class MarkdownHeadingTests {

        @Test
        @DisplayName("解析 markdown 标题生成锚点")
        void parseMarkdownHeadings_generatesAnchors() {
            String content = """
                    # Introduction
                    Some text here.
                    ## Getting Started
                    More text.
                    ### Configuration
                    Details.
                    """;

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "markdown");

            ArgumentCaptor<DocumentAnchor> captor = ArgumentCaptor.forClass(DocumentAnchor.class);
            verify(documentAnchorMapper, times(3)).insert(captor.capture());

            List<DocumentAnchor> anchors = captor.getAllValues();
            assertThat(anchors).hasSize(3);

            assertThat(anchors.get(0).getAnchorKey()).isEqualTo("introduction");
            assertThat(anchors.get(0).getSourceText()).isEqualTo("Introduction");
            assertThat(anchors.get(0).getAnchorType()).isEqualTo("HEADING");
            assertThat(anchors.get(0).getLineNumber()).isEqualTo(1);

            assertThat(anchors.get(1).getAnchorKey()).isEqualTo("getting-started");
            assertThat(anchors.get(1).getSourceText()).isEqualTo("Getting Started");
            assertThat(anchors.get(1).getLineNumber()).isEqualTo(3);

            assertThat(anchors.get(2).getAnchorKey()).isEqualTo("configuration");
            assertThat(anchors.get(2).getSourceText()).isEqualTo("Configuration");
            assertThat(anchors.get(2).getLineNumber()).isEqualTo(5);
        }

        @Test
        @DisplayName("重复标题自动追加后缀")
        void parseMarkdownHeadings_duplicateHeadings_appendsSuffix() {
            String content = """
                    # Title
                    ## Title
                    ### Title
                    """;

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "markdown");

            ArgumentCaptor<DocumentAnchor> captor = ArgumentCaptor.forClass(DocumentAnchor.class);
            verify(documentAnchorMapper, times(3)).insert(captor.capture());

            List<DocumentAnchor> anchors = captor.getAllValues();
            assertThat(anchors.get(0).getAnchorKey()).isEqualTo("title");
            assertThat(anchors.get(1).getAnchorKey()).isEqualTo("title-2");
            assertThat(anchors.get(2).getAnchorKey()).isEqualTo("title-3");
        }

        @Test
        @DisplayName("无标题内容不生成锚点")
        void parseMarkdownHeadings_noHeadings_noAnchors() {
            String content = "Just plain text\nNo headings here";

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "markdown");

            verify(documentAnchorMapper, never()).insert((DocumentAnchor) any());
        }
    }

    @Nested
    @DisplayName("HTML 标题锚点生成")
    class HtmlHeadingTests {

        @Test
        @DisplayName("解析 HTML 标题标签生成锚点")
        void parseHtmlHeadings_generatesAnchors() {
            String content = """
                    <h1>Main Title</h1>
                    <p>Some paragraph</p>
                    <h2>Section One</h2>
                    <h3>Sub Section</h3>
                    """;

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "html");

            ArgumentCaptor<DocumentAnchor> captor = ArgumentCaptor.forClass(DocumentAnchor.class);
            verify(documentAnchorMapper, times(3)).insert(captor.capture());

            List<DocumentAnchor> anchors = captor.getAllValues();
            assertThat(anchors).hasSize(3);

            assertThat(anchors.get(0).getAnchorKey()).isEqualTo("main-title");
            assertThat(anchors.get(0).getSourceText()).isEqualTo("Main Title");

            assertThat(anchors.get(1).getAnchorKey()).isEqualTo("section-one");
            assertThat(anchors.get(1).getSourceText()).isEqualTo("Section One");

            assertThat(anchors.get(2).getAnchorKey()).isEqualTo("sub-section");
            assertThat(anchors.get(2).getSourceText()).isEqualTo("Sub Section");
        }

        @Test
        @DisplayName("HTML标题内含标签时正确提取纯文本")
        void parseHtmlHeadings_stripsInnerTags() {
            String content = "<h2>Getting <strong>Started</strong> Guide</h2>";

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "html");

            ArgumentCaptor<DocumentAnchor> captor = ArgumentCaptor.forClass(DocumentAnchor.class);
            verify(documentAnchorMapper).insert(captor.capture());

            DocumentAnchor anchor = captor.getValue();
            assertThat(anchor.getSourceText()).isEqualTo("Getting Started Guide");
            assertThat(anchor.getAnchorKey()).isEqualTo("getting-started-guide");
        }
    }

    @Nested
    @DisplayName("Slug 生成规则")
    class SlugifyTests {

        @Test
        @DisplayName("小写化并用连字符替换特殊字符")
        void slugify_lowercasesAndReplacesSpecialChars() {
            assertThat(documentAnchorService.slugify("Hello World!")).isEqualTo("hello-world");
        }

        @Test
        @DisplayName("去除首尾连字符")
        void slugify_stripsLeadingTrailingHyphens() {
            assertThat(documentAnchorService.slugify("---test---")).isEqualTo("test");
        }

        @Test
        @DisplayName("空字符串返回空")
        void slugify_emptyInput_returnsEmpty() {
            assertThat(documentAnchorService.slugify("")).isEqualTo("");
            assertThat(documentAnchorService.slugify(null)).isEqualTo("");
        }

        @Test
        @DisplayName("保留中文字符")
        void slugify_preservesChineseCharacters() {
            assertThat(documentAnchorService.slugify("项目 介绍")).isEqualTo("项目-介绍");
        }
    }

    @Nested
    @DisplayName("查询锚点")
    class QueryTests {

        @Test
        @DisplayName("listAnchors 返回文档所有锚点")
        void listAnchors_returnsAllAnchors() {
            DocumentAnchor a1 = new DocumentAnchor();
            a1.setAnchorKey("intro");
            DocumentAnchor a2 = new DocumentAnchor();
            a2.setAnchorKey("usage");

            when(documentAnchorMapper.findByDocumentId(DOCUMENT_ID))
                    .thenReturn(List.of(a1, a2));

            List<DocumentAnchor> result = documentAnchorService.listAnchors(DOCUMENT_ID);

            assertThat(result).hasSize(2);
            verify(documentAnchorMapper).findByDocumentId(DOCUMENT_ID);
        }

        @Test
        @DisplayName("getAnchor 返回指定锚点")
        void getAnchor_returnsSpecificAnchor() {
            DocumentAnchor anchor = new DocumentAnchor();
            anchor.setAnchorKey("intro");
            anchor.setSourceText("Introduction");

            when(documentAnchorMapper.findByDocumentIdAndAnchorKey(DOCUMENT_ID, "intro"))
                    .thenReturn(anchor);

            DocumentAnchor result = documentAnchorService.getAnchor(DOCUMENT_ID, "intro");

            assertThat(result).isNotNull();
            assertThat(result.getAnchorKey()).isEqualTo("intro");
            assertThat(result.getSourceText()).isEqualTo("Introduction");
        }

        @Test
        @DisplayName("getAnchor 不存在时返回 null")
        void getAnchor_notFound_returnsNull() {
            when(documentAnchorMapper.findByDocumentIdAndAnchorKey(DOCUMENT_ID, "missing"))
                    .thenReturn(null);

            DocumentAnchor result = documentAnchorService.getAnchor(DOCUMENT_ID, "missing");

            assertThat(result).isNull();
        }
    }

    @Nested
    @DisplayName("边界条件")
    class EdgeCaseTests {

        @Test
        @DisplayName("空内容不生成锚点")
        void generateAndSave_nullContent_noAnchors() {
            documentAnchorService.generateAndSave(DOCUMENT_ID, null, "markdown");
            verify(documentAnchorMapper, never()).insert((DocumentAnchor) any());
        }

        @Test
        @DisplayName("空白内容不生成锚点")
        void generateAndSave_blankContent_noAnchors() {
            documentAnchorService.generateAndSave(DOCUMENT_ID, "   ", "markdown");
            verify(documentAnchorMapper, never()).insert((DocumentAnchor) any());
        }

        @Test
        @DisplayName("generateAndSave 先清除旧锚点再插入新锚点")
        void generateAndSave_deletesOldAnchorsFirst() {
            String content = "# Title";
            when(documentAnchorMapper.delete(any())).thenReturn(1);

            documentAnchorService.generateAndSave(DOCUMENT_ID, content, "markdown");

            verify(documentAnchorMapper).delete(any());
            verify(documentAnchorMapper).insert((DocumentAnchor) any());
        }
    }
}
