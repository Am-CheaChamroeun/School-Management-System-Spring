package school_management_system.com.school_management_system.announcement;

import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("api/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @Operation(summary = "Publish; teachers only to own homeroom class")
    @PostMapping
    public AnnouncementResponse create(@Valid @RequestBody AnnouncementRequest request) {
        return announcementService.create(request);
    }

    @Operation(summary = "Personal feed, pinned then newest")
    @GetMapping("/me")
    public PageResponse<AnnouncementResponse> getMyFeed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return announcementService.getMyFeed(page, size);
    }

    @Operation(summary = "List announcements")
    @GetMapping
    public PageResponse<AnnouncementResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return announcementService.getAll(page, size);
    }

    @Operation(summary = "View if visible to caller, else 404")
    @GetMapping("/{id}")
    public AnnouncementResponse getById(@PathVariable Long id) {
        return announcementService.getById(id);
    }

    @Operation(summary = "Edit; teachers own posts only")
    @PutMapping("/{id}")
    public AnnouncementResponse update(@PathVariable Long id, @Valid @RequestBody AnnouncementRequest request) {
        return announcementService.update(id, request);
    }

    @Operation(summary = "Delete; teachers own posts only")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        announcementService.delete(id);
    }
}
