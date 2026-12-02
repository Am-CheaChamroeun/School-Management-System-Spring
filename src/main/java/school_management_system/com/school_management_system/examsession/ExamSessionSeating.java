package school_management_system.com.school_management_system.examsession;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.room.RoomSeatingRule;

@Component
class ExamSessionSeating implements RoomSeatingRule {

    private final ExamSessionRepository examSessionRepository;

    ExamSessionSeating(ExamSessionRepository examSessionRepository) {
        this.examSessionRepository = examSessionRepository;
    }

    @Override
    public long seatsNeeded(Long roomId) {
        return examSessionRepository.largestUpcomingSitting(roomId);
    }
}
