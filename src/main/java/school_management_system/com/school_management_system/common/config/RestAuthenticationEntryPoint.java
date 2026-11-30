package school_management_system.com.school_management_system.common.config;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Spring Security's default behavior for an unauthenticated request is to
 * write an empty 401 with no body. This swaps that for a JSON body shaped
 * like the ErrorResponse every other error on this API uses - written by
 * hand (no ObjectMapper) since this app currently has both Jackson 2
 * (jjwt-jackson, runtime-only) and Jackson 3 (Spring Boot 4 default) on the
 * classpath and only Jackson 3 is safely available at compile time.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json");
        response.getWriter().write("""
                {"status":401,"error":"Unauthorized","message":"A valid access token is required"}""");
    }
}
