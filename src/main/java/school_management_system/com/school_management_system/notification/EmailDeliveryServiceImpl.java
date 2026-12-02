package school_management_system.com.school_management_system.notification;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;

@Service
public class EmailDeliveryServiceImpl implements EmailDeliveryService {

    private final OutboxEmailRepository repository;
    private final Clock clock;

    public EmailDeliveryServiceImpl(OutboxEmailRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailDeliveryResponse> search(OutboxStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<OutboxEmail> found = status == null
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        return PageResponse.from(found.map(EmailDeliveryResponse::from));
    }

    @Override
    @Transactional
    public EmailDeliveryResponse retry(Long id) {
        OutboxEmail email = repository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Email " + id + " was not found"));
        if (email.getStatus() != OutboxStatus.FAILED) {
            throw ApiException.conflict("Only a failed email can be retried");
        }
        email.setStatus(OutboxStatus.PENDING);
        email.setAttempts(0);
        email.setNextAttemptAt(LocalDateTime.now(clock));
        return EmailDeliveryResponse.from(email);
    }
}
