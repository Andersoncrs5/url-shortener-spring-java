package com.write.api.application.dto.url;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import com.write.api.shared.validation.url.PublicHttpUrl;
import com.write.api.core.domain.enums.UrlAccessTypeEnum;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateUrlDTO(
        @NotBlank(message = "Original URL is required")
        @Size(
                max = 2048,
                message = "Original URL must not exceed 2048 characters"
        )
        @PublicHttpUrl
        String originalUrl,

        @Size(
                max = 255,
                message = "Title must not exceed 255 characters"
        )
        String title,

        @Size(
                max = 500,
                message = "Description must not exceed 500 characters"
        )
        String description,

        @Size(
                max = 500,
                message = "Favicon URL must not exceed 500 characters"
        )
        @PublicHttpUrl
        String faviconUrl,

        @Size(
                max = 120,
                message = "Domain must not exceed 120 characters"
        )
        String domain,

        @NotNull(message = "Access type is required")
        UrlAccessTypeEnum accessType,

        @Size(
                min = 4,
                max = 72,
                message = "Password must be between 4 and 72 characters"
        )
        String password,

        @Future(
                message = "Expiration date must be in the future"
        )
        LocalDateTime expiresAt,

        @Size(
                min = 4,
                max = 20,
                message = "Custom alias must be between 4 and 20 characters"
        )
        @Pattern(
                regexp = "^[A-Za-z0-9_-]*$",
                message = "Custom alias only accepts letters, numbers, hyphen and underscore"
        )
        @Schema(
                description = "Short code chosen by the user. When absent, it is generated.",
                example = "my-promo"
        )
        String customAlias
) {
}
