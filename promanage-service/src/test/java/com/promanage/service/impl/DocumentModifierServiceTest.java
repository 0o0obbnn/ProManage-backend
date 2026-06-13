package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import org.apache.poi.xssf.usermodel.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentModifierService 单元测试")
class DocumentModifierServiceTest {

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private DocumentModifierService documentModifierService;

    @TempDir
    Path tempDir;

    private Path tempXlsxPath;
    private Document testDocument;

    @BeforeEach
    void setUp() throws IOException {
        tempXlsxPath = tempDir.resolve("test-excel.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook();
             FileOutputStream fos = new FileOutputStream(tempXlsxPath.toFile())) {
            XSSFSheet sheet = wb.createSheet("Sheet1");
            XSSFRow row = sheet.createRow(0); // Row 0
            XSSFCell cellA1 = row.createCell(0); // Col 0
            cellA1.setCellValue(10.0);
            XSSFCell cellB1 = row.createCell(1); // Col 1
            cellB1.setCellValue(20.0);
            XSSFCell cellC1 = row.createCell(2); // Col 2
            cellC1.setCellFormula("A1+B1");

            XSSFRow row2 = sheet.createRow(1); // Row 1
            XSSFCell cellA2 = row2.createCell(0); // Col 0
            cellA2.setCellValue("待替换原文本");

            wb.write(fos);
        }

        testDocument = new Document();
        testDocument.setId(1L);
        testDocument.setType("xlsx");
        testDocument.setFileUrl(tempXlsxPath.toUri().toString()); // test URI resolving
    }

    @Test
    @DisplayName("应该根据精准坐标定位替换Excel内容并刷新公式")
    void shouldReplaceByCoordinatesAndRecalculate() throws Exception {
        documentModifierService.applyAnnotationWithAnchor(testDocument, "10.0", "15.0", "Sheet1!A1");

        try (FileInputStream fis = new FileInputStream(tempXlsxPath.toFile());
             XSSFWorkbook wb = new XSSFWorkbook(fis)) {
            XSSFSheet sheet = wb.getSheet("Sheet1");
            assertThat(sheet.getRow(0).getCell(0).getNumericCellValue()).isEqualTo(15.0);
            assertThat(sheet.getRow(0).getCell(2).getNumericCellValue()).isEqualTo(35.0);
        }
    }

    @Test
    @DisplayName("若坐标未匹配则回退到全文检索替换内容")
    void shouldReplaceByFallbackFullScan() throws Exception {
        documentModifierService.applyAnnotation(testDocument, "待替换原文本", "已替换新文本");

        try (FileInputStream fis = new FileInputStream(tempXlsxPath.toFile());
             XSSFWorkbook wb = new XSSFWorkbook(fis)) {
            XSSFSheet sheet = wb.getSheet("Sheet1");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("已替换新文本");
        }
    }

    @Test
    @DisplayName("撤销批注应该能将Excel内容恢复")
    void shouldRevertExcelAnnotation() throws Exception {
        documentModifierService.applyAnnotationWithAnchor(testDocument, "10.0", "15.0", "Sheet1!A1");
        documentModifierService.revertAnnotationWithAnchor(testDocument, "10.0", "15.0", "Sheet1!A1");

        try (FileInputStream fis = new FileInputStream(tempXlsxPath.toFile());
             XSSFWorkbook wb = new XSSFWorkbook(fis)) {
            XSSFSheet sheet = wb.getSheet("Sheet1");
            assertThat(sheet.getRow(0).getCell(0).getNumericCellValue()).isEqualTo(10.0);
            assertThat(sheet.getRow(0).getCell(2).getNumericCellValue()).isEqualTo(30.0);
        }
    }
}
