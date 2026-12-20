package com.promanage.service.search;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO representing a document or task in the search index.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexDocument {

  /** Unique identifier of the indexed entity. */
  private Long id;

  /** Entity type: "document" or "task". */
  private String type;

  /** Title or name of the entity. */
  private String title;

  /** Full text content or description. */
  private String content;

  /** ID of the project this entity belongs to. */
  private Long projectId;

  /** Name of the project. */
  private String projectName;

  /** ID of the creator/reporter. */
  private Long creatorId;

  /** Name of the creator/reporter. */
  private String creatorName;

  /** Creation timestamp. */
  private LocalDateTime createTime;

  /** Last update timestamp. */
  private LocalDateTime updateTime;
}
