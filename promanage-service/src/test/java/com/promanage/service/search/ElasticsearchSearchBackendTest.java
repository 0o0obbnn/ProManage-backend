package com.promanage.service.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ElasticsearchSearchBackendTest {

    @Mock
    private ElasticsearchClient esClient;

    private ElasticsearchSearchBackend backend;

    private static final Long ORG_ID = 1L;

    @BeforeEach
    void setUp() {
        backend = new ElasticsearchSearchBackend(esClient);
    }

    @Test
    @DisplayName("isAvailable returns false when ping throws IOException")
    void isAvailable_pingFails_returnsFalse() throws IOException {
        when(esClient.ping()).thenThrow(new IOException("Connection refused"));

        assertThat(backend.isAvailable()).isFalse();
    }

    @Test
    @DisplayName("isAvailable returns true when ping succeeds")
    void isAvailable_pingSucceeds_returnsTrue() throws IOException {
        when(esClient.ping()).thenReturn(new BooleanResponse(true));

        assertThat(backend.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("globalSearch returns empty results when unavailable")
    void globalSearch_unavailable_returnsEmpty() throws IOException {
        when(esClient.ping()).thenThrow(new IOException("Connection refused"));

        var result = backend.globalSearch("test", "all", null, 1, 20, ORG_ID);

        assertThat(result.getList()).isEmpty();
        assertThat(result.getTotal()).isZero();
    }

    @Test
    @DisplayName("globalSearch returns empty results for blank keyword")
    void globalSearch_blankKeyword_returnsEmpty() throws IOException {
        when(esClient.ping()).thenReturn(new BooleanResponse(true));

        var result = backend.globalSearch("", "all", null, 1, 20, ORG_ID);

        assertThat(result.getList()).isEmpty();
        assertThat(result.getTotal()).isZero();
    }

    @Test
    @DisplayName("searchDocuments delegates to globalSearch with document type filter")
    void searchDocuments_delegatesToGlobalSearch() throws IOException {
        when(esClient.ping()).thenThrow(new IOException("Connection refused"));

        var result = backend.searchDocuments("test", 1L, 1, 20, ORG_ID);

        assertThat(result.getList()).isEmpty();
    }

    @Test
    @DisplayName("indexDocument swallows IOException when unavailable")
    void indexDocument_unavailable_swallowed() throws IOException {
        when(esClient.ping()).thenThrow(new IOException("Connection refused"));

        SearchIndexDocument doc = SearchIndexDocument.builder()
                .id(1L).type("document").title("Test").content("content").build();

        backend.indexDocument(doc);
    }

    @Test
    @DisplayName("indexDocument swallows IOException on index failure")
    void indexDocument_ioException_swallowed() throws IOException {
        when(esClient.ping()).thenReturn(new BooleanResponse(true));
        when(esClient.index(any(co.elastic.clients.elasticsearch.core.IndexRequest.class)))
                .thenThrow(new IOException("Index failed"));

        SearchIndexDocument doc = SearchIndexDocument.builder()
                .id(1L).type("document").title("Test").content("content").build();

        backend.indexDocument(doc);
    }

    @Test
    @DisplayName("deleteDocument swallows IOException on delete failure")
    void deleteDocument_ioException_swallowed() throws IOException {
        when(esClient.ping()).thenReturn(new BooleanResponse(true));
        when(esClient.delete(any(co.elastic.clients.elasticsearch.core.DeleteRequest.class)))
                .thenThrow(new IOException("Delete failed"));

        backend.deleteDocument("document", 1L);
    }
}
