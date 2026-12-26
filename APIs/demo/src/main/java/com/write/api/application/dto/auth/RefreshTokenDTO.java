package com.write.api.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenDTO(
        @NotBlank(message = "Refresh token is required")
        @Size(max = 4096, message = "Refresh token must not exceed 4096 characters")
        String refreshToken
) {
}
