package school_management_system.com.school_management_system.teacher;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface TeacherService {

      @PreAuthorize("hasRole('ADMIN')")
      TeacherResponse create(TeacherRequest request);

      TeacherResponse getById(Long id);

      PageResponse<TeacherResponse> getAll(int page, int size);

      @PreAuthorize("hasRole('TEACHER')")
      TeacherMeResponse getMe();

      @PreAuthorize("hasRole('TEACHER')")
      TeacherResponse updateOwnPhoneNumber(UpdateOwnPhoneNumberRequest request);

      @PreAuthorize("hasRole('ADMIN')")
      TeacherResponse update(Long id, TeacherRequest request);

      @PreAuthorize("hasRole('ADMIN')")
      void delete(Long id);

      @PreAuthorize("hasRole('ADMIN')")
      TeacherResponse assignSubjects(Long teacherId, List<Long> subjectIds);
}
