package com.promanage.service.impl;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.TestCase;
import com.promanage.service.mapper.TestCaseMapper;
import com.promanage.service.ITestCaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TestCaseImportExportHelper {

    private final TestCaseMapper testCaseMapper;

    @SuppressWarnings("PMD.ExceptionAsFlowControl") // PMD.ExceptionAsFlowControl 抑制：导入导出按既有设计把业务校验异常统一转为结果错误/外层包装消息
    public String exportTestCases(final Long projectId, final List<Long> testCaseIds, final String format) {
        log.info("Exporting test cases for project: {} in format: {}", projectId, format);

        List<TestCase> testCases = new ArrayList<>();
        if (testCaseIds != null && !testCaseIds.isEmpty()) {
            for (final Long testCaseId : testCaseIds) {
                final TestCase testCase = testCaseMapper.selectById(testCaseId);
                if (testCase != null && !testCase.getDeleted() && testCase.getProjectId().equals(projectId)) {
                    testCases.add(testCase);
                }
            }
        } else {
            final LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TestCase::getProjectId, projectId)
                   .eq(TestCase::getDeleted, false)
                   .orderByDesc(TestCase::getCreateTime);
            testCases = testCaseMapper.selectList(wrapper);
        }

        if (testCases.isEmpty()) {
            throw new BusinessException(ResultCode.TEST_CASE_NOT_FOUND, "没有找到需要导出的测试用例");
        }

        String exportUrl;
        try {
            switch (format.toUpperCase(Locale.ROOT)) {
                case "EXCEL":
                    exportUrl = exportToExcel(testCases);
                    break;
                case "CSV":
                    exportUrl = exportToCsv(testCases);
                    break;
                case "PDF":
                    exportUrl = exportToPdf();
                    break;
                default:
                    throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的导出格式: " + format);
            }
        } catch (Exception e) {
            log.error("Error exporting test cases", e);
            throw new BusinessException("导出测试用例失败: " + e.getMessage(), e);
        }

        log.info("Test cases exported successfully: {}", exportUrl);
        return exportUrl;
    }

    @SuppressWarnings("PMD.ExceptionAsFlowControl") // PMD.ExceptionAsFlowControl 抑制：导入导出按既有设计把业务校验异常统一转为结果错误/外层包装消息
    public ITestCaseService.TestCaseImportResult importTestCases(final Long projectId, final String fileUrl, final Long userId) {
        log.info("Importing test cases for project: {} from file: {}", projectId, fileUrl);

        final ITestCaseService.TestCaseImportResult result = new ITestCaseService.TestCaseImportResult();
        result.setTotalCount(0);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setErrorMessages(new ArrayList<>());

        try {
            if (fileUrl == null || fileUrl.isBlank()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "文件地址不能为空");
            }
            Path path;
            if (fileUrl.startsWith("/exports/")) {
                path = Paths.get("exports", fileUrl.substring("/exports/".length()));
            } else {
                path = Paths.get(fileUrl);
            }
            if (!Files.exists(path)) {
                throw new BusinessException(ResultCode.DATA_NOT_FOUND, "文件不存在: " + path.toAbsolutePath());
            }

            final String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
            if (lower.endsWith(".csv") || lower.endsWith(".txt")) {
                final List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                if (lines.size() > 10_001) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "单次导入最大支持10000行（含表头）");
                }
                result.setTotalCount(lines.isEmpty() ? 0 : lines.size() - 1);
                boolean headerSkipped = false;
                for (final String line : lines) {
                    if (!headerSkipped) { headerSkipped = true; continue; }
                    if (line.isBlank()) {
                        continue;
                    }
                    final String[] cols = parseCsvLine(line);
                    importRow(projectId, userId, result, cols);
                }
            } else if (lower.endsWith(".xls")) {
                final List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                if (lines.size() > 10_001) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "单次导入最大支持10000行（含表头）");
                }
                result.setTotalCount(lines.isEmpty() ? 0 : lines.size() - 1);
                boolean headerSkipped = false;
                for (final String line : lines) {
                    if (!headerSkipped) { headerSkipped = true; continue; }
                    if (line.isBlank()) {
                        continue;
                    }
                    final String[] cols = line.split("\t", -1);
                    importRow(projectId, userId, result, cols);
                }
            } else if (lower.endsWith(".xlsx")) {
                try (Workbook workbook = new XSSFWorkbook(Files.newInputStream(path))) {
                    final Sheet sheet = workbook.getSheetAt(0);
                    final int rowCount = sheet.getPhysicalNumberOfRows();
                    result.setTotalCount(Math.max(0, rowCount - 1));

                    boolean headerSkipped = false;
                    for (final Row row : sheet) {
                        if (!headerSkipped) { headerSkipped = true; continue; }
                        final List<String> colsList = new ArrayList<>();
                        final int last = Math.max(10, row.getLastCellNum());
                        for (int i = 0; i < last; i++) {
                            colsList.add(getCellString(row.getCell(i)));
                        }
                        final String[] cols = colsList.toArray(new String[0]);
                        importRow(projectId, userId, result, cols);
                    }
                }
            } else {
                throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的文件格式: " + lower);
            }
        } catch (Exception e) {
            log.error("Error importing test cases", e);
            result.getErrorMessages().add("导入失败: " + e.getMessage());
        }

        return result;
    }

    private String exportToExcel(final List<TestCase> testCases) {
        try {
            final StringBuilder tsv = new StringBuilder(256);
            tsv.append("ID\t标题\t描述\t类型\t状态\t优先级\t模块\t创建人ID\t指派人ID\t创建时间\n");
            for (final TestCase testCase : testCases) {
                tsv.append(testCase.getId()).append('\t')
                   .append(safeTab(testCase.getTitle())).append('\t')
                   .append(safeTab(testCase.getDescription())).append('\t')
                   .append(nullToEmpty(testCase.getType())).append('\t')
                   .append(nullToEmpty(testCase.getStatus())).append('\t')
                   .append(nullToEmpty(testCase.getPriority())).append('\t')
                   .append(safeTab(testCase.getModule())).append('\t')
                   .append(nullToEmpty(testCase.getCreatorId())).append('\t')
                   .append(testCase.getAssigneeId() != null ? testCase.getAssigneeId() : "").append('\t')
                   .append(nullToEmpty(testCase.getCreateTime())).append('\n');
            }

            final String fileName = "test_cases_" + System.currentTimeMillis() + ".xls";
            final Path exportDir = Paths.get("exports");
            if (!Files.exists(exportDir)) {
                Files.createDirectories(exportDir);
            }
            final Path filePath = exportDir.resolve(fileName);
            Files.write(filePath, tsv.toString().getBytes(StandardCharsets.UTF_8));

            final String fileUrl = "/exports/" + fileName;
            log.info("Excel export completed: {} (path: {})", fileUrl, filePath.toAbsolutePath());
            return fileUrl;
        } catch (Exception e) {
            log.error("Error exporting to Excel (TSV)", e);
            throw new BusinessException("Excel导出失败: " + e.getMessage(), e);
        }
    }

    private String exportToCsv(final List<TestCase> testCases) {
        try {
            final StringBuilder csv = new StringBuilder(256);
            csv.append("ID,标题,描述,类型,状态,优先级,模块,创建人ID,指派人ID,创建时间\n");
            for (final TestCase testCase : testCases) {
                csv.append(testCase.getId()).append(',')
                   .append(escapeCsv(testCase.getTitle())).append(',')
                   .append(escapeCsv(testCase.getDescription())).append(',')
                   .append(testCase.getType()).append(',')
                   .append(testCase.getStatus()).append(',')
                   .append(testCase.getPriority()).append(',')
                   .append(escapeCsv(testCase.getModule())).append(',')
                   .append(testCase.getCreatorId()).append(',')
                   .append(testCase.getAssigneeId() != null ? testCase.getAssigneeId() : "").append(',')
                   .append(testCase.getCreateTime()).append('\n');
            }

            final String fileName = "test_cases_" + System.currentTimeMillis() + ".csv";
            final Path exportDir = Paths.get("exports");
            if (!Files.exists(exportDir)) {
                Files.createDirectories(exportDir);
            }
            final Path filePath = exportDir.resolve(fileName);
            Files.write(filePath, csv.toString().getBytes(StandardCharsets.UTF_8));

            final String fileUrl = "/exports/" + fileName;
            log.info("CSV export completed: {} (path: {})", fileUrl, filePath.toAbsolutePath());
            return fileUrl;
        } catch (Exception e) {
            log.error("Error exporting to CSV", e);
            throw new BusinessException("CSV导出失败: " + e.getMessage(), e);
        }
    }

    private String exportToPdf() {
        throw new BusinessException("当前环境未启用PDF导出，请使用CSV/Excel导出");
    }

    private void importRow(final Long projectId, final Long userId, final ITestCaseService.TestCaseImportResult result, final String... cols) {
        try {
            final TestCase tc = new TestCase();
            tc.setProjectId(projectId);
            tc.setTitle(getCsv(cols, 1));
            tc.setDescription(getCsv(cols, 2));
            tc.setType(getCsv(cols, 3));
            tc.setStatus(parseIntSafe(getCsv(cols, 4)));
            tc.setPriority(parseIntSafe(getCsv(cols, 5)));
            tc.setModule(getCsv(cols, 6));
            tc.setCreatorId(userId);
            tc.setAssigneeId(parseLongSafe(getCsv(cols, 8)));
            tc.setCreateTime(LocalDateTime.now());
            tc.setUpdateTime(LocalDateTime.now());
            testCaseMapper.insert(tc);
            result.setSuccessCount(result.getSuccessCount() + 1);
        } catch (Exception rowErr) {
            result.setFailureCount(result.getFailureCount() + 1);
            result.getErrorMessages().add("行导入失败: " + rowErr.getMessage());
        }
    }

    private String getCellString(final Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    final java.util.Date d = cell.getDateCellValue();
                    yield new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(d);
                } else {
                    yield String.valueOf((long) cell.getNumericCellValue());
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }

    private String escapeCsv(final String value) {
        if (value == null) {
            return "";
        }
        final String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\n") || escaped.contains("\"")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private String safeTab(final String s) {
        if (s == null) {
            return "";
        }
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private String nullToEmpty(final Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private String[] parseCsvLine(final String line) {
        final List<String> parts = new ArrayList<>();
        final StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            final char c = line.charAt(i);
            if (c == '"') {
                inQuote = !inQuote;
            } else if (c == ',' && !inQuote) {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        parts.add(cur.toString());
        for (int i = 0; i < parts.size(); i++) {
            String p = parts.get(i);
            if (p.startsWith("\"") && p.endsWith("\"")) {
                p = p.substring(1, p.length() - 1).replace("\"\"", "\"");
            }
            parts.set(i, p);
        }
        return parts.toArray(new String[0]);
    }

    private String getCsv(final String[] cols, final int idx) {
        if (idx >= 0 && idx < cols.length) {
            return cols[idx];
        }
        return "";
    }

    private Integer parseIntSafe(final String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Long parseLongSafe(final String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
