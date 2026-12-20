package com.promanage.service.search;

import com.promanage.common.result.PageResult;
import com.promanage.service.ISearchService;
import java.util.List;

/**
 * Abstract search backend interface supporting both database and Elasticsearch implementations.
 */
public interface SearchBackend {

  /**
   * Perform a global search across all indexed types.
   *
   * @param keyword   the search keyword
   * @param types     comma-separated type filter (e.g. "document,task")
   * @param projectIds list of project IDs to filter by
   * @param page      page number (1-based)
   * @param pageSize  page size
   * @param organizationId 组织ID（SP-2 S1 租户隔离必传）
   * @return paginated search results
   */
  PageResult<ISearchService.SearchResult> globalSearch(
      String keyword, String types, List<Long> projectIds, Integer page, Integer pageSize,
      Long organizationId);

  /**
   * Search documents only.
   *
   * @param keyword   the search keyword
   * @param projectId project ID filter (nullable)
   * @param page      page number (1-based)
   * @param pageSize  page size
   * @param organizationId 组织ID（SP-2 S1 租户隔离必传）
   * @return paginated document results
   */
  PageResult<ISearchService.SearchResult> searchDocuments(
      String keyword, Long projectId, Integer page, Integer pageSize, Long organizationId);

  /**
   * Returns true if this backend is currently available for queries.
   */
  boolean isAvailable();
}
