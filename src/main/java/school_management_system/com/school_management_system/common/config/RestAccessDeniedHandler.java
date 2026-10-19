package school_management_system.com.school_management_system.common.config;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Spring's default AccessDeniedHandlerImpl calls response.sendError(403),
 * which makes the servlet container forward internally to /error - and that
 * forwarded request re-enters this same security chain with no
 * Authorization header context (JwtAuthenticationFilter correctly skips
 * error-dispatch requests), so it looks anonymous and gets rejected by
 * anyRequest().authenticated() - silently turning the real 403 into a 401
 * from RestAuthenticationEntryPoint. Writing the response directly here
 * (no sendError) avoids that forward entirely.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/json");
        response.getWriter().write("""
                {"status":403,"error":"Forbidden","message":"You do not have permission to access this resource"}""");
    }
}
