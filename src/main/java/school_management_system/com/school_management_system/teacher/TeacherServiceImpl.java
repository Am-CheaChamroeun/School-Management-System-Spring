package school_management_system.com.school_management_system.teacher;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.term.TermRepository;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;
import school_management_system.com.school_management_system.timetable.TimetableResponse;

@Service
  public class TeacherServiceImpl implements TeacherService {

      private final TeacherRepository teacherRepository;
      private final SubjectRepository subjectRepository;
      private final CurrentUserProvider currentUserProvider;
      private final TimetableRepository timetableRepository;
      private final EnrollmentRepository enrollmentRepository;
      private final GradeRepository gradeRepository;
      private final TermRepository termRepository;
    private final Clock clock;

      public TeacherServiceImpl(
              TeacherRepository teacherRepository,
              SubjectRepository subjectRepository,
              CurrentUserProvider currentUserProvider,
              TimetableRepository timetableRepository,
              EnrollmentRepository enrollmentRepository,
              GradeRepository gradeRepository,
              TermRepository termRepository,
            Clock clock) {
          this.teacherRepository = teacherRepository;
          this.subjectRepository = subjectRepository;
          this.currentUserProvider = currentUserProvider;
          this.timetableRepository = timetableRepository;
          this.enrollmentRepository = enrollmentRepository;
          this.gradeRepository = gradeRepository;
          this.termRepository = termRepository;
          this.clock = clock;
    }

      @Override
      @Transactional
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
      @Transactional(readOnly = true)
      public TeacherResponse getById(Long id) {
          Teacher teacher = teacherRepository.findById(id)
                  .orElseThrow(() -> new TeacherNotFoundException(id));
          return toResponse(teacher);
      }

      @Override
      @Transactional(readOnly = true)
      public PageResponse<TeacherResponse> getAll(int page, int size) {
          Page<Teacher> teacherPage = teacherRepository.findAll(Paging.of(page, size, Sort.by("id")));
          Page<TeacherResponse> responsePage = teacherPage.map(this::toResponse);
          return PageResponse.from(responsePage);
      }

      @Override
      @Transactional(readOnly = true)
      public TeacherMeResponse getMe() {
          Long teacherId = currentUserProvider.getOwnTeacherId();
          Teacher teacher = teacherRepository.findById(teacherId)
                  .orElseThrow(() -> new TeacherNotFoundException(teacherId));

          List<Timetable> allTeaching = timetableRepository.findByTeacherId(teacherId).stream()
                  .filter(slot -> slot.isInForceOn(LocalDate.now(clock)))
                  .toList();
          List<Enrollment> activeEnrollments = findActiveEnrollmentsThisTerm(teacherId);

          TeacherMeResponse response = new TeacherMeResponse();
          response.setProfile(toResponse(teacher));
          response.setTodaysSchedule(buildTodaysSchedule(teacherId));
          response.setClassRoomsTaught(buildClassRoomsTaught(allTeaching));
          response.setTotalStudents(activeEnrollments.stream()
                  .map(e -> e.getStudent().getId())
                  .distinct()
                  .count());
          response.setPendingGradeCount(countWithoutAnyGrade(activeEnrollments));
          return response;
      }

      @Override
      @Transactional
      public TeacherResponse updateOwnPhoneNumber(UpdateOwnPhoneNumberRequest request) {
          Long teacherId = currentUserProvider.getOwnTeacherId();
          Teacher teacher = teacherRepository.findById(teacherId)
                  .orElseThrow(() -> new TeacherNotFoundException(teacherId));

          teacher.setPhoneNumber(request.getPhoneNumber());

          Teacher saved = teacherRepository.save(teacher);
          return toResponse(saved);
      }

      @Override
      @Transactional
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
      @Transactional
      public void delete(Long id) {
          teacherRepository.deleteById(id);
      }

      @Override
      @Transactional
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

    //   ========================= Private Helper Methods ========================

      private List<Enrollment> findActiveEnrollmentsThisTerm(Long teacherId) {
          return termRepository.findByCurrentTrue()
                  .map(currentTerm -> enrollmentRepository.findForTeacher(teacherId,
                          currentUserProvider.isSubjectWideTeacherScope(),
                          LocalDate.now(clock), EnrollmentStatus.ACTIVE, currentTerm.getId()))
                  .orElse(List.of());
      }

      private long countWithoutAnyGrade(List<Enrollment> enrollments) {
          if (enrollments.isEmpty()) {
              return 0;
          }
          List<Long> ids = enrollments.stream().map(Enrollment::getId).toList();
          return ids.size() - gradeRepository.findGradedEnrollmentIds(ids).size();
      }

      private List<TimetableResponse> buildTodaysSchedule(Long teacherId) {
          LocalDate today = LocalDate.now(clock);
          return timetableRepository.findByTeacherIdAndDayOfWeek(teacherId, today.getDayOfWeek()).stream()
                  .filter(slot -> slot.isInForceOn(today))
                  .sorted((a, b) -> a.getStartTime().compareTo(b.getStartTime()))
                  .map(this::toTimetableResponse)
                  .toList();
      }

      private List<ClassRoomSummary> buildClassRoomsTaught(List<Timetable> timetables) {
          return timetables.stream()
                  .map(Timetable::getClassRoom)
                  .filter(classRoom -> classRoom != null)
                  .collect(Collectors.toMap(ClassRoom::getId, classRoom -> classRoom, (a, b) -> a, java.util.LinkedHashMap::new))
                  .values().stream()
                  .map(classRoom -> new ClassRoomSummary(classRoom.getId(), classRoom.getName()))
                  .toList();
      }

      private TimetableResponse toTimetableResponse(Timetable timetable) {
          TimetableResponse response = new TimetableResponse();
          response.setId(timetable.getId());
          response.setTitle(timetable.getTitle());
          response.setDayOfWeek(timetable.getDayOfWeek());
          response.setStartTime(timetable.getStartTime());
          response.setEndTime(timetable.getEndTime());
          response.setRoom(timetable.getRoom());
        response.setValidFrom(timetable.getValidFrom());
        response.setValidTo(timetable.getValidTo());

          ClassRoom classRoom = timetable.getClassRoom();
          if (classRoom != null) {
              response.setClassRoom(new ClassRoomSummary(classRoom.getId(), classRoom.getName()));
          }

          Subject subject = timetable.getSubject();
          if (subject != null) {
              response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));
          }

          Teacher teacher = timetable.getTeacher();
          if (teacher != null) {
              response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));
          }

          return response;
      }

      private TeacherResponse toResponse(Teacher teacher) {
          TeacherResponse response = new TeacherResponse();
          response.setId(teacher.getId());
          response.setFirstName(teacher.getFirstName());
          response.setLastName(teacher.getLastName());
          // Personal contact details are for staff; families use in-app messaging.
          if (!currentUserProvider.isStudent() && !currentUserProvider.isParent()) {
              response.setEmail(teacher.getEmail());
              response.setPhoneNumber(teacher.getPhoneNumber());
          }
          response.setSubjects(
                  teacher.getSubjects().stream()
                          .map(s -> new SubjectSummary(s.getId(), s.getName()))
                          .toList());
          return response;
      }
  }
