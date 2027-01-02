package com.write.api.shared.validation.url;

import com.write.api.shared.utils.PublicUrlUtils;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PublicHttpUrlValidator implements ConstraintValidator<PublicHttpUrl, String> {

    @Override
    public boolean isValid(
            String value,
            ConstraintValidatorContext context
    ) {
        // Required fields already have @NotBlank
        if (value == null || value.isBlank()) return true;

        return PublicUrlUtils.isPublicHttpUrl(value);
    }
}
