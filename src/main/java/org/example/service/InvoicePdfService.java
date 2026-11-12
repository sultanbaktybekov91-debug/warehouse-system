package org.example.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.example.entity.Operation;
import org.example.entity.OperationType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * PDF-накладная по складской операции (приходная, расходная, акт возврата).
 * Шрифт DejaVu Sans встроен в PDF, чтобы кириллица отображалась везде.
 */
@Service
public class InvoicePdfService {

    private static final Color INK = new Color(15, 23, 42);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final Color LINE = new Color(226, 232, 240);
    private static final Color HEAD_BG = new Color(238, 242, 255);
    private static final Color ACCENT = new Color(79, 70, 229);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    @Value("${app.company.name:ОсОО «Склад»}")
    private String companyName;

    @Value("${app.company.address:г. Бишкек}")
    private String companyAddress;

    private BaseFont regular;
    private BaseFont bold;

    /** Номер документа, например ПН-000012. */
    public static String number(Operation op) {
        String prefix = switch (op.getType()) {
            case RECEIPT -> "ПН";
            case SHIPMENT -> "РН";
            case RETURN -> "ВЗ";
            case ADJUSTMENT -> "КР";
        };
        return prefix + "-" + String.format("%06d", op.getId());
    }

    public byte[] build(Operation op) {
        try {
            loadFonts();
            Font title = new Font(bold, 18, Font.NORMAL, INK);
            Font h = new Font(bold, 10, Font.NORMAL, INK);
            Font text = new Font(regular, 10, Font.NORMAL, INK);
            Font small = new Font(regular, 8.5f, Font.NORMAL, MUTED);
            Font accent = new Font(bold, 11, Font.NORMAL, ACCENT);
            Font headCell = new Font(bold, 9, Font.NORMAL, INK);

            Document doc = new Document(PageSize.A4, 48, 48, 44, 44);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfWriter.getInstance(doc, out);
            doc.open();

            // Шапка: организация слева, номер и дата справа
            PdfPTable header = new PdfPTable(new float[]{3f, 2f});
            header.setWidthPercentage(100);
            PdfPCell left = noBorder(new Phrase());
            left.addElement(new Paragraph(companyName, h));
            left.addElement(new Paragraph(companyAddress, small));
            left.addElement(new Paragraph("Информационная система управления складом", small));
            header.addCell(left);
            PdfPCell right = noBorder(new Phrase());
            Paragraph num = new Paragraph("№ " + number(op), accent);
            num.setAlignment(Element.ALIGN_RIGHT);
            Paragraph date = new Paragraph("от " + op.getCreatedAt().format(DATE), text);
            date.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(num);
            right.addElement(date);
            header.addCell(right);
            doc.add(header);

            Paragraph titleP = new Paragraph(documentTitle(op.getType()), title);
            titleP.setSpacingBefore(26);
            titleP.setSpacingAfter(16);
            doc.add(titleP);

            // Сведения об операции
            PdfPTable info = new PdfPTable(new float[]{1.3f, 4f});
            info.setWidthPercentage(100);
            if (op.getSupplier() != null) {
                infoRow(info, "Поставщик", op.getSupplier().getName()
                        + " (" + op.getSupplier().getContactPerson() + ", " + op.getSupplier().getPhone() + ")", small, text);
                infoRow(info, "Адрес поставщика", op.getSupplier().getAddress(), small, text);
            }
            infoRow(info, "Дата и время", op.getCreatedAt().format(DATE_TIME), small, text);
            infoRow(info, "Оформил", op.getUser() != null
                    ? op.getUser().getName() + " (" + op.getUser().getEmail() + ")" : "—", small, text);
            if (op.getComment() != null) {
                infoRow(info, op.getType() == OperationType.RETURN ? "Причина возврата" : "Комментарий",
                        op.getComment(), small, text);
            }
            doc.add(info);

            // Таблица товаров
            PdfPTable items = new PdfPTable(new float[]{0.5f, 4f, 1.6f, 0.8f, 1.1f, 1.6f, 1.8f});
            items.setWidthPercentage(100);
            items.setSpacingBefore(20);
            for (String col : new String[]{"№", "Наименование", "Артикул", "Ед.", "Кол-во", "Цена, сом", "Сумма, сом"}) {
                PdfPCell c = new PdfPCell(new Phrase(col, headCell));
                c.setBackgroundColor(HEAD_BG);
                c.setBorderColor(LINE);
                c.setPadding(7);
                c.setHorizontalAlignment(col.equals("Наименование") || col.equals("Артикул")
                        ? Element.ALIGN_LEFT : Element.ALIGN_CENTER);
                items.addCell(c);
            }

            int qty = Math.abs(op.getQuantity());
            BigDecimal price = op.getUnitPrice() != null ? op.getUnitPrice() : op.getProduct().getPrice();
            BigDecimal sum = price.multiply(BigDecimal.valueOf(qty));

            items.addCell(cell("1", text, Element.ALIGN_CENTER));
            items.addCell(cell(op.getProduct().getName(), text, Element.ALIGN_LEFT));
            items.addCell(cell(op.getProduct().getSku(), text, Element.ALIGN_LEFT));
            items.addCell(cell("шт.", text, Element.ALIGN_CENTER));
            items.addCell(cell(String.valueOf(qty), text, Element.ALIGN_RIGHT));
            items.addCell(cell(money(price), text, Element.ALIGN_RIGHT));
            items.addCell(cell(money(sum), text, Element.ALIGN_RIGHT));

            PdfPCell totalLabel = new PdfPCell(new Phrase("Итого", h));
            totalLabel.setColspan(6);
            totalLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalLabel.setBorderColor(LINE);
            totalLabel.setPadding(7);
            items.addCell(totalLabel);
            PdfPCell totalValue = new PdfPCell(new Phrase(money(sum), h));
            totalValue.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalValue.setBorderColor(LINE);
            totalValue.setBackgroundColor(HEAD_BG);
            totalValue.setPadding(7);
            items.addCell(totalValue);
            doc.add(items);

            Paragraph summary = new Paragraph("Всего наименований: 1, на сумму " + money(sum) + " сом. "
                    + "Остаток на складе после операции: " + op.getStockAfter() + " шт.", text);
            summary.setSpacingBefore(12);
            doc.add(summary);

            // Подписи
            PdfPTable signs = new PdfPTable(new float[]{1f, 1f});
            signs.setWidthPercentage(100);
            signs.setSpacingBefore(56);
            String[] roles = signRoles(op.getType());
            signs.addCell(signCell(roles[0], text, small));
            signs.addCell(signCell(roles[1], text, small));
            doc.add(signs);

            Paragraph footer = new Paragraph("Документ сформирован автоматически системой «Склад» "
                    + java.time.LocalDateTime.now().format(DATE_TIME), small);
            footer.setSpacingBefore(40);
            doc.add(footer);

            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Не удалось сформировать накладную", e);
        }
    }

