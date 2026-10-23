package school_management_system.com.school_management_system.report;

import java.util.List;

import lombok.Data;

@Data
public class ClassPerformanceResponse {
    private Long classRoomId;
    private String classRoomName;
    private List<SubjectAverageScore> subjectAverages;
}
