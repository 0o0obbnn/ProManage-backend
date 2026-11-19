package com.promanage.service;

import com.promanage.common.result.PageResult;
import com.promanage.service.dto.response.SearchSuggestionResponse;

import java.util.List;

/**
 * 搜索服务接口
 */
public interface ISearchService {
    
    /**
     * 搜索结果内部类
     */
    class SearchResult {
        private String type;        // 类型: document, project, task
        private Long id;            // ID
        private String title;       // 标题
        private String content;     // 内容
        private String highlightedContent; // 高亮内容
        private String author;      // 作者
        private String createdTime; // 创建时间
        private String updatedTime; // 更新时间
        private Long projectId;     // 项目ID（如果有）
        private String projectName; // 项目名称（如果有）
        
        public SearchResult() {}
        
        public SearchResult(final String type, final Long id, final String title, final String content, 
                          final String highlightedContent, final String author, final String createdTime, 
                          final String updatedTime, final Long projectId, final String projectName) {
            this.type = type;
            this.id = id;
            this.title = title;
            this.content = content;
            this.highlightedContent = highlightedContent;
            this.author = author;
            this.createdTime = createdTime;
            this.updatedTime = updatedTime;
            this.projectId = projectId;
            this.projectName = projectName;
        }
        
        // Getters and Setters
        public String getType() {
            return type;
        }
        
        public void setType(final String type) {
            this.type = type;
        }
        
        public Long getId() {
            return id;
        }
        
        public void setId(final Long id) {
            this.id = id;
        }
        
        public String getTitle() {
            return title;
        }
        
        public void setTitle(final String title) {
            this.title = title;
        }
        
        public String getContent() {
            return content;
        }
        
        public void setContent(final String content) {
            this.content = content;
        }
        
        public String getHighlightedContent() {
            return highlightedContent;
        }
        
        public void setHighlightedContent(final String highlightedContent) {
            this.highlightedContent = highlightedContent;
        }
        
        public String getAuthor() {
            return author;
        }
        
        public void setAuthor(final String author) {
            this.author = author;
        }
        
        public String getCreatedTime() {
            return createdTime;
        }
        
        public void setCreatedTime(final String createdTime) {
            this.createdTime = createdTime;
        }
        
        public String getUpdatedTime() {
            return updatedTime;
        }
        
        public void setUpdatedTime(final String updatedTime) {
            this.updatedTime = updatedTime;
        }
        
        public Long getProjectId() {
            return projectId;
        }
        
        public void setProjectId(final Long projectId) {
            this.projectId = projectId;
        }
        
        public String getProjectName() {
            return projectName;
        }
        
        public void setProjectName(final String projectName) {
            this.projectName = projectName;
        }
    }
    
    /**
     * 全局搜索
     * @param keyword 关键词
     * @param type 类型过滤（可选）
     * @param projectId 项目过滤（可选）
     * @param page 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    default PageResult<SearchResult> globalSearch(final String keyword, final String type, final Long projectId,
                                                  final Integer page, final Integer pageSize) {
        return globalSearch(keyword, type, projectId == null ? null : String.valueOf(projectId), page, pageSize);
    }

    PageResult<SearchResult> globalSearch(String keyword, String types, String projectIds,
                                          Integer page, Integer pageSize);
    
    /**
     * 搜索文档
     * @param keyword 关键词
     * @param projectId 项目过滤（可选）
     * @param page 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    PageResult<SearchResult> searchDocuments(String keyword, Long projectId, 
                                           Integer page, Integer pageSize);
    
    /**
     * 搜索项目
     * @param keyword 关键词
     * @param page 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    PageResult<SearchResult> searchProjects(String keyword, Integer page, Integer pageSize);
    
    /**
     * 搜索任务
     * @param keyword 关键词
     * @param projectId 项目过滤（可选）
     * @param page 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    PageResult<SearchResult> searchTasks(String keyword, Long projectId, 
                                        Integer page, Integer pageSize);
    
    /**
     * 获取搜索建议
     * @param keyword 关键词
     * @return 建议列表
     */
    default List<SearchSuggestionResponse> getSearchSuggestions(final String keyword) {
        return getSearchSuggestions(keyword, null, null, 10);
    }

    List<SearchSuggestionResponse> getSearchSuggestions(String keyword, String types, Long projectId, Integer limit);
    
    /**
     * 高亮显示内容
     * @param content 原始内容
     * @param keyword 关键词
     * @return 高亮后的内容
     */
    String highlightContent(String content, String keyword);
}
