package school_management_system.com.school_management_system.transcript;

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
class TranscriptPdf {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 11);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

    private final SchoolProfile school;

    TranscriptPdf(SchoolProfile school) {
        this.school = school;
    }

    byte[] render(TranscriptResponse transcript) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();
            school.addLetterhead(document);
            document.add(new Paragraph("Academic Transcript", TITLE));
            document.add(new Paragraph(
                    transcript.studentName() + " (" + transcript.studentNumber() + ")", NORMAL));
            for (TranscriptResponse.TermResult term : transcript.terms()) {
                document.add(new Paragraph(" "));
                String heading = term.term() != null ? term.term() : "No term";
                document.add(new Paragraph(term.academicYear() != null
                        ? heading + " - " + term.academicYear() : heading, BOLD));
                PdfPTable table = new PdfPTable(new float[] {5, 2, 2, 2, 2});
                table.setWidthPercentage(100);
                table.setSpacingBefore(6);
                for (String column : new String[] {"Subject", "Credits", "Score", "Grade", "Points"}) {
                    table.addCell(new PdfPCell(new Phrase(column, BOLD)));
                }
                for (TranscriptResponse.SubjectResult subject : term.subjects()) {
                    table.addCell(new Phrase(subject.name() + (subject.complete() ? "" : " *")
                            + (subject.dropped() ? " (dropped)" : ""), NORMAL));
                    table.addCell(new Phrase(String.valueOf(subject.credits()), NORMAL));
                    table.addCell(new Phrase(text(subject.score()), NORMAL));
                    table.addCell(new Phrase(text(subject.letterGrade()), NORMAL));
                    table.addCell(new Phrase(text(subject.gradePoint()), NORMAL));
                }
                document.add(table);
                document.add(new Paragraph("Term GPA: " + text(term.gpa()), NORMAL));
            }
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Cumulative GPA: " + text(transcript.cumulativeGpa())
                    + "    Credits: " + transcript.totalCredits(), BOLD));
            document.add(new Paragraph("* Not all weighted assessments have a published grade yet.", NORMAL));
            school.addFooter(document);
            document.close();
        } catch (DocumentException e) {
            throw new ReportCardGenerationException(e);
        }
        return out.toByteArray();
    }

    private static String text(Object value) {
        return value == null ? "-" : value.toString();
    }
}
