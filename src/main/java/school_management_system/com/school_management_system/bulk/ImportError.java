package school_management_system.com.school_management_system.bulk;

import io.swagger.v3.oas.annotations.media.Schema;

public record ImportError(
        @Schema(description = "Spreadsheet row number; the header is row 1") int row,
        @Schema(description = "Column the problem is in, or null when it concerns the whole row") String column,
        String message) {
}
