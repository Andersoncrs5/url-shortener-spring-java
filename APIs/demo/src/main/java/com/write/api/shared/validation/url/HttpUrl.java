package com.write.api.shared.validation.url;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Só http/https com host. Barra javascript:, data:, file: e usuário embutido no endereço. */
@Documented
@Constraint(validatedBy = HttpUrlValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface HttpUrl {
    String message() default "URL must be a valid http or https address";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
