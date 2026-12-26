package com.notify.notify.domain.model;

import java.time.LocalDateTime;
import java.util.Set;

public record User(Long id, String name, String email, boolean active, boolean emailVerified, LocalDateTime blockedAt, Set<String> roles) {
}
