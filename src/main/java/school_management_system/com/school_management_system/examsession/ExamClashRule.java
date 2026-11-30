package school_management_system.com.school_management_system.examsession;

/** What else could occupy the invigilator or the room of a sitting. */
public interface ExamClashRule {

    void assertFree(ExamSession proposed);
}
