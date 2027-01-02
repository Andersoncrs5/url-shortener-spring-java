package com.write.api.shared.validation.url;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = PublicHttpUrlValidator.class)
@Target({
        ElementType.FIELD,
        ElementType.PARAMETER
})
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicHttpUrl {

    String message() default "Url must be http or https and can not point to an internal address";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
