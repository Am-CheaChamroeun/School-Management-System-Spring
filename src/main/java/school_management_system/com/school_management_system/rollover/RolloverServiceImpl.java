package school_management_system.com.school_management_system.rollover;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.ClassRoomSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;

/**
 * Preview and execute share one buildPlan() on purpose: what the admin sees in
 * the preview is exactly what execute will do, because it's the same code.
 *
 * The plan is worked out from a snapshot of who is in each classroom *before*
 * anything changes. That's what makes "Grade 9 -> Grade 10" and "Grade 10
 * graduates" safe in the same rollover: the Grade 9 students moving in were
 * never part of Grade 10's snapshot, so they can't accidentally graduate too.
 */
@Service
public class RolloverServiceImpl implements RolloverService {

    private final ClassRoomRepository classRoomRepository;
    private final StudentRepository studentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public RolloverServiceImpl(
            ClassRoomRepository classRoomRepository,
            StudentRepository studentRepository,
            ApplicationEventPublisher eventPublisher) {
        this.classRoomRepository = classRoomRepository;
        this.studentRepository = studentRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public RolloverResponse preview(RolloverRequest request) {
        return buildPlan(request).response();
    }

    // @Transactional: hundreds of students change at once. If one save fails,
    // every change rolls back - never half a school promoted.
    @Override
    @Transactional
    public RolloverResponse execute(RolloverRequest request) {
        RolloverPlan plan = buildPlan(request);
        if (!plan.response().getCapacityIssues().isEmpty()) {
            throw new RolloverCapacityExceededException(plan.response().getCapacityIssues().size());
        }

        List<Student> changed = new ArrayList<>();
        List<RolloverCompletedEvent.Entry> entries = new ArrayList<>();
        for (PlannedMove move : plan.moves()) {
            move.student().setClassRoom(move.target());
            changed.add(move.student());
            entries.add(toEventEntry(move.student(), move.target().getName()));
        }
        for (Student graduate : plan.graduates()) {
            graduate.setClassRoom(null);
            graduate.setStatus(StudentStatus.GRADUATED);
            changed.add(graduate);
            entries.add(toEventEntry(graduate, null));
        }
        studentRepository.saveAll(changed);
        eventPublisher.publishEvent(new RolloverCompletedEvent(entries));

        plan.response().setExecuted(true);
        return plan.response();
    }

    //   ========================= Private Helper Methods ========================

    private record PlannedMove(Student student, ClassRoom target) {
    }

    private record RolloverPlan(List<PlannedMove> moves, List<Student> graduates, RolloverResponse response) {
    }

    private RolloverPlan buildPlan(RolloverRequest request) {
        validateShape(request);
        Map<Long, ClassRoom> classRooms = loadClassRooms(request);

        // Snapshot of every source classroom, taken before anything moves.
        Map<Long, List<Student>> studentsBySource = new LinkedHashMap<>();
        request.getMappings().forEach(mapping -> studentsBySource.put(
                mapping.getFromClassRoomId(), studentRepository.findByClassRoom_Id(mapping.getFromClassRoomId())));
        request.getGraduatingClassRoomIds().forEach(id -> studentsBySource.put(
                id, studentRepository.findByClassRoom_Id(id)));

        Set<Long> heldBackIds = request.getHeldBackStudentIds();
        validateHeldBackStudentsAreInPlan(heldBackIds, studentsBySource);

        List<PlannedMove> moves = new ArrayList<>();
        List<ClassRoomMoveSummary> moveSummaries = new ArrayList<>();
        for (ClassRoomMapping mapping : request.getMappings()) {
            ClassRoom target = classRooms.get(mapping.getToClassRoomId());
            List<Student> moving = withoutHeldBack(studentsBySource.get(mapping.getFromClassRoomId()), heldBackIds);
            moving.forEach(student -> moves.add(new PlannedMove(student, target)));
            moveSummaries.add(new ClassRoomMoveSummary(
                    summaryOf(classRooms.get(mapping.getFromClassRoomId())), summaryOf(target), moving.size()));
        }

        List<Student> graduates = new ArrayList<>();
        List<ClassRoomGraduationSummary> graduationSummaries = new ArrayList<>();
        for (Long classRoomId : request.getGraduatingClassRoomIds()) {
            List<Student> graduating = withoutHeldBack(studentsBySource.get(classRoomId), heldBackIds);
            graduates.addAll(graduating);
            graduationSummaries.add(new ClassRoomGraduationSummary(
                    summaryOf(classRooms.get(classRoomId)), graduating.size()));
        }

        List<StudentSummary> heldBackStudents = studentsBySource.values().stream()
                .flatMap(List::stream)
                .filter(student -> heldBackIds.contains(student.getId()))
                .map(student -> new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()))
                .toList();

        RolloverResponse response = new RolloverResponse();
        response.setExecuted(false);
        response.setPromotedCount(moves.size());
        response.setGraduatedCount(graduates.size());
        response.setHeldBackCount(heldBackStudents.size());
        response.setMoves(moveSummaries);
        response.setGraduations(graduationSummaries);
        response.setHeldBackStudents(heldBackStudents);
        response.setCapacityIssues(findCapacityIssues(request, classRooms, studentsBySource, moves, heldBackIds));
        response.setWarnings(findClassRoomsLeftOutOfPlan(classRooms.keySet()));
        return new RolloverPlan(moves, graduates, response);
    }

