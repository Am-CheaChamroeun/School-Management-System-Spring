package school_management_system.com.school_management_system.announcement;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.ClassRoomSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.user.Role;

@Service
public class AnnouncementServiceImpl implements AnnouncementService {

    // Pinned notices first, then newest first - what a notice board looks like.
    private static final Sort FEED_ORDER = Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final AnnouncementRepository announcementRepository;
    private final ClassRoomRepository classRoomRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AnnouncementServiceImpl(
            AnnouncementRepository announcementRepository,
            ClassRoomRepository classRoomRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider,
            ApplicationEventPublisher eventPublisher) {
        this.announcementRepository = announcementRepository;
        this.classRoomRepository = classRoomRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public AnnouncementResponse create(AnnouncementRequest request) {
        ClassRoom classRoom = resolveClassRoom(request);
        assertCanPostTo(request.getAudience(), classRoom);

        Announcement announcement = new Announcement();
        applyRequest(announcement, request, classRoom);
        announcement.setAuthorUserId(currentUserProvider.getPrincipal().getId());
        announcement.setAuthorRole(currentUserProvider.getPrincipal().getRole());
        announcement.setCreatedAt(LocalDateTime.now());

        Announcement saved = announcementRepository.save(announcement);
        eventPublisher.publishEvent(new AnnouncementPublishedEvent(
                saved.getTitle(),
                saved.getAudience(),
                classRoom != null ? classRoom.getId() : null,
                saved.getAuthorUserId()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> getMyFeed(int page, int size) {
        Pageable pageable = Paging.of(page, size, FEED_ORDER);
        Page<Announcement> announcementPage = isAdmin()
                ? announcementRepository.findAll(pageable)
                : announcementRepository.findVisible(visibleAudiences(), visibleClassRoomIds(), pageable);
        return PageResponse.from(announcementPage.map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> getAll(int page, int size) {
        Page<Announcement> announcementPage = announcementRepository.findAll(Paging.of(page, size, FEED_ORDER));
        return PageResponse.from(announcementPage.map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public AnnouncementResponse getById(Long id) {
        Announcement announcement = findAnnouncement(id);
        if (!isAdmin() && !isVisibleToMe(announcement)) {
            // 404, not 403: a student shouldn't learn that another class's notice exists.
            throw new AnnouncementNotFoundException(id);
        }
        return toResponse(announcement);
    }

    @Override
    @Transactional
    public AnnouncementResponse update(Long id, AnnouncementRequest request) {
        Announcement announcement = findAnnouncement(id);
        assertCanEdit(announcement);

        ClassRoom classRoom = resolveClassRoom(request);
        assertCanPostTo(request.getAudience(), classRoom);

        applyRequest(announcement, request, classRoom);
        announcement.setUpdatedAt(LocalDateTime.now());

        Announcement saved = announcementRepository.save(announcement);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Announcement announcement = findAnnouncement(id);
        assertCanEdit(announcement);
        announcementRepository.delete(announcement);
    }

    //   ========================= Private Helper Methods ========================

    private ClassRoom resolveClassRoom(AnnouncementRequest request) {
        boolean isClassRoomAudience = request.getAudience() == AnnouncementAudience.CLASSROOM;
        if (isClassRoomAudience && request.getClassRoomId() == null) {
            throw new InvalidAnnouncementAudienceException("classRoomId is required when audience is CLASSROOM");
        }
        if (!isClassRoomAudience && request.getClassRoomId() != null) {
            throw new InvalidAnnouncementAudienceException("classRoomId is only allowed when audience is CLASSROOM");
        }
        if (!isClassRoomAudience) {
            return null;
        }
        return classRoomRepository.findById(request.getClassRoomId())
                .orElseThrow(() -> new ClassRoomNotFoundException(request.getClassRoomId()));
    }

    private void assertCanPostTo(AnnouncementAudience audience, ClassRoom classRoom) {
        if (!currentUserProvider.isTeacher()) {
            return;
        }
        boolean ownsClassRoom = audience == AnnouncementAudience.CLASSROOM
                && classRoom.getHomeroomTeacher() != null
                && classRoom.getHomeroomTeacher().getId().equals(currentUserProvider.getOwnTeacherId());
        if (!ownsClassRoom) {
            throw new AccessDeniedException("Teachers can only post announcements to their own homeroom class");
        }
    }

    private void assertCanEdit(Announcement announcement) {
        if (isAdmin()) {
            return;
        }
        if (!announcement.getAuthorUserId().equals(currentUserProvider.getPrincipal().getId())) {
            throw new AccessDeniedException("You can only change announcements you posted");
        }
    }

    private boolean isVisibleToMe(Announcement announcement) {
        if (announcement.getAudience() == AnnouncementAudience.CLASSROOM) {
            return visibleClassRoomIds().contains(announcement.getClassRoom().getId());
        }
        return visibleAudiences().contains(announcement.getAudience());
    }

    private List<AnnouncementAudience> visibleAudiences() {
        AnnouncementAudience ownRoleAudience = switch (currentUserProvider.getPrincipal().getRole()) {
            case TEACHER -> AnnouncementAudience.TEACHERS;
            case STUDENT -> AnnouncementAudience.STUDENTS;
            case PARENT -> AnnouncementAudience.PARENTS;
            case ADMIN -> AnnouncementAudience.EVERYONE;
        };
        return List.of(AnnouncementAudience.EVERYONE, ownRoleAudience);
    }

    private Set<Long> visibleClassRoomIds() {
        if (currentUserProvider.isTeacher()) {
            return classRoomRepository.findByHomeroomTeacher_Id(currentUserProvider.getOwnTeacherId()).stream()
                    .map(ClassRoom::getId)
                    .collect(Collectors.toSet());
        }
        if (currentUserProvider.isStudent()) {
            Student student = studentRepository.findById(currentUserProvider.getOwnStudentId())
                    .orElseThrow(() -> new StudentNotFoundException(currentUserProvider.getOwnStudentId()));
            return student.getClassRoom() != null ? Set.of(student.getClassRoom().getId()) : Set.of();
        }
        if (currentUserProvider.isParent()) {
            return studentRepository.findAllById(currentUserProvider.getOwnStudentIds()).stream()
                    .filter(child -> child.getClassRoom() != null)
                    .map(child -> child.getClassRoom().getId())
                    .collect(Collectors.toSet());
        }
        return Set.of();
    }

    private boolean isAdmin() {
        return currentUserProvider.getPrincipal().getRole() == Role.ADMIN;
    }

    private void applyRequest(Announcement announcement, AnnouncementRequest request, ClassRoom classRoom) {
        announcement.setTitle(request.getTitle());
        announcement.setBody(request.getBody());
        announcement.setAudience(request.getAudience());
        announcement.setClassRoom(classRoom);
        announcement.setPinned(request.isPinned());
    }

    private Announcement findAnnouncement(Long id) {
        return announcementRepository.findById(id)
                .orElseThrow(() -> new AnnouncementNotFoundException(id));
    }

    private AnnouncementResponse toResponse(Announcement announcement) {
        AnnouncementResponse response = new AnnouncementResponse();
        response.setId(announcement.getId());
        response.setTitle(announcement.getTitle());
        response.setBody(announcement.getBody());
        response.setAudience(announcement.getAudience());

        ClassRoom classRoom = announcement.getClassRoom();
        if (classRoom != null) {
            response.setClassRoom(new ClassRoomSummary(classRoom.getId(), classRoom.getName()));
        }

        response.setAuthorRole(announcement.getAuthorRole());
        response.setPinned(announcement.isPinned());
        response.setCreatedAt(announcement.getCreatedAt());
        response.setUpdatedAt(announcement.getUpdatedAt());
        return response;
    }
}
