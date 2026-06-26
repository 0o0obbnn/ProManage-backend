package com.promanage.service.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Time;
import co.elastic.clients.elasticsearch.core.DeleteRequest;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.HighlightField;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.promanage.common.result.PageResult;
import com.promanage.service.ISearchService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Elasticsearch-backed search backend. Queries return empty results when the cluster is
 * unreachable. All indexing operations are fire-and-forget with logging on failure.
 */
@Slf4j
@Component
@ConditionalOnBean(ElasticsearchClient.class)
@RequiredArgsConstructor
public class ElasticsearchSearchBackend implements SearchBackend {

  private static final String INDEX_NAME = "promanage_search";

  private final ElasticsearchClient esClient;

  @Override
  public PageResult<ISearchService.SearchResult> globalSearch(
      String keyword, String types, List<Long> projectIds, Integer page, Integer pageSize) {
    if (!isAvailable() || !StringUtils.hasText(keyword)) {
      return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
    }

    try {
      var boolQuery = buildBoolQuery(keyword, types, projectIds);

      SearchRequest request =
          SearchRequest.of(
              b ->
                  b.index(INDEX_NAME)
                      .query(boolQuery.build()._toQuery())
                      .from((page - 1) * pageSize)
                      .size(pageSize)
                      .timeout("5s")
                      .highlight(
                          h ->
                              h.fields(
                                      "title",
                                      HighlightField.of(hf -> hf.preTags("<mark>").postTags("</mark>")))
                                  .fields(
                                      "content",
                                      HighlightField.of(
                                          hf -> hf.preTags("<mark>").postTags("</mark>")))));

      SearchResponse<SearchIndexDocument> response = esClient.search(request, SearchIndexDocument.class);
      return mapHitsToPageResult(response, page, pageSize);
    } catch (IOException e) {
      log.warn("Elasticsearch global search failed, returning empty results: {}", e.getMessage());
      return PageResult.of(new ArrayList<>(), 0L, page, pageSize);
    }
  }

  @Override
  public PageResult<ISearchService.SearchResult> searchDocuments(
      String keyword, Long projectId, Integer page, Integer pageSize) {
    return globalSearch(keyword, "document", projectId == null ? null : List.of(projectId), page, pageSize);
  }

  @Override
  public boolean isAvailable() {
    try {
      return esClient.ping().value();
    } catch (Exception e) {
      return false;
    }
  }

  /**
   * Index a document into Elasticsearch. Failures are logged and swallowed.
   */
  public void indexDocument(SearchIndexDocument document) {
    if (!isAvailable()) {
      return;
    }
    try {
      IndexRequest<SearchIndexDocument> request =
          IndexRequest.of(
              b ->
                  b.index(INDEX_NAME)
                      .id(document.getType() + ":" + document.getId())
                      .document(document));
      esClient.index(request);
      log.debug("Indexed document: {}:{}", document.getType(), document.getId());
    } catch (IOException e) {
      log.warn("Search index update failed for {}:{}, error={}", document.getType(), document.getId(), e.getMessage());
      log.debug("Search index update exception stack trace", e);
    }
  }

  /**
   * Remove a document from the Elasticsearch index. Failures are logged and swallowed.
   */
  public void deleteDocument(String type, Long id) {
    if (!isAvailable()) {
      return;
    }
    try {
      DeleteRequest request =
          DeleteRequest.of(b -> b.index(INDEX_NAME).id(type + ":" + id));
      esClient.delete(request);
      log.debug("Deleted document from index: {}:{}", type, id);
    } catch (IOException e) {
      log.warn("Search index delete failed for {}:{}, error={}", type, id, e.getMessage());
      log.debug("Search index delete exception stack trace", e);
    }
  }

  private co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery.Builder buildBoolQuery(
      String keyword, String types, List<Long> projectIds) {
    var boolQuery = new co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery.Builder();

    // Must match keyword in title or content
    boolQuery.must(
        m ->
            m.multiMatch(
                mm ->
                    mm.query(keyword)
                        .fields("title^2", "content")
                        .type(co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType.BestFields)));

    // Type filter
    if (StringUtils.hasText(types) && !"all".equalsIgnoreCase(types.trim())) {
      List<String> typeList = java.util.Arrays.stream(types.split(",")).map(String::trim).toList();
      boolQuery.filter(f -> f.terms(t -> t.field("type").terms(tt -> tt.value(typeList.stream().map(co.elastic.clients.elasticsearch._types.FieldValue::of).toList()))));
    }

    // Project filter
    if (projectIds != null && !projectIds.isEmpty()) {
      boolQuery.filter(
          f ->
              f.terms(
                  t ->
                      t.field("projectId")
                          .terms(
                              tt ->
                                  tt.value(
                                      projectIds.stream()
                                          .map(co.elastic.clients.elasticsearch._types.FieldValue::of)
                                          .toList()))));
    }

    return boolQuery;
  }

  private PageResult<ISearchService.SearchResult> mapHitsToPageResult(
      SearchResponse<SearchIndexDocument> response, Integer page, Integer pageSize) {
    List<ISearchService.SearchResult> results = new ArrayList<>();
    long total = response.hits().total() != null ? response.hits().total().value() : 0;

    for (Hit<SearchIndexDocument> hit : response.hits().hits()) {
      SearchIndexDocument doc = hit.source();
      if (doc == null) {
        continue;
      }
      String highlighted =
          Optional.ofNullable(hit.highlight())
              .map(h -> h.get("content"))
              .filter(list -> !list.isEmpty())
              .map(list -> list.get(0))
              .orElse(doc.getContent());

      results.add(
          new ISearchService.SearchResult(
              doc.getType(),
              doc.getId(),
              doc.getTitle(),
              doc.getContent(),
              highlighted,
              doc.getCreatorName(),
              doc.getCreateTime() != null ? doc.getCreateTime().toString() : null,
              doc.getUpdateTime() != null ? doc.getUpdateTime().toString() : null,
              doc.getProjectId(),
              doc.getProjectName()));
    }

    return PageResult.of(results, total, page, pageSize);
  }
}
