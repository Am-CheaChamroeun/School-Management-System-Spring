package school_management_system.com.school_management_system.finance;

import school_management_system.com.school_management_system.settings.SchoolProfile;
import java.io.ByteArrayOutputStream;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.report.ReportCardGenerationException;

@Component
class FinancePdf {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 11);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

    private final SchoolProfile school;

    FinancePdf(SchoolProfile school) {
        this.school = school;
    }

    byte[] receipt(PaymentReceipt receipt) {
        return render(document -> {
            school.addLetterhead(document);
            document.add(new Paragraph(receipt.reversal() ? "Reversal Note" : "Payment Receipt", TITLE));
            document.add(new Paragraph(receipt.receiptNumber(), BOLD));
            document.add(new Paragraph(" "));
            String currency = " " + school.current().getCurrency();
            PdfPTable table = new PdfPTable(new float[] {2, 4});
            table.setWidthPercentage(100);
            row(table, "Student", receipt.studentName() + " (" + receipt.studentNumber() + ")");
            row(table, "Invoice", "#" + receipt.invoiceId() + " " + receipt.invoiceDescription());
            row(table, receipt.reversal() ? "Amount returned" : "Amount received",
                    receipt.amount().abs().toPlainString() + currency);
            row(table, "Date", receipt.paidDate().toString());
            row(table, "Method", receipt.method().name().replace('_', ' '));
            row(table, "Reference", receipt.reference() == null ? "-" : receipt.reference());
            if (receipt.reason() != null) {
                row(table, "Reason", receipt.reason());
            }
            row(table, "Invoice total", receipt.invoiceTotal().toPlainString() + currency);
            row(table, "Balance today", receipt.invoiceBalance().toPlainString() + currency);
            document.add(table);
            if (receipt.returnedSince().signum() > 0) {
                document.add(new Paragraph(
                        "REVERSED: " + receipt.returnedSince().toPlainString()
                                + " of this payment has since been returned.", BOLD));
            }
            school.addFooter(document);
        });
    }

    byte[] statement(Statement statement) {
        return render(document -> {
            school.addLetterhead(document);
            document.add(new Paragraph("Account Statement", TITLE));
            document.add(new Paragraph(
                    statement.studentName() + " (" + statement.studentNumber() + ")", NORMAL));
            document.add(new Paragraph(statement.from() + " to " + statement.to() + ", amounts in "
                    + school.current().getCurrency(), NORMAL));
            document.add(new Paragraph("Opening balance: " + statement.openingBalance().toPlainString(), BOLD));
            PdfPTable table = new PdfPTable(new float[] {2, 5, 2, 2});
            table.setWidthPercentage(100);
            table.setSpacingBefore(8);
            table.setHeaderRows(1);
            for (String column : new String[] {"Date", "Description", "Amount", "Balance"}) {
                table.addCell(new PdfPCell(new Phrase(column, BOLD)));
            }
            for (Statement.Line line : statement.lines()) {
                table.addCell(new Phrase(line.date().toString(), NORMAL));
                table.addCell(new Phrase(line.description(), NORMAL));
                table.addCell(new Phrase(line.amount().toPlainString(), NORMAL));
                table.addCell(new Phrase(line.balance().toPlainString(), NORMAL));
            }
            document.add(table);
            document.add(new Paragraph("Closing balance: " + statement.closingBalance().toPlainString(), BOLD));
            school.addFooter(document);
        });
    }

    private static void row(PdfPTable table, String label, String value) {
        table.addCell(new Phrase(label, BOLD));
        table.addCell(new Phrase(value, NORMAL));
    }

    private interface Content {
        void addTo(Document document) throws DocumentException;
    }

    private static byte[] render(Content content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();
            content.addTo(document);
            document.close();
        } catch (DocumentException e) {
            throw new ReportCardGenerationException(e);
        }
        return out.toByteArray();
    }
}