    private void validateShape(RolloverRequest request) {
        if (request.getMappings().isEmpty() && request.getGraduatingClassRoomIds().isEmpty()) {
            throw new InvalidRolloverRequestException("Provide at least one mapping or graduating classroom");
        }

        Set<Long> sourceIds = new HashSet<>();
        for (ClassRoomMapping mapping : request.getMappings()) {
            if (mapping.getFromClassRoomId().equals(mapping.getToClassRoomId())) {
                throw new InvalidRolloverRequestException(
                        "Classroom " + mapping.getFromClassRoomId() + " is mapped to itself - "
                                + "use heldBackStudentIds for students who stay");
            }
            if (!sourceIds.add(mapping.getFromClassRoomId())) {
                throw new InvalidRolloverRequestException(
                        "Classroom " + mapping.getFromClassRoomId() + " appears more than once in the plan");
            }
        }
        for (Long classRoomId : request.getGraduatingClassRoomIds()) {
            if (!sourceIds.add(classRoomId)) {
                throw new InvalidRolloverRequestException(
                        "Classroom " + classRoomId + " appears more than once in the plan");
            }
        }
    }

    private Map<Long, ClassRoom> loadClassRooms(RolloverRequest request) {
        Set<Long> ids = new HashSet<>(request.getGraduatingClassRoomIds());
        request.getMappings().forEach(mapping -> {
            ids.add(mapping.getFromClassRoomId());
            ids.add(mapping.getToClassRoomId());
        });

        Map<Long, ClassRoom> classRooms = new HashMap<>();
        for (Long id : ids) {
            classRooms.put(id, classRoomRepository.findById(id)
                    .orElseThrow(() -> new ClassRoomNotFoundException(id)));
        }
        return classRooms;
    }

    private void validateHeldBackStudentsAreInPlan(Set<Long> heldBackIds, Map<Long, List<Student>> studentsBySource) {
        Set<Long> studentIdsInPlan = new HashSet<>();
        studentsBySource.values().forEach(students -> students.forEach(student -> studentIdsInPlan.add(student.getId())));

        for (Long heldBackId : heldBackIds) {
            if (!studentIdsInPlan.contains(heldBackId)) {
                throw new InvalidRolloverRequestException(
                        "Held-back student " + heldBackId + " is not in any classroom being promoted or graduated");
            }
        }
    }

    // Who ends up in each target: everyone moving in, plus whoever was already
    // there and isn't leaving (all of them if the target isn't itself a source,
    // otherwise only its held-back students).
    private List<CapacityIssue> findCapacityIssues(
            RolloverRequest request,
            Map<Long, ClassRoom> classRooms,
            Map<Long, List<Student>> studentsBySource,
            List<PlannedMove> moves,
            Set<Long> heldBackIds) {
        Map<Long, Integer> incomingByTarget = new LinkedHashMap<>();
        moves.forEach(move -> incomingByTarget.merge(move.target().getId(), 1, Integer::sum));

        List<CapacityIssue> issues = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : incomingByTarget.entrySet()) {
            ClassRoom target = classRooms.get(entry.getKey());
            if (target.getCapacity() == null) {
                continue;
            }

            List<Student> targetSnapshot = studentsBySource.get(target.getId());
            long staying = targetSnapshot != null
                    ? targetSnapshot.stream().filter(student -> heldBackIds.contains(student.getId())).count()
                    : studentRepository.countByClassRoom_Id(target.getId());

            int total = (int) staying + entry.getValue();
            if (total > target.getCapacity()) {
                issues.add(new CapacityIssue(summaryOf(target), target.getCapacity(), total));
            }
        }
        return issues;
    }

    private List<String> findClassRoomsLeftOutOfPlan(Set<Long> classRoomIdsInPlan) {
        List<String> warnings = new ArrayList<>();
        for (ClassRoom classRoom : classRoomRepository.findAll()) {
            if (classRoomIdsInPlan.contains(classRoom.getId())) {
                continue;
            }
            long studentCount = studentRepository.countByClassRoom_Id(classRoom.getId());
            if (studentCount > 0) {
                warnings.add(classRoom.getName() + " has " + studentCount
                        + " student(s) but is not in the plan - they will stay where they are");
            }
        }
        return warnings;
    }

    private List<Student> withoutHeldBack(List<Student> students, Set<Long> heldBackIds) {
        return students.stream()
                .filter(student -> !heldBackIds.contains(student.getId()))
                .toList();
    }

    private RolloverCompletedEvent.Entry toEventEntry(Student student, String newClassRoomName) {
        Long userId = student.getUser() != null ? student.getUser().getId() : null;
        return new RolloverCompletedEvent.Entry(student.getId(), userId, student.getFirstName(), newClassRoomName);
    }

    private ClassRoomSummary summaryOf(ClassRoom classRoom) {
        return new ClassRoomSummary(classRoom.getId(), classRoom.getName());
    }
}
