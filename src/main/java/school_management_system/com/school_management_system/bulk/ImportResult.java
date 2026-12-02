package school_management_system.com.school_management_system.bulk;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ImportResult(
        @Schema(description = "True when the file was only checked") boolean dryRun,
        int totalRows,
        int importedRows,
        @Schema(description = "Empty when every row is valid") List<ImportError> errors) {
}
