package com.promanage.service.preview;

import com.promanage.service.entity.Document;
import com.promanage.service.service.IDocumentPreviewService.PreviewResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Extracts text from PDF bytes for preview rendering.
 * <p>
 * Currently returns an unsupported result since no PDF parser dependency
 * (e.g. Apache PDFBox, iText) is present in the project. When a parser
 * is added, this renderer should extract text from {@code document.getContentBytes()}
 * and return a supported {@link PreviewResult}.
 * </p>
 */
@Slf4j
@Component
public class PdfPreviewRenderer implements DocumentPreviewRenderer {

    private static final String PDF_MIME_TYPE = "application/pdf";

    @Override
    public PreviewResult render(Document document) {
        if (document == null || document.getId() == null) {
            return null;
        }

        String contentType = document.getContentType();
        if (contentType == null || !contentType.equalsIgnoreCase(PDF_MIME_TYPE)) {
            return null;
        }

        // TODO: Integrate Apache PDFBox or iText to extract text from document.getContentBytes()
        log.debug("PDF preview not yet implemented for documentId={}", document.getId());
        return PreviewResult.unsupported(
                document.getId(),
                "Preview not supported for binary content type: " + PDF_MIME_TYPE
                        + " (PDF preview requires a parser library such as PDFBox or iText)"
        );
    }
}
