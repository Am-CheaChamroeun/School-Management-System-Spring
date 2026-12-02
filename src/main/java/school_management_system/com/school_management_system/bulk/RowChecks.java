package school_management_system.com.school_management_system.bulk;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Collects the problems found in a file, row by row. */
class RowChecks {

    private final Validator validator;
    private final List<ImportError> errors = new ArrayList<>();
    private final Map<String, Integer> emailRows = new HashMap<>();

    RowChecks(Validator validator) {
        this.validator = validator;
    }

    void add(CsvTable.Row row, String column, String message) {
        errors.add(new ImportError(row.number(), column, message));
    }

    LocalDate date(CsvTable.Row row, String column) {
        String value = row.get(column);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            add(row, column, column + " must be a date written as yyyy-MM-dd");
            return null;
        }
    }

    /** The same rules the single-record endpoint applies. */
    void beanRules(CsvTable.Row row, Object request) {
        validator.validate(request).stream()
                .sorted(Comparator.comparing((ConstraintViolation<Object> v) -> v.getPropertyPath().toString())
                        .thenComparing(ConstraintViolation::getMessage))
                .forEach(v -> add(row, v.getPropertyPath().toString(), v.getMessage()));
    }

    void uniqueEmailInFile(CsvTable.Row row) {
        String email = row.get("email");
        if (email == null) {
            return;
        }
        Integer first = emailRows.putIfAbsent(email.toLowerCase(Locale.ROOT), row.number());
        if (first != null) {
            add(row, "email", "The same email is already used in row " + first);
        }
    }

    List<ImportError> errors() {
        return errors.stream().sorted(Comparator.comparingInt(ImportError::row)).toList();
    }
}
