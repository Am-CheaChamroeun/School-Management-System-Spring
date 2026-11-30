package school_management_system.com.school_management_system.report;

/** One row of a grouped grade query. */
public interface SubjectScoreTotals {

    Long getSubjectId();

    String getSubjectName();

    Double getAverageScore();

    long getGradeCount();
}
