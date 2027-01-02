package com.write.api.application.dto.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.write.api.core.domain.model.UserModel;

import java.util.List;

public record AuthTokenResponseDTO(
        String token,
        String refreshToken,
        @JsonIgnoreProperties({"passwordHash", "refreshToken"})
        UserModel user,
        List<String> roles
) {
}
