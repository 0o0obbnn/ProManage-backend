package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Notification rule create/update request DTO
 */
@Data
@Schema(description = "Notification rule request")
public class NotificationRuleRequest {

    @Schema(description = "Event type code, e.g. TASK_ASSIGNED, DOCUMENT_UPDATED", example = "TASK_ASSIGNED")
    private String eventType;

    @Schema(description = "Notification channel: IN_APP, EMAIL, WEBHOOK", example = "IN_APP")
    private String channel;

    @Schema(description = "Whether the rule is active", example = "true")
    private Boolean enabled;

    @Schema(description = "Digest mode: INSTANT, DIGEST_15M, DIGEST_1H, DIGEST_1D", example = "INSTANT")
    private String digestMode;

    @Schema(description = "Digest window in minutes; INSTANT=0", example = "15")
    private Integer digestWindowMinutes;
}
