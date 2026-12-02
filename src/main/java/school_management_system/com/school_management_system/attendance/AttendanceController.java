package school_management_system.com.school_management_system.attendance;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/attendances")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Operation(summary = "Record one; assigned class only; not future, holiday or out of term")
    @PostMapping
    public AttendanceResponse create(@Valid @RequestBody AttendanceRequest request) {
        return attendanceService.create(request);
    }

    @Operation(summary = "Record many for one subject and date")
    @PostMapping("/bulk")
    public List<AttendanceResponse> createBulk(@Valid @RequestBody BulkAttendanceRequest request) {
        return attendanceService.createBulk(request);
    }

    @Operation(summary = "View one attendance record")
    @GetMapping("/{id}")
    public AttendanceResponse getById(@PathVariable Long id) {
        return attendanceService.getById(id);
    }

    @Operation(summary = "List; students and parents scoped")
    @GetMapping
    public PageResponse<AttendanceResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return attendanceService.getAll(page, size);
    }

    @Operation(summary = "Replace attendance record")
    @PutMapping("/{id}")
    public AttendanceResponse update(@PathVariable Long id, @Valid @RequestBody AttendanceRequest request) {
        return attendanceService.update(id, request);
    }

    @Operation(summary = "Delete attendance record (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        attendanceService.delete(id);
    }

    @Operation(summary = "Every change made to a record")
    @GetMapping("/{id}/history")
    public List<AttendanceHistoryResponse> getHistory(@PathVariable Long id) {
        return attendanceService.getHistory(id);
    }
}
