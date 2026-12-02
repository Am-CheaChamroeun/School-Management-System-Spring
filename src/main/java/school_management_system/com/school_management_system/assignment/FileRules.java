package school_management_system.com.school_management_system.assignment;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

import school_management_system.com.school_management_system.common.exception.ApiException;

/** Which uploads are accepted. The content must match what the name claims. */
final class FileRules {

    private record Kind(String contentType, byte[] signature) {
    }

    private static final byte[] ZIP = {'P', 'K', 3, 4};

    private static final Map<String, Kind> KINDS = Map.of(
            "pdf", new Kind("application/pdf", "%PDF-".getBytes(StandardCharsets.US_ASCII)),
            "png", new Kind("image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G'}),
            "jpg", new Kind("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
            "jpeg", new Kind("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
            "txt", new Kind("text/plain", new byte[0]),
            "docx", new Kind("application/vnd.openxmlformats-officedocument.wordprocessingml.document", ZIP),
            "xlsx", new Kind("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ZIP),
            "pptx", new Kind("application/vnd.openxmlformats-officedocument.presentationml.presentation", ZIP));

    private FileRules() {
    }

    /** The name without any directory part or control characters. */
    static String cleanName(String submitted) {
        String name = submitted == null ? "" : submitted;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("[\\p{Cntrl}\\p{Cf}]", "")
                .trim();
        if (name.isEmpty() || name.length() > 200) {
            throw ApiException.badRequest("The file needs a name of at most 200 characters");
        }
        return name;
    }

    /** Returns the content type to serve the file with; what the client claims is ignored. */
    static String contentType(String name, byte[] content) {
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        Kind kind = name.indexOf('.') < 0 ? null : KINDS.get(extension);
        if (kind == null) {
            throw ApiException.badRequest("Allowed file types: pdf, png, jpg, txt, docx, xlsx, pptx");
        }
        int length = kind.signature().length;
        boolean matches = content.length >= length
                && Arrays.equals(content, 0, length, kind.signature(), 0, length);
        if (matches && length == 0) {
            for (byte value : content) {
                if (value == 0) {
                    matches = false;
                    break;
                }
            }
        }
        if (!matches) {
            throw ApiException.badRequest("The file's content does not match its ." + extension + " name");
        }
        return kind.contentType();
    }
}
