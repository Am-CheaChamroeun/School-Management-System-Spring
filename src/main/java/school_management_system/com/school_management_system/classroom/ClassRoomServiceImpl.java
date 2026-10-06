package school_management_system.com.school_management_system.classroom;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;

@Service
public class ClassRoomServiceImpl implements ClassRoomService {

    private final ClassRoomRepository classRoomRepository;

    public ClassRoomServiceImpl(ClassRoomRepository classRoomRepository) {
        this.classRoomRepository = classRoomRepository;
    }

    @Override
    public ClassRoomResponse create(ClassRoomRequest request) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());

        ClassRoom saved = classRoomRepository.save(classRoom);
        return toResponse(saved);
    }

    @Override
    public ClassRoomResponse getById(Long id) {
        ClassRoom classRoom = classRoomRepository.findById(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));
        return toResponse(classRoom);
    }

    @Override
    public PageResponse<ClassRoomResponse> getAll(int page, int size) {
        Page<ClassRoom> classRoomPage = classRoomRepository.findAll(PageRequest.of(page - 1, size));
        Page<ClassRoomResponse> responsePage = classRoomPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public ClassRoomResponse update(Long id, ClassRoomRequest request) {
        ClassRoom classRoom = classRoomRepository.findById(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));

        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());

        ClassRoom saved = classRoomRepository.save(classRoom);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        classRoomRepository.deleteById(id);
    }

    private ClassRoomResponse toResponse(ClassRoom classRoom) {
        ClassRoomResponse response = new ClassRoomResponse();
        response.setId(classRoom.getId());
        response.setName(classRoom.getName());
        response.setGradeLevel(classRoom.getGradeLevel());
        response.setCapacity(classRoom.getCapacity());
        return response;
    }
}
