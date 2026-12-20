package com.promanage.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("文件上传安全测试 — OWASP File Upload Cheat Sheet")
class FileUploadSecurityTest {

    @Test
    @DisplayName("PDF 文件头正确应通过 Magic Number 校验")
    void validPdfShouldPassMagicNumberCheck() throws IOException {
        byte[] pdfContent = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x34, 0x0A}; // %PDF-1.4
        MockMultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", pdfContent);
        assertThat(FileTypeSignature.validate(file, "pdf")).isTrue();
    }

    @Test
    @DisplayName("扩展名与Magic Number不匹配应拒绝")
    void mismatchedExtensionAndMagicNumberShouldReject() throws IOException {
        // exe 内容(MZ header)但扩展名是 pdf
        byte[] exeContent = new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        MockMultipartFile file = new MockMultipartFile("file", "malicious.pdf", "application/pdf", exeContent);
        assertThat(FileTypeSignature.validate(file, "pdf")).isFalse();
    }

    @Test
    @DisplayName("PNG 文件头正确应通过")
    void validPngShouldPass() throws IOException {
        byte[] pngContent = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}; // PNG signature
        MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", pngContent);
        assertThat(FileTypeSignature.validate(file, "png")).isTrue();
    }

    @Test
    @DisplayName("JPEG 文件头正确应通过")
    void validJpegShouldPass() throws IOException {
        byte[] jpegContent = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10}; // JPEG header
        MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", jpegContent);
        assertThat(FileTypeSignature.validate(file, "jpg")).isTrue();
    }

    @Test
    @DisplayName("DOCX(XLSX/PPTX) ZIP签名应通过")
    void validDocxShouldPass() throws IOException {
        byte[] zipContent = new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00}; // PK ZIP header
        MockMultipartFile file = new MockMultipartFile("file", "test.docx", "application/vnd.openxmlformats", zipContent);
        assertThat(FileTypeSignature.validate(file, "docx")).isTrue();
    }

    @Test
    @DisplayName("txt/csv/md 无固定签名应跳过校验(返回true)")
    void textFilesShouldSkipMagicNumberCheck() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "hello".getBytes());
        assertThat(FileTypeSignature.validate(file, "txt")).isTrue();
        assertThat(FileTypeSignature.validate(file, "csv")).isTrue();
        assertThat(FileTypeSignature.validate(file, "md")).isTrue();
    }

    @Test
    @DisplayName("未知扩展名应拒绝")
    void unknownExtensionShouldReject() throws IOException {
        byte[] content = "some content".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "test.xyz", "application/octet-stream", content);
        assertThat(FileTypeSignature.validate(file, "xyz")).isFalse();
    }

    @Test
    @DisplayName("文件过短无法读取签名应拒绝")
    void tooShortFileShouldReject() throws IOException {
        byte[] content = new byte[]{0x25}; // 只有1字节
        MockMultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", content);
        assertThat(FileTypeSignature.validate(file, "pdf")).isFalse();
    }
}
