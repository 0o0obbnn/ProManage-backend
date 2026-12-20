package com.promanage.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 文件上传配置属性类。
 * <p>
 * 从 application.yml 中读取 promanage.upload 配置项。
 * </p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "promanage.upload")
public class UploadProperties {

    /**
     * 最大文件大小（字节）
     */
    private long maxFileSize = 524_288_000L; // 默认 500MB

    /**
     * 允许的文件类型白名单（扩展名）
     */
    private List<String> allowedTypes = new ArrayList<>(
            List.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
                    "txt", "md", "csv", "json", "xml", "html",
                    "png", "jpg", "jpeg", "gif", "svg", "zip", "rar")
    );
}
