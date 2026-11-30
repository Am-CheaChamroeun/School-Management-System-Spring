package school_management_system.com.school_management_system.transcript;

public interface TranscriptService {

    /** For administrators, the student, their parents and their homeroom teacher. */
    TranscriptResponse getTranscript(Long studentId);

    TranscriptResponse getMyTranscript();

    byte[] getTranscriptPdf(Long studentId);

    byte[] getMyTranscriptPdf();
}
