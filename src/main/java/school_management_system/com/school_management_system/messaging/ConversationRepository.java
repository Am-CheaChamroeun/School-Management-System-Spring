package school_management_system.com.school_management_system.messaging;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @EntityGraph loads student, guardian and teacher in the same SQL query as
 * the conversations themselves. Without it, a page of 10 conversations would
 * run 1 query for the page plus up to 30 more (one per related row) - the
 * classic "N+1 query" problem.
 */
public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    @EntityGraph(attributePaths = {"student", "guardian", "teacher"})
    Page<Conversation> findByGuardian_IdAndStudent_IdIn(Long guardianId, Collection<Long> studentIds, Pageable pageable);

    @EntityGraph(attributePaths = {"student", "guardian", "teacher"})
    Page<Conversation> findByTeacher_IdAndStudent_IdIn(Long teacherId, Collection<Long> studentIds, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"student", "guardian", "teacher"})
    Page<Conversation> findAll(Pageable pageable);
}
