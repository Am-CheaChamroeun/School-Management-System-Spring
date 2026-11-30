package school_management_system.com.school_management_system.common.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Properties;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.method.HandlerMethod;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;

import school_management_system.com.school_management_system.common.exception.ErrorResponse;

/**
 * Adds to every operation what is the same everywhere, so it is not repeated on
 * hundreds of controller methods: who may call it, how errors look, how lists are
 * paged and that downloads are files.
 */
@Configuration
public class ApiDocumentation {

    private static final String ERROR_SCHEMA = "#/components/schemas/ErrorResponse";

    /** Generated from the security annotations by scripts/api_permissions.py. */
    private final Properties permissions = load("api-permissions.properties");

    @Bean
    public OpenApiCustomizer errorSchema() {
        return openApi -> ModelConverters.getInstance().readAll(ErrorResponse.class)
                .forEach(openApi.getComponents()::addSchemas);
    }

    @Bean
    public OperationCustomizer commonOperationDetails() {
        return (operation, handler) -> {
            String access = permissions.getProperty(
                    handler.getBeanType().getSimpleName() + "." + handler.getMethod().getName());
            boolean open = "Public".equals(access);
            if (access != null) {
                String note = "**Access:** " + access;
                operation.setDescription(operation.getDescription() == null
                        ? note : operation.getDescription() + "\n\n" + note);
            }
            if (open) {
                // An empty list removes the padlock: no token is needed.
                operation.setSecurity(List.of());
            }
            describePaging(operation);
            describeDownload(operation, handler);
            addErrors(operation, open);
            return operation;
        };
    }

    private static void describePaging(Operation operation) {
        if (operation.getParameters() == null) {
            return;
        }
        for (Parameter parameter : operation.getParameters()) {
            if (parameter.getDescription() == null && "page".equals(parameter.getName())) {
                parameter.setDescription("Page number, starting at 1");
            } else if (parameter.getDescription() == null && "size".equals(parameter.getName())) {
                parameter.setDescription("Rows per page, 1 to 100");
            }
        }
    }

    private static void describeDownload(Operation operation, HandlerMethod handler) {
        ResolvableType type = ResolvableType.forMethodReturnType(handler.getMethod());
        if (type.getGeneric(0).resolve() != byte[].class) {
            return;
        }
        ApiResponse ok = operation.getResponses().get("200");
        if (ok == null || ok.getContent() == null) {
            return;
        }
        // Where the controller names the type (PDF, CSV) it is kept.
        List<String> named = ok.getContent().keySet().stream().filter(key -> !"*/*".equals(key)).toList();
        Content content = new Content();
        (named.isEmpty() ? List.of("application/octet-stream") : named).forEach(key -> content.addMediaType(
                key, new MediaType().schema(new Schema<String>().type("string").format("binary"))));
        ok.setDescription("The file, sent as a download");
        ok.setContent(content);
    }

    private static void addErrors(Operation operation, boolean open) {
        ApiResponses responses = operation.getResponses();
        boolean takesInput = operation.getRequestBody() != null
                || operation.getParameters() != null && !operation.getParameters().isEmpty();
        boolean hasPathValue = operation.getParameters() != null
                && operation.getParameters().stream().anyMatch(parameter -> "path".equals(parameter.getIn()));
        if (takesInput) {
            add(responses, "400", "The request is invalid; validation errors name each field");
        }
        if (!open) {
            add(responses, "401", "Missing, expired or revoked token");
            add(responses, "403", "Signed in, but not allowed to do this or to see this record");
        } else {
            add(responses, "401", "The credentials or token are not accepted");
            add(responses, "429", "Too many attempts; wait for the time in Retry-After");
        }
        if (hasPathValue) {
            add(responses, "404", "No such record");
        }
        if (operation.getRequestBody() != null || hasPathValue) {
            add(responses, "409", "The change conflicts with a rule or with the record's current state");
        }
    }

    private static void add(ApiResponses responses, String status, String description) {
        responses.computeIfAbsent(status, key -> new ApiResponse().description(description)
                .content(new Content().addMediaType("application/json",
                        new MediaType().schema(new Schema<>().$ref(ERROR_SCHEMA)))));
    }

    private static Properties load(String name) {
        Properties properties = new Properties();
        try (InputStream in = new ClassPathResource(name).getInputStream()) {
            properties.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(name + " is missing", e);
        }
        return properties;
    }
}
