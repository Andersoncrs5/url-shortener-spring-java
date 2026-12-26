package com.write.api.application.dto.user;

import com.write.api.core.domain.model.UserModel;
import java.util.Collection;
import java.time.LocalDateTime;
import java.util.Set;

public record UserResponseDTO(
        Long id,
        String name,
        String email,
        Long version,
        LocalDateTime createdAt,
        Set<String> roles
) {
    public static UserResponseDTO from(UserModel user, Collection<String> roles) {
        return new UserResponseDTO(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getVersion(),
                user.getCreatedAt(),
                Set.copyOf(roles)
        );
    }
}
