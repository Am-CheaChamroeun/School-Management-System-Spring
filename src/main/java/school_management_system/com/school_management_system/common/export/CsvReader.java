package school_management_system.com.school_management_system.common.export;

import school_management_system.com.school_management_system.common.exception.ApiException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads comma-separated text (RFC 4180): quoted cells may contain commas, quotes
 * written twice, and line breaks. It is the counterpart of {@link Csv}.
 */
public final class CsvReader {

    private CsvReader() {
    }

    /** Every row, including the header. A row number is its position in the list plus one. */
    public static List<List<String>> read(byte[] content) {
        String text = decode(content);
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        boolean closed = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    cell.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                    closed = true;
                }
            } else if (c == ',') {
                row.add(unescape(cell));
                closed = false;
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(unescape(cell));
                rows.add(row);
                row = new ArrayList<>();
                closed = false;
            } else if (closed) {
                throw malformed(rows.size() + 1, "text follows a closing quote");
            } else if (c == '"') {
                if (!cell.isEmpty()) {
                    throw malformed(rows.size() + 1, "a quote appears inside an unquoted cell");
                }
                quoted = true;
            } else {
                cell.append(c);
            }
        }
        if (quoted) {
            throw malformed(rows.size() + 1, "a quoted cell is never closed");
        }
        // The last row does not need a line break after it.
        if (!row.isEmpty() || !cell.isEmpty() || closed) {
            row.add(unescape(cell));
            rows.add(row);
        }
        return rows;
    }

    private static String decode(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
            if (text.indexOf('\0') >= 0) {
                throw ApiException.badRequest("The file is not a text CSV file");
            }
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw ApiException.badRequest("The file must be saved as CSV with UTF-8 encoding");
        }
    }

    /** Takes the cell's text, removing the apostrophe that {@link Csv} puts before formula-like values. */
    private static String unescape(StringBuilder cell) {
        String text = cell.toString();
        cell.setLength(0);
        if (text.length() > 1 && text.charAt(0) == '\'' && "=+-@\t\r".indexOf(text.charAt(1)) >= 0) {
            return text.substring(1);
        }
        return text;
    }

    private static ApiException malformed(int row, String problem) {
        return ApiException.badRequest("The CSV file cannot be read: row " + row + ", " + problem);
    }
}
