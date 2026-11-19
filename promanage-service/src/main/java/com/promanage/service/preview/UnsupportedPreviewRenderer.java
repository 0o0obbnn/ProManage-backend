package com.promanage.service.preview;

import com.promanage.service.entity.Document;
import com.promanage.service.IDocumentPreviewService.PreviewResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Fallback renderer that returns an unsupported result for all documents.
 * <p>
 * This renderer is the last in the chain and acts as a catch-all for
 * content types that no other renderer can handle.
 * </p>
 */
@Slf4j
@Component
public class UnsupportedPreviewRenderer implements DocumentPreviewRenderer {

    @Override
    public PreviewResult render(final Document document) {
        if (document == null || document.getId() == null) {
            return PreviewResult.unsupported(null, "Document is null or missing ID");
        }

        final String contentType = document.getContentType();
        if (contentType == null || contentType.isBlank()) {
            return PreviewResult.unsupported(
                    document.getId(),
                    "Preview not supported: content type is empty"
            );
        }

        return PreviewResult.unsupported(
                document.getId(),
                "Preview not supported for binary content type: " + contentType
        );
    }
}
