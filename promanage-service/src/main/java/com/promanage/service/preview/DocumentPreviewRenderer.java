package com.promanage.service.preview;

import com.promanage.service.entity.Document;
import com.promanage.service.service.IDocumentPreviewService.PreviewResult;

/**
 * Strategy interface for rendering document previews.
 * <p>
 * Implementations handle specific content types and return a {@link PreviewResult}
 * indicating whether the document was successfully rendered.
 * </p>
 */
public interface DocumentPreviewRenderer {

    /**
     * Attempt to render a preview for the given document.
     *
     * @param document the document entity
     * @return preview result; if this renderer cannot handle the document,
     *         it must return {@code null} so the next renderer in the chain is tried
     */
    PreviewResult render(Document document);
}
