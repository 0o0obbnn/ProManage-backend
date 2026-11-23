package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.minio.MinioService;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.service.mapper.DocumentAttachmentMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentAttachmentServiceImpl 单元测试")
class DocumentAttachmentServiceImplTest {

    private static final Long DOC_ID = 1L;
    private static final Long UPLOADER_ID = 9L;

    @Mock
    private DocumentAttachmentMapper documentAttachmentMapper;

    @Mock
    private MinioService minioService;

    @InjectMocks
    private DocumentAttachmentServiceImpl service;

    @BeforeAll
    static void initEntityMeta() {
        // LambdaQueryWrapper 解析 DocumentAttachment::getDocumentId 列名需要实体的 TableInfo 缓存
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DocumentAttachment.class);
    }

    @BeforeEach
    void disableMinio() {
        // @InjectMocks 走构造器注入后不再注入 @Autowired 字段，minioService 需手动注入；
        // 默认走本地路径分支，MinIO 用例内单独开启
        ReflectionTestUtils.setField(service, "minioService", minioService);
        ReflectionTestUtils.setField(service, "minioEnabled", false);
    }

    private MockMultipartFile txtFile(String originalName, String content) {
        return new MockMultipartFile("file", originalName, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("listAttachments：委托 mapper 按文档查询并返回结果")
    void shouldDelegateListAttachments() {
        final DocumentAttachment attachment = new DocumentAttachment();
        when(documentAttachmentMapper.selectList(any())).thenReturn(List.of(attachment));

        final List<DocumentAttachment> result = service.listAttachments(DOC_ID);

        assertThat(result).containsExactly(attachment);
        verify(documentAttachmentMapper).selectList(any());
    }

    @Test
    @DisplayName("uploadAttachment：txt 无需 Magic Number，落库字段完整且存储路径为本地 UUID 文件名")
    void shouldUploadTxtWithFullFields() {
        when(documentAttachmentMapper.insert(any(DocumentAttachment.class))).thenReturn(1);

        final DocumentAttachment result = service.uploadAttachment(
                DOC_ID, txtFile("说明文档.txt", "hello"), UPLOADER_ID);

        final ArgumentCaptor<DocumentAttachment> captor = ArgumentCaptor.forClass(DocumentAttachment.class);
        verify(documentAttachmentMapper).insert(captor.capture());
        final DocumentAttachment saved = captor.getValue();
        assertThat(saved.getDocumentId()).isEqualTo(DOC_ID);
        assertThat(saved.getFileName()).isEqualTo("说明文档.txt");
        assertThat(saved.getFileSize()).isEqualTo(5L);
        assertThat(saved.getMimeType()).isEqualTo("text/plain");
        assertThat(saved.getUploaderId()).isEqualTo(UPLOADER_ID);
        assertThat(saved.getCreatorId()).isEqualTo(UPLOADER_ID);
        assertThat(saved.getUpdaterId()).isEqualTo(UPLOADER_ID);
        // 本地路径: /uploads/{documentId}/{uuid}.{ext}
        assertThat(saved.getFilePath()).startsWith("/uploads/1/");
        assertThat(saved.getFilePath()).endsWith(".txt");
        // OWASP: 应用生成 UUID 文件名，存储路径不回显用户原名
        assertThat(saved.getFilePath()).doesNotContain("说明文档");
        assertThat(result).isSameAs(saved);
    }

    @Test
    @DisplayName("uploadAttachment：路径遍历文件名被净化为纯文件名部分")
    void shouldSanitizePathTraversalFileName() {
        when(documentAttachmentMapper.insert(any(DocumentAttachment.class))).thenReturn(1);

        service.uploadAttachment(DOC_ID, txtFile("../../etc/passwd.txt", "data"), UPLOADER_ID);

        final ArgumentCaptor<DocumentAttachment> captor = ArgumentCaptor.forClass(DocumentAttachment.class);
        verify(documentAttachmentMapper).insert(captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("passwd.txt");
    }

    @Test
    @DisplayName("uploadAttachment：空文件抛 BusinessException(PARAM_ERROR) 且不落库")
    void shouldRejectEmptyFile() {
        final MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(true);

        assertThatThrownBy(() -> service.uploadAttachment(DOC_ID, file, UPLOADER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("上传文件不能为空")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ResultCode.PARAM_ERROR.getCode());

        verify(documentAttachmentMapper, never()).insert(any(DocumentAttachment.class));
    }

    @Test
    @DisplayName("uploadAttachment：超过 50MB 抛 BusinessException(PARAM_ERROR) 且不落库")
    void shouldRejectOversizedFile() {
        final MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(50L * 1024 * 1024 + 1);

        assertThatThrownBy(() -> service.uploadAttachment(DOC_ID, file, UPLOADER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("附件大小超出限制");

        verify(documentAttachmentMapper, never()).insert(any(DocumentAttachment.class));
    }

    @Test
    @DisplayName("uploadAttachment：文件名为空白抛 BusinessException(PARAM_ERROR) 且不落库")
    void shouldRejectBlankFileName() {
        final MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(10L);
        when(file.getOriginalFilename()).thenReturn("   ");

        assertThatThrownBy(() -> service.uploadAttachment(DOC_ID, file, UPLOADER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件名不能为空");

        verify(documentAttachmentMapper, never()).insert(any(DocumentAttachment.class));
    }

    @Test
    @DisplayName("uploadAttachment：扩展名不在白名单抛 BusinessException(PARAM_ERROR) 且不落库")
    void shouldRejectDisallowedExtension() {
        assertThatThrownBy(() -> service.uploadAttachment(
                DOC_ID, txtFile("malicious.exe", "MZ"), UPLOADER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持的文件类型")
                .hasMessageContaining("exe");

        verify(documentAttachmentMapper, never()).insert(any(DocumentAttachment.class));
    }

    @Test
    @DisplayName("uploadAttachment：Magic Number 与扩展名不匹配（exe 内容伪装 pdf）抛 BusinessException 且不落库")
    void shouldRejectMismatchedMagicNumber() {
        // exe 内容 (MZ header) 但扩展名 pdf
        final MockMultipartFile file = new MockMultipartFile(
                "file", "malicious.pdf", "application/pdf",
                new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00});

        assertThatThrownBy(() -> service.uploadAttachment(DOC_ID, file, UPLOADER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件内容与扩展名不匹配");

        verify(documentAttachmentMapper, never()).insert(any(DocumentAttachment.class));
    }

    @Test
    @DisplayName("uploadAttachment：MinIO 启用时存储路径取 MinIO 返回值")
    void shouldUseMinioPathWhenEnabled() throws IOException {
        ReflectionTestUtils.setField(service, "minioEnabled", true);
        when(minioService.upload(any(), anyLong(), anyString())).thenReturn("minio://bucket/att/abc.txt");
        when(documentAttachmentMapper.insert(any(DocumentAttachment.class))).thenReturn(1);

        service.uploadAttachment(DOC_ID, txtFile("notes.txt", "hello"), UPLOADER_ID);

        final ArgumentCaptor<DocumentAttachment> captor = ArgumentCaptor.forClass(DocumentAttachment.class);
        verify(documentAttachmentMapper).insert(captor.capture());
        assertThat(captor.getValue().getFilePath()).isEqualTo("minio://bucket/att/abc.txt");
    }

    @Test
    @DisplayName("uploadAttachment：MinIO 上传失败回退本地路径且仍落库")
    void shouldFallbackToLocalPathWhenMinioFails() throws IOException {
        ReflectionTestUtils.setField(service, "minioEnabled", true);
        when(minioService.upload(any(), anyLong(), anyString())).thenThrow(new RuntimeException("minio down"));
        when(documentAttachmentMapper.insert(any(DocumentAttachment.class))).thenReturn(1);

        service.uploadAttachment(DOC_ID, txtFile("notes.txt", "hello"), UPLOADER_ID);

        final ArgumentCaptor<DocumentAttachment> captor = ArgumentCaptor.forClass(DocumentAttachment.class);
        verify(documentAttachmentMapper).insert(captor.capture());
        assertThat(captor.getValue().getFilePath()).startsWith("/uploads/1/");
        assertThat(captor.getValue().getFilePath()).endsWith(".txt");
    }
}
