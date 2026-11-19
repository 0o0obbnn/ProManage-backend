package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.preview.DocumentPreviewRenderer;
import com.promanage.service.preview.PdfPreviewRenderer;
import com.promanage.service.preview.TextPreviewRenderer;
import com.promanage.service.preview.UnsupportedPreviewRenderer;
import com.promanage.service.IDocumentPreviewService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Document preview service implementation.
 * <p>
 * Delegates rendering to a chain of {@link DocumentPreviewRenderer} strategies
 * in order: Text -> PDF -> Unsupported fallback.
 * </p>
 */
@Service
public class DocumentPreviewServiceImpl implements IDocumentPreviewService {

    private final List<DocumentPreviewRenderer> rendererChain;

    public DocumentPreviewServiceImpl() {
        this.rendererChain = List.of(
                new TextPreviewRenderer(),
                new PdfPreviewRenderer(),
                new UnsupportedPreviewRenderer()
        );
    }

    @Override
    public PreviewResult preview(final Document document) {
        for (final DocumentPreviewRenderer renderer : rendererChain) {
            final PreviewResult result = renderer.render(document);
            if (result != null) {
                return result;
            }
        }
        // Should never reach here because UnsupportedPreviewRenderer always returns non-null
        return PreviewResult.unsupported(
                document != null ? document.getId() : null,
                "No renderer could handle the document"
        );
    }
}
