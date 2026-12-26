package com.write.api.ports.out.security;

import com.write.api.core.domain.security.Role;

public interface CurrentUserProvider {
    Long id();
    boolean hasAnyRole(Role... roles);
}
