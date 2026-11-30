package school_management_system.com.school_management_system.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The password hash (bcrypt) accepts at most 72 bytes. Bytes, not characters:
 * a Khmer letter takes three.
 */
@Target({ FIELD, PARAMETER, RECORD_COMPONENT })
@Retention(RUNTIME)
@Constraint(validatedBy = FitsPasswordHashValidator.class)
public @interface FitsPasswordHash {

    String message() default "is too long: use at most 72 bytes (72 English characters)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
