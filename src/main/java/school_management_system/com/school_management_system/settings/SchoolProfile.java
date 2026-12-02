package school_management_system.com.school_management_system.settings;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import org.springframework.stereotype.Component;

/** The school's name and contact details, for printed documents. */
@Component
public class SchoolProfile {

    private static final Font NAME = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
    private static final Font DETAIL = FontFactory.getFont(FontFactory.HELVETICA, 9);

    private final SchoolSettingsRepository repository;

    public SchoolProfile(SchoolSettingsRepository repository) {
        this.repository = repository;
    }

    public SchoolSettings current() {
        return repository.findById(1).orElseGet(SchoolSettings::new);
    }

    /** Writes the letterhead at the top of an open document. */
    public void addLetterhead(Document document) throws DocumentException {
        SchoolSettings school = current();
        document.add(new Paragraph(school.getSchoolName(), NAME));
        String contact = Stream.of(school.getAddress(), school.getPhoneNumber(), school.getEmail())
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" | "));
        if (!contact.isEmpty()) {
            document.add(new Paragraph(contact, DETAIL));
        }
        document.add(new Paragraph(" "));
    }

    public void addFooter(Document document) throws DocumentException {
        String footer = current().getDocumentFooter();
        if (footer != null && !footer.isBlank()) {
            document.add(new Paragraph(" "));
            document.add(new Paragraph(footer, DETAIL));
        }
    }
}
