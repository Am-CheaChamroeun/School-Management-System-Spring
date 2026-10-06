package school_management_system.com.school_management_system.classroom;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface ClassRoomService {

    ClassRoomResponse create(ClassRoomRequest request);

    ClassRoomResponse getById(Long id);

    PageResponse<ClassRoomResponse> getAll(int page, int size);

    ClassRoomResponse update(Long id, ClassRoomRequest request);

    void delete(Long id);
}
