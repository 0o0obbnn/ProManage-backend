package com.promanage.service.impl;

import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #9 修复: 原测试无任何断言且向仓库根写 sample.docx/sample.xlsx（副作用）。
 * 改为 @TempDir 输出 + 重新读取断言文档结构。
 */
class DocumentGeneratorTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("生成的样例 Word 文档包含预期段落与表格")
    void generateSampleDocx_containsExpectedStructure() throws IOException {
        Path docxPath = tempDir.resolve("sample.docx");
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p1 = doc.createParagraph();
            XWPFRun r1 = p1.createRun();
            r1.setText("这是一个用于E2E自动批注测试的Word文档。");
            r1.setFontSize(14);
            r1.setBold(true);

            XWPFParagraph p2 = doc.createParagraph();
            XWPFRun r2 = p2.createRun();
            r2.setText("这是第二段文字。包含我们要选中并批注的内容：原始版本测试数据。建议采纳此部分修改。");

            XWPFTable table = doc.createTable(2, 2);
            table.getRow(0).getCell(0).setText("姓名");
            table.getRow(0).getCell(1).setText("角色");
            table.getRow(1).getCell(0).setText("系统管理员");
            table.getRow(1).getCell(1).setText("产品经理");

            try (FileOutputStream fos = new FileOutputStream(docxPath.toFile())) {
                doc.write(fos);
            }
        }

        try (XWPFDocument reloaded = new XWPFDocument(new FileInputStream(docxPath.toFile()))) {
            assertEquals(2, reloaded.getParagraphs().size());
            assertTrue(reloaded.getParagraphs().get(0).getText().contains("E2E自动批注测试"));
            assertTrue(reloaded.getParagraphs().get(1).getText().contains("原始版本测试数据"));

            assertEquals(1, reloaded.getTables().size());
            XWPFTable table = reloaded.getTableArray(0);
            assertEquals(2, table.getNumberOfRows());
            assertEquals("姓名", table.getRow(0).getCell(0).getText());
            assertEquals("产品经理", table.getRow(1).getCell(1).getText());
        }
    }

    @Test
    @DisplayName("生成的样例 Excel 包含预期表头、数据与公式")
    void generateSampleXlsx_containsExpectedCells() throws IOException {
        Path xlsxPath = tempDir.resolve("sample.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("员工表");

            var row0 = sheet.createRow(0);
            row0.createCell(0).setCellValue("ID");
            row0.createCell(1).setCellValue("姓名");
            row0.createCell(2).setCellValue("部门");
            row0.createCell(3).setCellValue("薪资");

            var row1 = sheet.createRow(1);
            row1.createCell(0).setCellValue(1001);
            row1.createCell(1).setCellValue("张三");
            row1.createCell(2).setCellValue("开发部");
            row1.createCell(3).setCellValue(8000);

            var row2 = sheet.createRow(2);
            row2.createCell(0).setCellValue(1002);
            row2.createCell(1).setCellValue("李四");
            row2.createCell(2).setCellValue("测试部");
            row2.createCell(3).setCellValue(7500);

            var row3 = sheet.createRow(3);
            row3.createCell(1).setCellValue("总计");
            row3.createCell(3).setCellFormula("SUM(D2:D3)");

            try (FileOutputStream fos = new FileOutputStream(xlsxPath.toFile())) {
                wb.write(fos);
            }
        }

        try (XSSFWorkbook reloaded = new XSSFWorkbook(new FileInputStream(xlsxPath.toFile()))) {
            XSSFSheet sheet = reloaded.getSheet("员工表");
            assertNotNull(sheet, "员工表 sheet 应存在");
            assertEquals("ID", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(1001, sheet.getRow(1).getCell(0).getNumericCellValue(), 0.001);
            assertEquals("李四", sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals("SUM(D2:D3)", sheet.getRow(3).getCell(3).getCellFormula());
        }
    }
}
