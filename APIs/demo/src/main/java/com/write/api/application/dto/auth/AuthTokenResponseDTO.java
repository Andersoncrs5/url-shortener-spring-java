package com.write.api.application.dto.auth;

import com.write.api.application.dto.user.UserResponseDTO;

import java.util.List;

public record AuthTokenResponseDTO(
        String token,
        String refreshToken,
        UserResponseDTO user,
        List<String> roles
) {
}
