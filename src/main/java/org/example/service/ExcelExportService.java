package org.example.service;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.dto.MovementReport;
import org.example.dto.ProductMovement;
import org.example.dto.StockForecast;
import org.example.entity.Product;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Экспорт списка товаров в Excel (.xlsx): шапка, фильтры, итоги, подсветка низкого остатка.
 */
@Service
public class ExcelExportService {

    private static final String[] HEADERS = {
            "№", "Название", "Артикул", "Категория", "Цена, сом", "Остаток, шт.", "Сумма, сом", "Статус", "Хватит на"
    };
    private static final int[] WIDTHS = {6, 34, 14, 18, 14, 14, 16, 16, 16};

    public byte[] products(List<Product> products, Map<Long, StockForecast> forecast) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Товары");

            // ----- стили -----
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(titleFont);

            Font headFont = wb.createFont();
            headFont.setBold(true);
            headFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle head = wb.createCellStyle();
            head.setFont(headFont);
            head.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            head.setAlignment(HorizontalAlignment.CENTER);
            head.setVerticalAlignment(VerticalAlignment.CENTER);
            borders(head);

            CellStyle textStyle = wb.createCellStyle();
            borders(textStyle);
            CellStyle intStyle = wb.createCellStyle();
            intStyle.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            borders(intStyle);
            CellStyle moneyStyle = wb.createCellStyle();
            moneyStyle.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
            borders(moneyStyle);

