package school_management_system.com.school_management_system.audit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;

@Service
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditEntryRepository repository;

    public AuditLogServiceImpl(AuditEntryRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditEntryResponse> search(Long actorUserId, String method, String route,
            LocalDate from, LocalDate to, int page, int size) {
        Specification<AuditEntry> filter = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (actorUserId != null) {
                predicates.add(builder.equal(root.get("actorUserId"), actorUserId));
            }
            if (method != null && !method.isBlank()) {
                predicates.add(builder.equal(root.get("method"), method.trim().toUpperCase(Locale.ROOT)));
            }
            if (route != null && !route.isBlank()) {
                predicates.add(builder.equal(root.get("route"), route.trim()));
            }
            if (from != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("occurredAt"), from.atStartOfDay()));
            }
            if (to != null) {
                predicates.add(builder.lessThan(root.get("occurredAt"), to.plusDays(1).atStartOfDay()));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.from(repository
                .findAll(filter, Paging.of(page, size, Sort.by(Sort.Order.desc("id"))))
                .map(AuditEntryResponse::from));
    }
}
