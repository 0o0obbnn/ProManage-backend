package com.promanage.service.impl;

import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.junit.jupiter.api.Test;
import java.io.FileOutputStream;
import java.io.IOException;

public class DocumentGeneratorTest {

    @Test
    public void generateSampleFiles() throws IOException {
        // 1. Generate sample.docx
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p1 = doc.createParagraph();
            XWPFRun r1 = p1.createRun();
            r1.setText("这是一个用于E2E自动批注测试的Word文档。");
            r1.setFontSize(14);
            r1.setBold(true);

            XWPFParagraph p2 = doc.createParagraph();
            XWPFRun r2 = p2.createRun();
            r2.setText("这是第二段文字。包含我们要选中并批注的内容：原始版本测试数据。建议采纳此部分修改。");

            // Add a table
            XWPFTable table = doc.createTable(2, 2);
            table.getRow(0).getCell(0).setText("姓名");
            table.getRow(0).getCell(1).setText("角色");
            table.getRow(1).getCell(0).setText("系统管理员");
            table.getRow(1).getCell(1).setText("产品经理");

            try (FileOutputStream fos = new FileOutputStream("../sample.docx")) {
                doc.write(fos);
            }
            System.out.println("Generated sample.docx successfully at root.");
        }

        // 2. Generate sample.xlsx
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("员工表");
            
            XSSFRow row0 = sheet.createRow(0);
            row0.createCell(0).setCellValue("ID");
            row0.createCell(1).setCellValue("姓名");
            row0.createCell(2).setCellValue("部门");
            row0.createCell(3).setCellValue("薪资");

            XSSFRow row1 = sheet.createRow(1);
            row1.createCell(0).setCellValue(1001);
            row1.createCell(1).setCellValue("张三");
            row1.createCell(2).setCellValue("开发部");
            row1.createCell(3).setCellValue(8000);

            XSSFRow row2 = sheet.createRow(2);
            row2.createCell(0).setCellValue(1002);
            row2.createCell(1).setCellValue("李四");
            row2.createCell(2).setCellValue("测试部");
            row2.createCell(3).setCellValue(7500);

            // Add formula
            XSSFRow row3 = sheet.createRow(3);
            row3.createCell(1).setCellValue("总计");
            row3.createCell(3).setCellFormula("SUM(D2:D3)");

            try (FileOutputStream fos = new FileOutputStream("../sample.xlsx")) {
                wb.write(fos);
            }
            System.out.println("Generated sample.xlsx successfully at root.");
        }
    }
}
