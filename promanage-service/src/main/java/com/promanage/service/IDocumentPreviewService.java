package com.promanage.service;

import com.promanage.service.entity.Document;

/**
 * Document preview service interface.
 * <p>
 * Provides preview rendering for text-backed content types:
 * markdown, html, rich_text, and text.
 * Returns an explicit unsupported result for binary formats
 * until a conversion engine is selected.
 * </p>
 */
public interface IDocumentPreviewService {

    /**
     * Generate an HTML preview for the given document.
     *
     * @param document the document entity (must have contentType and content set)
     * @return preview result containing rendered HTML or an unsupported indicator
     */
    PreviewResult preview(Document document);

    /**
     * Preview result value object.
     */
    record PreviewResult(
            Long documentId,
            String previewType,
            String content,
            boolean supported,
            String reason
    ) {
        /**
         * Create a supported preview result.
         */
        public static PreviewResult supported(final Long documentId, final String previewType, final String content) {
            return new PreviewResult(documentId, previewType, content, true, null);
        }

        /**
         * Create an unsupported preview result.
         */
        public static PreviewResult unsupported(final Long documentId, final String reason) {
            return new PreviewResult(documentId, null, null, false, reason);
        }
    }
}
