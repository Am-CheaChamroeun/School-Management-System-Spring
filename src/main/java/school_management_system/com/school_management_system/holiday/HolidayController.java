package school_management_system.com.school_management_system.holiday;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/holidays")
public class HolidayController {

    private final HolidayService holidayService;

    public HolidayController(HolidayService holidayService) {
        this.holidayService = holidayService;
    }

    @PostMapping
    public HolidayResponse create(@Valid @RequestBody HolidayRequest request) {
        return holidayService.create(request);
    }

    @GetMapping("/{id}")
    public HolidayResponse getById(@PathVariable Long id) {
        return holidayService.getById(id);
    }

    @GetMapping
    public List<HolidayResponse> getAll() {
        return holidayService.getAll();
    }

    @PutMapping("/{id}")
    public HolidayResponse update(@PathVariable Long id, @Valid @RequestBody HolidayRequest request) {
        return holidayService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        holidayService.delete(id);
    }
}
