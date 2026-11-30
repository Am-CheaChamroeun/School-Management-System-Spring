package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.export.CsvReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A CSV file whose first row names the columns. */
class CsvTable {

    static final int MAX_ROWS = 500;

    /**
     * @param number the row number a spreadsheet shows (the header is row 1)
     * @param cellCountMatches false when the row has more or fewer cells than the header
     */
    record Row(int number, Map<String, String> values, boolean cellCountMatches) {

        /** The trimmed cell, or null when it is empty or the column is absent. */
        String get(String column) {
            String value = values.get(column.toLowerCase(Locale.ROOT));
            return value == null || value.isBlank() ? null : value.strip();
        }
    }

    private CsvTable() {
    }

    /**
     * @param required columns the header must contain
     * @param optional other columns that are read
     * @param ignored columns an export adds, accepted and skipped
     */
    static List<Row> parse(byte[] content, List<String> required, List<String> optional, List<String> ignored) {
        List<List<String>> lines = CsvReader.read(content);
        if (lines.isEmpty()) {
            throw ApiException.badRequest("The file is empty");
        }
        List<String> header = lines.get(0).stream().map(name -> name.strip().toLowerCase(Locale.ROOT)).toList();
        List<String> known = new ArrayList<>();
        for (List<String> group : List.of(required, optional, ignored)) {
            group.forEach(name -> known.add(name.toLowerCase(Locale.ROOT)));
        }
        for (String name : header) {
            if (!known.contains(name)) {
                throw ApiException.badRequest("Unknown column '" + name + "'. Expected columns: "
                        + String.join(", ", required) + "; optional: " + String.join(", ", optional));
            }
        }
        if (header.stream().distinct().count() != header.size()) {
            throw ApiException.badRequest("A column name appears more than once");
        }
        for (String name : required) {
            if (!header.contains(name.toLowerCase(Locale.ROOT))) {
                throw ApiException.badRequest("Missing column '" + name + "'");
            }
        }

        List<Row> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            List<String> cells = lines.get(i);
            // Spreadsheet programs often leave empty rows at the end.
            if (cells.stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (int c = 0; c < header.size() && c < cells.size(); c++) {
                values.put(header.get(c), cells.get(c));
            }
            rows.add(new Row(i + 1, values, cells.size() == header.size()));
        }
        if (rows.isEmpty()) {
            throw ApiException.badRequest("The file has a header but no data rows");
        }
        if (rows.size() > MAX_ROWS) {
            throw ApiException.badRequest("A file can contain at most " + MAX_ROWS + " rows; split it into smaller files");
        }
        return rows;
    }
}
