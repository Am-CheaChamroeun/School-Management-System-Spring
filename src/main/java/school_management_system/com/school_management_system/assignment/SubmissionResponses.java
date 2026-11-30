package school_management_system.com.school_management_system.assignment;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;

@Component
public class SubmissionResponses {

    SubmissionResponse of(Submission submission) {
        SubmissionResponse response = new SubmissionResponse();
        response.setId(submission.getId());
        response.setAssignmentId(submission.getAssignment().getId());

        Student student = submission.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        response.setContent(submission.getContent());
        response.setSubmittedAt(submission.getSubmittedAt());
        response.setStatus(submission.getStatus());
        response.setReviewState(submission.getReviewState());
        response.setAttempt(submission.getAttempt());
        response.setScore(submission.getScore());
        response.setFeedback(submission.getFeedback());
        response.setReviewedAt(submission.getReviewedAt());
        response.setResubmitBy(submission.getResubmitBy());
        return response;
    }
}
