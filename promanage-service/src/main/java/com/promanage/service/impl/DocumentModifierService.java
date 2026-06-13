package com.promanage.service.impl;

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

    public String applyAnnotation(Document document, String originalText, String suggestedText) {
        return applyAnnotationWithAnchor(document, originalText, suggestedText, null);
    }

    public String applyAnnotationWithAnchor(Document document, String originalText, String suggestedText, String anchor) {
        if (originalText == null || suggestedText == null) {
            throw new IllegalArgumentException("originalText 和 suggestedText 不能为空");
        }

        String fileUrl = document.getFileUrl();

        // Excel 文件 (.xlsx)
        if (fileUrl != null && fileUrl.toLowerCase().endsWith(".xlsx")) {
            return applyAnnotationToXlsx(fileUrl, originalText, suggestedText, anchor);
        }

        // DOCX 文件
        if (fileUrl != null && fileUrl.toLowerCase().endsWith(".docx")) {
            return applyAnnotationToDocx(fileUrl, originalText, suggestedText);
        }

        // Markdown / 纯文本
        String currentContent = document.getContent() != null ? document.getContent() : "";
        if (!currentContent.contains(originalText)) {
            log.warn("文档 [{}] 内容中未找到原始文本: [{}]，跳过替换", document.getId(), originalText);
            return currentContent;
        }
        String newContent = currentContent.replaceFirst(java.util.regex.Pattern.quote(originalText),
                java.util.regex.Matcher.quoteReplacement(suggestedText));
        log.info("文档 [{}] Markdown 内容已更新：[{}] → [{}]", document.getId(), originalText, suggestedText);
        return newContent;
    }

    public String revertAnnotation(Document document, String originalText, String suggestedText) {
        return revertAnnotationWithAnchor(document, originalText, suggestedText, null);
    }

    public String revertAnnotationWithAnchor(Document document, String originalText, String suggestedText, String anchor) {
        if (originalText == null || suggestedText == null) {
            throw new IllegalArgumentException("originalText 和 suggestedText 不能为空");
        }

        String fileUrl = document.getFileUrl();

        // Excel 文件
        if (fileUrl != null && fileUrl.toLowerCase().endsWith(".xlsx")) {
            return applyAnnotationToXlsx(fileUrl, suggestedText, originalText, anchor);
        }

        // DOCX 文件
        if (fileUrl != null && fileUrl.toLowerCase().endsWith(".docx")) {
            return applyAnnotationToDocx(fileUrl, suggestedText, originalText);
        }

        // Markdown / 纯文本
        String currentContent = document.getContent() != null ? document.getContent() : "";
        if (!currentContent.contains(suggestedText)) {
            log.warn("文档 [{}] 内容中未找到建议文本: [{}]，跳过还原", document.getId(), suggestedText);
            return currentContent;
        }
        String restoredContent = currentContent.replaceFirst(java.util.regex.Pattern.quote(suggestedText),
                java.util.regex.Matcher.quoteReplacement(originalText));
        log.info("文档 [{}] 已撤销批注：[{}] ← [{}]", document.getId(), originalText, suggestedText);
        return restoredContent;
    }

    private String applyAnnotationToXlsx(String fileUrl, String findText, String replaceText, String anchor) {
        Path filePath = resolveLocalPath(fileUrl);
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
                if (anchor != null && !anchor.trim().isEmpty()) {
                    Pattern pattern = Pattern.compile("^([^!]+)!([A-Z]+[0-9]+)$");
                    Matcher matcher = pattern.matcher(anchor.trim());
                    if (matcher.matches()) {
                        String sheetName = matcher.group(1);
                        String cellAddressStr = matcher.group(2);
                        XSSFSheet sheet = workbook.getSheet(sheetName);
                        if (sheet != null) {
                            CellReference cellRef = new CellReference(cellAddressStr);
                            XSSFRow row = sheet.getRow(cellRef.getRow());
                            if (row != null) {
                                XSSFCell cell = row.getCell(cellRef.getCol());
                                if (cell != null && replaceCellContent(cell, findText, replaceText)) {
                                    modified = true;
                                    log.info("Excel [{}] 坐标 [{}] 精准替换成功: [{}] → [{}]", fileUrl, anchor, findText, replaceText);
                                }
                            }
                        }
                    }
                }

                // 2. 若精准匹配失败或未提供坐标，回退为全文检索替换首个匹配单元格
                if (!modified) {
                    outerLoop:
                    for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                        XSSFSheet sheet = workbook.getSheetAt(i);
                        for (Row row : sheet) {
                            for (Cell cell : row) {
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

    private boolean replaceCellContent(XSSFCell cell, String findText, String replaceText) {
        String valStr = getCellStringValue(cell);
        if (valStr.contains(findText)) {
            String replaced = valStr.replaceFirst(Pattern.quote(findText), Matcher.quoteReplacement(replaceText));
            // 根据原类型写回，避免类型污染
            CellType cellType = cell.getCellType();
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
                double cellVal = cell.getNumericCellValue();
                double findVal = Double.parseDouble(findText);
                if (Double.compare(cellVal, findVal) == 0) {
                    try {
                        cell.setCellValue(Double.parseDouble(replaceText));
                    } catch (NumberFormatException e) {
                        cell.setCellValue(replaceText);
                    }
                    return true;
                }
            } catch (NumberFormatException e) {
                // ignore
            }
        }
        return false;
    }

    private String getCellStringValue(XSSFCell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                double num = cell.getNumericCellValue();
                if (num == (long) num) {
                    return String.format("%d", (long) num);
                } else {
                    return String.valueOf(num);
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try {
                    FormulaEvaluator evaluator = cell.getSheet().getWorkbook().getCreationHelper().createFormulaEvaluator();
                    CellValue cellValue = evaluator.evaluate(cell);
                    switch (cellValue.getCellType()) {
                        case STRING: return cellValue.getStringValue();
                        case NUMERIC: return String.valueOf(cellValue.getNumberValue());
                        case BOOLEAN: return String.valueOf(cellValue.getBooleanValue());
                        default: return "";
                    }
                } catch (Exception e) {
                    return cell.getCellFormula();
                }
            default:
                return "";
        }
    }

    private String applyAnnotationToDocx(String fileUrl, String findText, String replaceText) {
        Path filePath = resolveLocalPath(fileUrl);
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
                for (XWPFParagraph paragraph : doc.getParagraphs()) {
                    if (replaceInParagraph(paragraph, findText, replaceText)) {
                        modified = true;
                    }
                }
                for (XWPFTable table : doc.getTables()) {
                    for (XWPFTableRow row : table.getRows()) {
                        for (XWPFTableCell cell : row.getTableCells()) {
                            for (XWPFParagraph para : cell.getParagraphs()) {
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

    private boolean replaceInParagraph(XWPFParagraph paragraph, String findText, String replaceText) {
        List<XWPFRun> runs = paragraph.getRuns();
        if (runs == null || runs.isEmpty()) return false;

        StringBuilder fullText = new StringBuilder();
        for (XWPFRun run : runs) {
            String t = run.getText(0);
            if (t != null) fullText.append(t);
        }

        if (!fullText.toString().contains(findText)) {
            return false;
        }

        String replaced = fullText.toString().replaceFirst(
                java.util.regex.Pattern.quote(findText),
                java.util.regex.Matcher.quoteReplacement(replaceText));

        for (int i = 0; i < runs.size(); i++) {
            XWPFRun run = runs.get(i);
            if (i == 0) {
                run.setText(replaced, 0);
            } else {
                run.setText("", 0);
            }
        }
        return true;
    }

    private Path resolveLocalPath(String fileUrl) {
        if (fileUrl == null) return null;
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
