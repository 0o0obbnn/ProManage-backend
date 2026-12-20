package com.promanage.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DocumentDownloadInfoResponse {

    @JsonProperty("file_url")
    private String fileUrl;

    @JsonProperty("file_name")
    private String fileName;

    @JsonProperty("file_size")
    private Long fileSize;

    @JsonProperty("content_type")
    private String contentType;

    public static DocumentDownloadInfoResponse from(final DocumentDownloadInfo info) {
        return DocumentDownloadInfoResponse.builder()
                .fileUrl(info.getFileUrl())
                .fileName(info.getFileName())
                .fileSize(info.getFileSize())
                .contentType(info.getContentType())
                .build();
    }
}
