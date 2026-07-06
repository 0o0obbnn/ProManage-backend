package com.promanage.service.impl;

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

    private FileTypeSignature() {}

    private static final Map<String, byte[]> SIGNATURES = Map.of(
        "pdf",  new byte[]{0x25, 0x50, 0x44, 0x46},                    // %PDF
        "png",  new byte[]{(byte)0x89, 0x50, 0x4E, 0x47},              // \x89PNG
        "jpg",  new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF},        // \xFF\xD8\xFF
        "jpeg", new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF},
        "gif",  new byte[]{0x47, 0x49, 0x46, 0x38},                     // GIF8
        "docx", new byte[]{0x50, 0x4B, 0x03, 0x04},                    // PK\x03\x04 (ZIP/OOXML)
        "xlsx", new byte[]{0x50, 0x4B, 0x03, 0x04},
        "pptx", new byte[]{0x50, 0x4B, 0x03, 0x04},
        "zip",  new byte[]{0x50, 0x4B, 0x03, 0x04},
        "doc",  new byte[]{(byte)0xD0, (byte)0xCF, 0x11, (byte)0xE0}   // OLE Compound
    );

    // 这些扩展名无固定文件头签名，跳过 Magic Number 校验（仅依赖扩展名白名单）
    private static final Set<String> NO_SIGNATURE_EXTENSIONS = Set.of("txt", "csv", "md");

    /**
     * 校验文件内容是否匹配扩展名预期签名
     * @param file 上传文件
     * @param extension 文件扩展名（不含点，小写）
     * @return true 如果签名匹配或该类型无需签名校验
     */
    public static boolean validate(MultipartFile file, String extension) throws IOException {
        String ext = extension.toLowerCase();
        if (NO_SIGNATURE_EXTENSIONS.contains(ext)) {
            return true;
        }
        byte[] expected = SIGNATURES.get(ext);
        if (expected == null) {
            return false; // 未知扩展名，拒绝
        }
        try (InputStream is = file.getInputStream()) {
            byte[] header = new byte[expected.length];
            int read = is.read(header);
            if (read < expected.length) return false;
            for (int i = 0; i < expected.length; i++) {
                if (header[i] != expected[i]) return false;
            }
            return true;
        }
    }
}
