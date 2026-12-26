package com.read.api.infrastructure.config.security;

import com.read.api.domain.security.CurrentUserProvider;
import com.read.api.domain.security.Role;
import com.read.api.infrastructure.config.security.classes.UserPrincipal;
import org.springframework.stereotype.Component;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;

@Component
public class SpringCurrentUserProvider implements CurrentUserProvider {

    @Override
    public Long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal
                ? principal.getId()
                : null;
    }

    @Override
    public boolean hasAnyRole(Role... roles) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(granted -> Arrays.stream(roles).anyMatch(role -> ("ROLE_" + role).equals(granted.getAuthority())));
    }
}
