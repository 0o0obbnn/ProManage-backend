package com.promanage.service.search;

import com.promanage.service.entity.Project;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ProjectMapper;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Service responsible for indexing documents and tasks into the search backend.
 * All indexing operations are isolated from business persistence — failures are caught
 * and logged but never propagated to callers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchIndexingService {

  private final Optional<ElasticsearchSearchBackend> esBackend;
  private final ProjectMapper projectMapper;

  /**
   * Index a document after creation or update.
   */
  public void indexDocument(final Document document) {
    esBackend.ifPresent(
        backend -> {
          try {
            final SearchIndexDocument indexDoc = mapDocumentToIndex(document);
            backend.indexDocument(indexDoc);
          } catch (Exception e) {
            log.warn("Search index update skipped for document id={}, error={}", document.getId(), e.getMessage());
            log.debug("Search index update exception stack trace", e);
          }
        });
  }

  /**
   * Remove a document from the search index after deletion.
   */
  public void deleteDocument(final Long documentId) {
    esBackend.ifPresent(
        backend -> {
          try {
            backend.deleteDocument("document", documentId);
          } catch (Exception e) {
            log.warn("Search index delete skipped for document id={}, error={}", documentId, e.getMessage());
            log.debug("Search index delete exception stack trace", e);
          }
        });
  }

  /**
   * Index a task after creation or update.
   */
  public void indexTask(final Task task) {
    esBackend.ifPresent(
        backend -> {
          try {
            final SearchIndexDocument indexDoc = mapTaskToIndex(task);
            backend.indexDocument(indexDoc);
          } catch (Exception e) {
            log.warn("Search index update skipped for task id={}, error={}", task.getId(), e.getMessage());
            log.debug("Search index update exception stack trace", e);
          }
        });
  }

  /**
   * Remove a task from the search index after deletion.
   */
  public void deleteTask(final Long taskId) {
    esBackend.ifPresent(
        backend -> {
          try {
            backend.deleteDocument("task", taskId);
          } catch (Exception e) {
            log.warn("Search index delete skipped for task id={}, error={}", taskId, e.getMessage());
            log.debug("Search index delete exception stack trace", e);
          }
        });
  }

  private SearchIndexDocument mapDocumentToIndex(final Document document) {
    String projectName = null;
    if (document.getProjectId() != null) {
      try {
        final Project project = projectMapper.selectById(document.getProjectId());
        if (project != null) {
          projectName = project.getName();
        }
      } catch (Exception e) {
        log.warn("Failed to resolve project name for document id={}", document.getId(), e);
      }
    }

    return SearchIndexDocument.builder()
        .id(document.getId())
        .type("document")
        .title(document.getTitle())
        .content(document.getContent())
        .projectId(document.getProjectId())
        .projectName(projectName)
        .creatorId(document.getCreatorId())
        .creatorName(null)
        .createTime(document.getCreateTime() != null ? document.getCreateTime() : LocalDateTime.now())
        .updateTime(document.getUpdateTime())
        .build();
  }

  private SearchIndexDocument mapTaskToIndex(final Task task) {
    String projectName = null;
    if (task.getProjectId() != null) {
      try {
        final Project project = projectMapper.selectById(task.getProjectId());
        if (project != null) {
          projectName = project.getName();
        }
      } catch (Exception e) {
        log.warn("Failed to resolve project name for task id={}", task.getId(), e);
      }
    }

    return SearchIndexDocument.builder()
        .id(task.getId())
        .type("task")
        .title(task.getTitle())
        .content(task.getDescription())
        .projectId(task.getProjectId())
        .projectName(projectName)
        .creatorId(task.getReporterId())
        .creatorName(null)
        .createTime(task.getCreateTime() != null ? task.getCreateTime() : LocalDateTime.now())
        .updateTime(task.getUpdateTime())
        .build();
  }
}
