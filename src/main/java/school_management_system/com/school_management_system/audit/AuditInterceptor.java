package school_management_system.com.school_management_system.audit;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import school_management_system.com.school_management_system.common.logging.RequestIdFilter;
import school_management_system.com.school_management_system.user.UserPrincipal;

/**
 * Records who asked for every change and every bulk download, what they asked and
 * how it ended. Request bodies and query strings are never recorded, so passwords
 * and personal details stay out.
 */
@Component
public class AuditInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuditInterceptor.class);
    private static final Set<String> CHANGES = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AuditEntryRepository repository;
    private final Clock clock;

    public AuditInterceptor(AuditEntryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
            Exception exception) {
        if (!(handler instanceof HandlerMethod) || !isRecorded(request)) {
            return;
        }
        try {
            repository.save(entry(request, response));
        } catch (RuntimeException e) {
            // The change has already happened; losing the note must not turn it into an error.
            log.error("Audit entry for {} {} could not be written: {}", request.getMethod(),
                    request.getRequestURI(), e.getClass().getSimpleName());
        }
    }

    private static boolean isRecorded(HttpServletRequest request) {
        if (CHANGES.contains(request.getMethod())) {
            return true;
        }
        // Downloads of many people's records at once.
        String path = request.getRequestURI();
        return "GET".equals(request.getMethod())
                && (path.contains("/api/exports/") || path.endsWith("/export"));
    }

    private AuditEntry entry(HttpServletRequest request, HttpServletResponse response) {
        AuditEntry entry = new AuditEntry();
        entry.setOccurredAt(LocalDateTime.now(clock));
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            entry.setActorUserId(principal.getId());
            entry.setActorRole(principal.getRole());
        } else if (request.getAttribute(AuditAttributes.ACTOR_USER_ID) instanceof Long userId) {
            entry.setActorUserId(userId);
        }
        entry.setMethod(request.getMethod());
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        entry.setRoute(limit(pattern != null ? pattern.toString() : request.getRequestURI(), 200));
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables
                && !variables.isEmpty()) {
            entry.setPathParameters(limit(new TreeMap<>(variables).toString(), 500));
        }
        entry.setStatus(response.getStatus());
        entry.setClientAddress(limit(request.getRemoteAddr(), 64));
        entry.setRequestId(MDC.get(RequestIdFilter.MDC_KEY));
        return entry;
    }

    private static String limit(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }
}
