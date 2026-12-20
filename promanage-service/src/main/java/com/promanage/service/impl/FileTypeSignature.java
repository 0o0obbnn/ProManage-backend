package com.promanage.service.impl;

import java.util.Locale;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;

/**
 * 文件类型签名校验（Magic Number）
 * 对齐 OWASP File Upload Cheat Sheet: 不信任 Content-Type，校验文件头字节
 */
public final class FileTypeSignature {

    private static final Map<String, byte[]> SIGNATURES = Map.ofEntries(
        Map.entry("pdf",  new byte[]{0x25, 0x50, 0x44, 0x46}),
        Map.entry("png",  new byte[]{(byte)0x89, 0x50, 0x4E, 0x47}),
        Map.entry("jpg",  new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF}),
        Map.entry("jpeg", new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF}),
        Map.entry("gif",  new byte[]{0x47, 0x49, 0x46, 0x38}),
        Map.entry("docx", new byte[]{0x50, 0x4B, 0x03, 0x04}),
        Map.entry("xlsx", new byte[]{0x50, 0x4B, 0x03, 0x04}),
        Map.entry("pptx", new byte[]{0x50, 0x4B, 0x03, 0x04}),
        Map.entry("zip",  new byte[]{0x50, 0x4B, 0x03, 0x04}),
        Map.entry("doc",  new byte[]{(byte)0xD0, (byte)0xCF, 0x11, (byte)0xE0}),
        Map.entry("xls",  new byte[]{(byte)0xD0, (byte)0xCF, 0x11, (byte)0xE0}),
        Map.entry("ppt",  new byte[]{(byte)0xD0, (byte)0xCF, 0x11, (byte)0xE0})
    );

    private static final Set<String> NO_SIGNATURE_EXTENSIONS = Set.of(
        "txt", "csv", "md", "json", "xml", "html", "svg"
    );

    private FileTypeSignature() {}

    /**
     * 校验文件内容是否匹配扩展名预期签名
     * @param file 上传文件
     * @param extension 文件扩展名（不含点，小写）
     * @return true 如果签名匹配或该类型无需签名校验
     */
    public static boolean validate(final MultipartFile file, final String extension) throws IOException {
        final String ext = extension.toLowerCase(Locale.ROOT);
        if (NO_SIGNATURE_EXTENSIONS.contains(ext)) {
            return true;
        }
        final byte[] expected = SIGNATURES.get(ext);
        if (expected == null) {
            return false; // 未知扩展名，拒绝
        }
        try (InputStream is = file.getInputStream()) {
            final byte[] header = new byte[expected.length];
            final int read = is.read(header);
            return read >= expected.length && java.util.Arrays.equals(header, expected);
        }
    }
}