            CellStyle lowText = wb.createCellStyle();
            lowText.cloneStyleFrom(textStyle);
            lowText.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            lowText.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle lowInt = wb.createCellStyle();
            lowInt.cloneStyleFrom(intStyle);
            lowInt.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            lowInt.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle lowMoney = wb.createCellStyle();
            lowMoney.cloneStyleFrom(moneyStyle);
            lowMoney.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            lowMoney.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            CellStyle totalText = wb.createCellStyle();
            totalText.setFont(boldFont);
            totalText.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalText.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            borders(totalText);
            CellStyle totalInt = wb.createCellStyle();
            totalInt.cloneStyleFrom(totalText);
            totalInt.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            CellStyle totalMoney = wb.createCellStyle();
            totalMoney.cloneStyleFrom(totalText);
            totalMoney.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));

            // ----- заголовок -----
            Row titleRow = sheet.createRow(0);
            titleRow.setHeightInPoints(24);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("Остатки товаров на складе — "
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")));
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, HEADERS.length - 1));

            Row headRow = sheet.createRow(2);
            headRow.setHeightInPoints(22);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell c = headRow.createCell(i);
                c.setCellValue(HEADERS[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, WIDTHS[i] * 256);
            }

            // ----- данные -----
            int rowIndex = 3;
            int n = 1;
            for (Product p : products) {
                boolean low = p.getQuantity() <= ProductService.LOW_STOCK_THRESHOLD;
                CellStyle t = low ? lowText : textStyle;
                CellStyle i = low ? lowInt : intStyle;
                CellStyle m = low ? lowMoney : moneyStyle;
                int excelRow = rowIndex + 1;

                Row row = sheet.createRow(rowIndex++);
                setNum(row, 0, n++, i);
                setText(row, 1, p.getName(), t);
                setText(row, 2, p.getSku(), t);
                setText(row, 3, p.getCategory(), t);
                Cell price = row.createCell(4);
                price.setCellValue(p.getPrice().doubleValue());
                price.setCellStyle(m);
                setNum(row, 5, p.getQuantity(), i);
                Cell sum = row.createCell(6);
                sum.setCellFormula("E" + excelRow + "*F" + excelRow);
                sum.setCellStyle(m);
                setText(row, 7, status(p.getQuantity()), t);
                StockForecast f = forecast.get(p.getId());
                setText(row, 8, f == null ? "—" : f.getLabel(), t);
            }

            // ----- итоги -----
            if (!products.isEmpty()) {
                int first = 4;
                int last = rowIndex;
                Row total = sheet.createRow(rowIndex);
                for (int c = 0; c < HEADERS.length; c++) {
                    total.createCell(c).setCellStyle(totalText);
                }
                total.getCell(1).setCellValue("Итого: " + products.size() + " поз.");
                total.getCell(5).setCellFormula("SUM(F" + first + ":F" + last + ")");
                total.getCell(5).setCellStyle(totalInt);
                total.getCell(6).setCellFormula("SUM(G" + first + ":G" + last + ")");
                total.getCell(6).setCellStyle(totalMoney);
                sheet.setAutoFilter(new CellRangeAddress(2, rowIndex - 1, 0, HEADERS.length - 1));
            }
            sheet.createFreezePane(0, 3);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось сформировать Excel-файл", e);
        }
    }

    /**
     * FR-16: отчёт о движении товаров за период — итоги и таблица по товарам.
     */
    public byte[] movement(MovementReport report) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Движение товаров");
            DateTimeFormatter date = DateTimeFormatter.ofPattern("dd.MM.yyyy");

            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(titleFont);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            CellStyle labelStyle = wb.createCellStyle();
            labelStyle.setFont(boldFont);

            Font headFont = wb.createFont();
            headFont.setBold(true);
            headFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle head = wb.createCellStyle();
            head.setFont(headFont);
            head.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            head.setAlignment(HorizontalAlignment.CENTER);
            head.setVerticalAlignment(VerticalAlignment.CENTER);
            borders(head);

            CellStyle text = wb.createCellStyle();
            borders(text);
            CellStyle num = wb.createCellStyle();
            num.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            borders(num);
            CellStyle signed = wb.createCellStyle();
            signed.setDataFormat(wb.createDataFormat().getFormat("+#,##0;-#,##0;0"));
            borders(signed);
            CellStyle money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
            borders(money);

            CellStyle totalText = wb.createCellStyle();
            totalText.setFont(boldFont);
            totalText.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalText.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            borders(totalText);
            CellStyle totalNum = wb.createCellStyle();
            totalNum.cloneStyleFrom(totalText);
            totalNum.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
            CellStyle totalSigned = wb.createCellStyle();
            totalSigned.cloneStyleFrom(totalText);
            totalSigned.setDataFormat(wb.createDataFormat().getFormat("+#,##0;-#,##0;0"));
            CellStyle totalMoney = wb.createCellStyle();
            totalMoney.cloneStyleFrom(totalText);
            totalMoney.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));

            // Заголовок и период
            Row r0 = sheet.createRow(0);
            r0.setHeightInPoints(24);
            Cell t = r0.createCell(0);
            t.setCellValue("Отчёт о движении товаров");
            t.setCellStyle(titleStyle);
            Row r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue("Период: " + report.getFrom().format(date) + " — " + report.getTo().format(date)
                    + ", операций: " + report.getOperationsCount());

            // Итоги
            String[][] summary = {
                    {"Поступило, шт.", String.valueOf(report.getReceivedQty())},
                    {"Отгружено, шт.", String.valueOf(report.getShippedQty())},
                    {"Возвращено, шт.", String.valueOf(report.getReturnedQty())},
                    {"Корректировки, шт.", String.valueOf(report.getAdjustedQty())},
                    {"Изменение остатка, шт.", String.valueOf(report.getNetChange())}
            };
            int rowIndex = 3;
            for (String[] line : summary) {
                Row row = sheet.createRow(rowIndex++);
                Cell l = row.createCell(0);
                l.setCellValue(line[0]);
                l.setCellStyle(labelStyle);
                Cell v = row.createCell(1);
                v.setCellValue(Long.parseLong(line[1]));
            }
            Row sumRow = sheet.createRow(rowIndex++);
            Cell sl = sumRow.createCell(0);
            sl.setCellValue("Сумма отгрузок, сом");
            sl.setCellStyle(labelStyle);
            Cell sv = sumRow.createCell(1);
            sv.setCellValue(report.getShippedSum().doubleValue());
            sv.setCellStyle(money);

            // Таблица по товарам
            rowIndex++;
            String[] headers = {"Товар", "Артикул", "Категория", "Поступило", "Отгружено", "Возвращено",
                    "Корректировка", "Изменение", "Сумма отгрузок, сом", "Остаток сейчас"};
            int[] widths = {32, 12, 16, 12, 12, 12, 14, 12, 20, 14};
            int headRowIndex = rowIndex;
            Row headRow = sheet.createRow(rowIndex++);
            headRow.setHeightInPoints(22);
            for (int i = 0; i < headers.length; i++) {
                Cell c = headRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, widths[i] * 256);
            }

            int firstData = rowIndex + 1;
            for (ProductMovement pm : report.getProducts()) {
                Row row = sheet.createRow(rowIndex++);
                setText(row, 0, pm.getProduct().getName(), text);
                setText(row, 1, pm.getProduct().getSku(), text);
                setText(row, 2, pm.getProduct().getCategory(), text);
                setNum(row, 3, pm.getReceived(), num);
                setNum(row, 4, pm.getShipped(), num);
                setNum(row, 5, pm.getReturned(), num);
                setNum(row, 6, pm.getAdjusted(), signed);
                setNum(row, 7, pm.getNet(), signed);
                Cell ms = row.createCell(8);
                ms.setCellValue(pm.getShippedSum().doubleValue());
                ms.setCellStyle(money);
                setNum(row, 9, pm.getProduct().getQuantity(), num);
            }

            if (!report.getProducts().isEmpty()) {
                int lastData = rowIndex;
                Row total = sheet.createRow(rowIndex);
                for (int c = 0; c < headers.length; c++) {
                    total.createCell(c).setCellStyle(totalText);
                }
                total.getCell(0).setCellValue("Итого");
                String[] cols = {"D", "E", "F", "G", "H", "I"};
                for (int i = 0; i < cols.length; i++) {
                    Cell c = total.getCell(3 + i);
                    c.setCellFormula("SUM(" + cols[i] + firstData + ":" + cols[i] + lastData + ")");
                    c.setCellStyle(i == 5 ? totalMoney : (i >= 3 ? totalSigned : totalNum));
                }
                sheet.setAutoFilter(new CellRangeAddress(headRowIndex, rowIndex - 1, 0, headers.length - 1));
            }
            sheet.createFreezePane(0, headRowIndex + 1);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось сформировать Excel-файл", e);
        }
    }

    private static String status(int quantity) {
        if (quantity == 0) return "Нет на складе";
        if (quantity <= ProductService.LOW_STOCK_THRESHOLD) return "Мало";
        return "В наличии";
    }

    private static void setText(Row row, int col, String value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        c.setCellStyle(style);
    }

    private static void setNum(Row row, int col, double value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        c.setCellStyle(style);
    }

    private static void borders(CellStyle style) {
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setTopBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
    }
}