    // ---------- вспомогательные методы ----------

    private synchronized void loadFonts() throws IOException, DocumentException {
        if (regular == null) {
            regular = font("fonts/DejaVuSans.ttf");
            bold = font("fonts/DejaVuSans-Bold.ttf");
        }
    }

    private BaseFont font(String path) throws IOException, DocumentException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            byte[] bytes = in.readAllBytes();
            String name = path.substring(path.lastIndexOf('/') + 1);
            return BaseFont.createFont(name, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        }
    }

    private static String documentTitle(OperationType type) {
        return switch (type) {
            case RECEIPT -> "Приходная накладная";
            case SHIPMENT -> "Расходная накладная";
            case RETURN -> "Акт возврата товара";
            case ADJUSTMENT -> "Акт корректировки остатка";
        };
    }

    private static String[] signRoles(OperationType type) {
        return switch (type) {
            case RECEIPT -> new String[]{"Сдал (поставщик)", "Принял (кладовщик)"};
            case SHIPMENT -> new String[]{"Отпустил (кладовщик)", "Получил"};
            case RETURN -> new String[]{"Вернул", "Принял (кладовщик)"};
            case ADJUSTMENT -> new String[]{"Ответственный", "Утвердил"};
        };
    }

    private static PdfPCell noBorder(Phrase phrase) {
        PdfPCell c = new PdfPCell(phrase);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        return c;
    }

    private static void infoRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell l = new PdfPCell(new Phrase(label, labelFont));
        l.setBorder(Rectangle.BOTTOM);
        l.setBorderColor(LINE);
        l.setPaddingTop(6);
        l.setPaddingBottom(6);
        PdfPCell v = new PdfPCell(new Phrase(value, valueFont));
        v.setBorder(Rectangle.BOTTOM);
        v.setBorderColor(LINE);
        v.setPaddingTop(6);
        v.setPaddingBottom(6);
        table.addCell(l);
        table.addCell(v);
    }

    private static PdfPCell cell(String value, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(value, font));
        c.setHorizontalAlignment(align);
        c.setBorderColor(LINE);
        c.setPadding(7);
        return c;
    }

    private static PdfPCell signCell(String role, Font text, Font small) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingRight(24);
        c.addElement(new Paragraph(role, text));
        Paragraph line = new Paragraph("______________________ / ______________", text);
        line.setSpacingBefore(18);
        c.addElement(line);
        c.addElement(new Paragraph("подпись                         расшифровка", small));
        return c;
    }

    private static String money(BigDecimal value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator('.');
        return new DecimalFormat("#,##0.00", symbols).format(value);
    }
}
