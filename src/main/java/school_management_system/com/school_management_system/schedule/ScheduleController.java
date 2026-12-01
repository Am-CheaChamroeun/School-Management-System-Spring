package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/schedule")
public class ScheduleController {

    private final ScheduleService scheduleService;

    private final SlotRosterService slotRosterService;

    public ScheduleController(ScheduleService scheduleService, SlotRosterService slotRosterService) {
        this.scheduleService = scheduleService;
        this.slotRosterService = slotRosterService;
    }

    @Operation(summary = "Class list of a weekly slot on one date, with attendance already taken")
    @GetMapping("/slots/{timetableId}/roster")
    public List<SlotRosterEntry> getSlotRoster(
            @PathVariable Long timetableId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return slotRosterService.getRoster(timetableId, date);
    }

    @Operation(summary = "Dated lessons for up to 31 days, limited to what the caller may see")
    @GetMapping
    public List<LessonResponse> getSchedule(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long classRoomId,
            @RequestParam(required = false) Long teacherId) {
        return scheduleService.getSchedule(from, to, classRoomId, teacherId);
    }

    @Operation(summary = "Cancel, move or find a substitute for one lesson on one date")
    @PostMapping("/changes")
    public LessonResponse createChange(@Valid @RequestBody LessonChangeRequest request) {
        return scheduleService.createChange(request);
    }

    @Operation(summary = "Undo a change to a lesson that has not happened yet")
    @DeleteMapping("/changes/{id}")
    public void deleteChange(@PathVariable Long id) {
        scheduleService.deleteChange(id);
    }

    @Operation(summary = "Students of a changed lesson, for the teacher who holds it")
    @GetMapping("/changes/{id}/roster")
    public List<RosterEntry> getRoster(@PathVariable Long id) {
        return scheduleService.getRoster(id);
    }
}
