package school_management_system.com.school_management_system.common.config;

import java.util.List;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI schoolManagementSystemOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("School Management System API")
                        .description("""
                                Backend for running a school: people and classes, terms and enrollment, \
                                timetables, attendance and grades, assignments, fees and payments, \
                                requests, messaging, reports and year-end rollover.

                                Sign in with POST /api/auth/login, then use Authorize with the access token. \
                                Lists are paged with page (from 1) and size (1 to 100). Errors share one \
                                shape and carry the requestId returned in the X-Request-Id header.""")
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .name(BEARER_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    /** Groups Swagger UI by subject ("Class Room") instead of by Java class name. */
    @Bean
    public OperationCustomizer readableTags() {
        return (operation, handlerMethod) -> {
            operation.setTags(List.of(tagFor(handlerMethod.getBeanType())));
            return operation;
        };
    }

    static String tagFor(Class<?> controller) {
        return controller.getSimpleName()
                .replaceFirst("Controller$", "")
                .replaceAll("(?<=[a-z])(?=[A-Z])", " ");
    }
}
