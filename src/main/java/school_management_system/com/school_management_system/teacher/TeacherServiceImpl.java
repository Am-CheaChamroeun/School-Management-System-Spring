package school_management_system.com.school_management_system.teacher;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;

@Service
  public class TeacherServiceImpl implements TeacherService {

      private final TeacherRepository teacherRepository;
      private final SubjectRepository subjectRepository;

      public TeacherServiceImpl(TeacherRepository teacherRepository, SubjectRepository subjectRepository) {
          this.teacherRepository = teacherRepository;
          this.subjectRepository = subjectRepository;
      }

      @Override
      public TeacherResponse create(TeacherRequest request) {
          Teacher teacher = new Teacher();
          teacher.setFirstName(request.getFirstName());
          teacher.setLastName(request.getLastName());
          teacher.setEmail(request.getEmail());
          teacher.setPhoneNumber(request.getPhoneNumber());

          Teacher saved = teacherRepository.save(teacher);
          return toResponse(saved);
      }

      @Override
      public TeacherResponse getById(Long id) {
          Teacher teacher = teacherRepository.findById(id)
                  .orElseThrow(() -> new TeacherNotFoundException(id));
          return toResponse(teacher);
      }

      @Override
      public PageResponse<TeacherResponse> getAll(int page, int size) {
          Page<Teacher> teacherPage = teacherRepository.findAll(PageRequest.of(page - 1, size));
          Page<TeacherResponse> responsePage = teacherPage.map(this::toResponse);
          return PageResponse.from(responsePage);
      }

      @Override
      public TeacherResponse update(Long id, TeacherRequest request) {
          Teacher teacher = teacherRepository.findById(id)
                  .orElseThrow(() -> new TeacherNotFoundException(id));

          teacher.setFirstName(request.getFirstName());
          teacher.setLastName(request.getLastName());
          teacher.setEmail(request.getEmail());
          teacher.setPhoneNumber(request.getPhoneNumber());

          Teacher saved = teacherRepository.save(teacher);
          return toResponse(saved);
      }

      @Override
      public void delete(Long id) {
          teacherRepository.deleteById(id);
      }

      @Override
      public TeacherResponse assignSubjects(Long teacherId, List<Long> subjectIds) {
          Teacher teacher = teacherRepository.findById(teacherId)
                  .orElseThrow(() -> new TeacherNotFoundException(teacherId));

          Set<Subject> subjects = subjectIds.stream()
                  .map(subjectId -> subjectRepository.findById(subjectId)
                          .orElseThrow(() -> new SubjectNotFoundException(subjectId)))
                  .collect(Collectors.toSet());

          teacher.setSubjects(subjects);

          Teacher saved = teacherRepository.save(teacher);
          return toResponse(saved);
      }

      private TeacherResponse toResponse(Teacher teacher) {
          TeacherResponse response = new TeacherResponse();
          response.setId(teacher.getId());
          response.setFirstName(teacher.getFirstName());
          response.setLastName(teacher.getLastName());
          response.setEmail(teacher.getEmail());
          response.setPhoneNumber(teacher.getPhoneNumber());
          response.setSubjects(
                  teacher.getSubjects().stream()
                          .map(s -> new SubjectSummary(s.getId(), s.getName()))
                          .toList());
          return response;
      }
  }
