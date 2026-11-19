package com.promanage.service.impl;

import java.util.Locale;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档内容修改服务
 * <p>
 * 采纳批注建议后，自动将文档中的 originalText 替换为 suggestedText。
 * 支持 Excel (.xlsx)、Word (.docx) 和 Markdown/纯文本。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentModifierService {

    private final DocumentMapper documentMapper;

    public String applyAnnotation(final Document document, final String originalText, final String suggestedText) {
        return applyAnnotationWithAnchor(document, originalText, suggestedText, null);
    }

    public String applyAnnotationWithAnchor(final Document document, final String originalText, final String suggestedText, final String anchor) {
        if (originalText == null || suggestedText == null) {
            throw new IllegalArgumentException("originalText 和 suggestedText 不能为空");
        }

        final String fileUrl = document.getFileUrl();

        // Excel 文件 (.xlsx)
        if (fileUrl != null && fileUrl.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            return applyAnnotationToXlsx(fileUrl, originalText, suggestedText, anchor);
        }

        // DOCX 文件
        if (fileUrl != null && fileUrl.toLowerCase(Locale.ROOT).endsWith(".docx")) {
            return applyAnnotationToDocx(fileUrl, originalText, suggestedText);
        }

        // Markdown / 纯文本
        final String currentContent = document.getContent() != null ? document.getContent() : "";
        if (!currentContent.contains(originalText)) {
            log.warn("文档 [{}] 内容中未找到原始文本: [{}]，跳过替换", document.getId(), originalText);
            return currentContent;
        }
        final String newContent = currentContent.replaceFirst(java.util.regex.Pattern.quote(originalText),
                java.util.regex.Matcher.quoteReplacement(suggestedText));
        log.info("文档 [{}] Markdown 内容已更新：[{}] → [{}]", document.getId(), originalText, suggestedText);
        return newContent;
    }

    public String revertAnnotation(final Document document, final String originalText, final String suggestedText) {
        return revertAnnotationWithAnchor(document, originalText, suggestedText, null);
    }

    public String revertAnnotationWithAnchor(final Document document, final String originalText, final String suggestedText, final String anchor) {
        if (originalText == null || suggestedText == null) {
            throw new IllegalArgumentException("originalText 和 suggestedText 不能为空");
        }

        final String fileUrl = document.getFileUrl();

        // Excel 文件
        if (fileUrl != null && fileUrl.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            return applyAnnotationToXlsx(fileUrl, suggestedText, originalText, anchor);
        }

        // DOCX 文件
        if (fileUrl != null && fileUrl.toLowerCase(Locale.ROOT).endsWith(".docx")) {
            return applyAnnotationToDocx(fileUrl, suggestedText, originalText);
        }

        // Markdown / 纯文本
        final String currentContent = document.getContent() != null ? document.getContent() : "";
        if (!currentContent.contains(suggestedText)) {
            log.warn("文档 [{}] 内容中未找到建议文本: [{}]，跳过还原", document.getId(), suggestedText);
            return currentContent;
        }
        final String restoredContent = currentContent.replaceFirst(java.util.regex.Pattern.quote(suggestedText),
                java.util.regex.Matcher.quoteReplacement(originalText));
        log.info("文档 [{}] 已撤销批注：[{}] ← [{}]", document.getId(), originalText, suggestedText);
        return restoredContent;
    }

    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    private String applyAnnotationToXlsx(final String fileUrl, final String findText, final String replaceText, final String anchor) {
        final Path filePath = resolveLocalPath(fileUrl);
        if (filePath == null || !Files.exists(filePath)) {
            log.warn("Excel 文件不存在，跳过 POI 替换: {}", fileUrl);
            return fileUrl;
        }

        try {
            XSSFWorkbook workbook;
            try (InputStream fis = Files.newInputStream(filePath)) {
                workbook = new XSSFWorkbook(fis);
            }
            boolean modified = false;
            try (workbook) {
                // 1. 尝试使用精准坐标定位
                if (anchor != null && !anchor.isBlank()) {
                    final Matcher matcher = Pattern.compile("^([^!]+)!([A-Z]+[0-9]+)$").matcher(anchor.trim());
                    final XSSFSheet sheet = matcher.matches()
                            ? workbook.getSheet(matcher.group(1)) : null;
                    final XSSFRow row = sheet != null
                            ? sheet.getRow(new CellReference(matcher.group(2)).getRow()) : null;
                    final XSSFCell cell = row != null
                            ? row.getCell(new CellReference(matcher.group(2)).getCol()) : null;
                    if (cell != null && replaceCellContent(cell, findText, replaceText)) {
                        modified = true;
                        log.info("Excel [{}] 坐标 [{}] 精准替换成功: [{}] → [{}]", fileUrl, anchor, findText, replaceText);
                    }
                }

                // 2. 若精准匹配失败或未提供坐标，回退为全文检索替换首个匹配单元格
                if (!modified) {
                    outerLoop:
                    for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                        final XSSFSheet sheet = workbook.getSheetAt(i);
                        for (final Row row : sheet) {
                            for (final Cell cell : row) {
                                if (cell instanceof XSSFCell && replaceCellContent((XSSFCell) cell, findText, replaceText)) {
                                    modified = true;
                                    log.info("Excel [{}] 全文匹配替换成功: [{}] → [{}]", fileUrl, findText, replaceText);
                                    break outerLoop;
                                }
                            }
                        }
                    }
                }

                // 3. 执行公式重算并写回
                if (modified) {
                    workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
                    try (OutputStream fos = Files.newOutputStream(filePath)) {
                        workbook.write(fos);
                    }
                } else {
                    log.warn("Excel [{}] 中未找到目标文本: [{}]", fileUrl, findText);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("修改 Excel 文件失败: " + e.getMessage(), e);
        }

        return fileUrl;
    }

    private boolean replaceCellContent(final XSSFCell cell, final String findText, final String replaceText) {
        final String valStr = getCellStringValue(cell);
        if (valStr.contains(findText)) {
            final String replaced = valStr.replaceFirst(Pattern.quote(findText), Matcher.quoteReplacement(replaceText));
            // 根据原类型写回，避免类型污染
            final CellType cellType = cell.getCellType();
            if (cellType == CellType.NUMERIC) {
                try {
                    cell.setCellValue(Double.parseDouble(replaced));
                } catch (NumberFormatException e) {
                    cell.setCellValue(replaced);
                }
            } else {
                cell.setCellValue(replaced);
            }
            return true;
        }

        // 若为数值单元格，尝试直接数值比对（处理 10.0 vs 10 等格式差异）
        if (cell.getCellType() == CellType.NUMERIC) {
            try {
                final double cellVal = cell.getNumericCellValue();
                final double findVal = Double.parseDouble(findText);
                if (Double.compare(cellVal, findVal) == 0) {
                    try {
                        cell.setCellValue(Double.parseDouble(replaceText));
                    } catch (NumberFormatException e) {
                        cell.setCellValue(replaceText);
                    }
                    return true;
                }
            } catch (NumberFormatException e) {
                log.debug("单元格数值与查找文本不一致，跳过数值替换: {}", e.getMessage());
            }
        }
        return false;
    }

    private String getCellStringValue(final XSSFCell cell) {
        if (cell == null) {
            return "";
        }
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                final double num = cell.getNumericCellValue();
                if (num == (long) num) {
                    return String.format("%d", (long) num);
                } else {
                    return String.valueOf(num);
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return evaluateFormulaCell(cell);
            default:
                return "";
        }
    }

    private String evaluateFormulaCell(final XSSFCell cell) {
        try {
            final FormulaEvaluator evaluator = cell.getSheet().getWorkbook().getCreationHelper().createFormulaEvaluator();
            final CellValue cellValue = evaluator.evaluate(cell);
            switch (cellValue.getCellType()) {
                case STRING: return cellValue.getStringValue();
                case NUMERIC: return String.valueOf(cellValue.getNumberValue());
                case BOOLEAN: return String.valueOf(cellValue.getBooleanValue());
                default: return "";
            }
        } catch (Exception e) {
            return cell.getCellFormula();
        }
    }

    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    private String applyAnnotationToDocx(final String fileUrl, final String findText, final String replaceText) {
        final Path filePath = resolveLocalPath(fileUrl);
        if (filePath == null || !Files.exists(filePath)) {
            log.warn("DOCX 文件不存在，跳过 POI 替换: {}", fileUrl);
            return fileUrl;
        }

        try {
            XWPFDocument doc;
            try (InputStream fis = Files.newInputStream(filePath)) {
                doc = new XWPFDocument(fis);
            }
            boolean modified = false;
            try (doc) {
                for (final XWPFParagraph paragraph : doc.getParagraphs()) {
                    if (replaceInParagraph(paragraph, findText, replaceText)) {
                        modified = true;
                    }
                }
                for (final XWPFTable table : doc.getTables()) {
                    for (final XWPFTableRow row : table.getRows()) {
                        for (final XWPFTableCell cell : row.getTableCells()) {
                            for (final XWPFParagraph para : cell.getParagraphs()) {
                                if (replaceInParagraph(para, findText, replaceText)) {
                                    modified = true;
                                }
                            }
                        }
                    }
                }

                if (modified) {
                    try (OutputStream fos = Files.newOutputStream(filePath)) {
                        doc.write(fos);
                    }
                    log.info("DOCX [{}] 已完成文本替换: [{}] → [{}]", fileUrl, findText, replaceText);
                } else {
                    log.warn("DOCX [{}] 中未找到目标文本: [{}]", fileUrl, findText);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("修改 DOCX 文件失败: " + e.getMessage(), e);
        }
        return fileUrl;
    }

    private boolean replaceInParagraph(final XWPFParagraph paragraph, final String findText, final String replaceText) {
        final List<XWPFRun> runs = paragraph.getRuns();
        if (runs == null || runs.isEmpty()) {
            return false;
        }

        final StringBuilder fullText = new StringBuilder();
        for (final XWPFRun run : runs) {
            final String t = run.getText(0);
            if (t != null) {
                fullText.append(t);
            }
        }

        if (!fullText.toString().contains(findText)) {
            return false;
        }

        final String replaced = fullText.toString().replaceFirst(
                java.util.regex.Pattern.quote(findText),
                java.util.regex.Matcher.quoteReplacement(replaceText));

        for (int i = 0; i < runs.size(); i++) {
            final XWPFRun run = runs.get(i);
            if (i == 0) {
                run.setText(replaced, 0);
            } else {
                run.setText("", 0);
            }
        }
        return true;
    }

    private Path resolveLocalPath(final String fileUrl) {
        if (fileUrl == null) {
            return null;
        }
        try {
            if (fileUrl.startsWith("file:")) {
                return Paths.get(URI.create(fileUrl));
            }
        } catch (Exception e) {
            log.warn("无法解析 fileUrl 作为 URI: {}", fileUrl, e);
        }
        return Paths.get(fileUrl);
    }
}
