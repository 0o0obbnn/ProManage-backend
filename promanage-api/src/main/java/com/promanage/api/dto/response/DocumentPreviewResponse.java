package com.promanage.api.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

/**
 * Document preview response DTO.
 * <p>
 * Returns rendered HTML content for text-backed document types
 * (markdown, html, rich_text, text) and an unsupported indicator
 * for binary content types.
 * </p>
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DocumentPreviewResponse {

    @JsonProperty("documentId")
    private Long documentId;

    @JsonProperty("previewType")
    private String previewType;

    @JsonProperty("content")
    private String content;

    @JsonProperty("supported")
    private boolean supported;

    @JsonProperty("reason")
    private String reason;
}
