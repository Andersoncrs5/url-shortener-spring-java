package com.read.api.infrastructure.config.security;

import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.infrastructure.config.security.classes.UserPrincipal;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A user only reads its own data, admins read everything.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AccessGuard {

    private static final Set<String> ADMIN_ROLES = Set.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN");

    UrlRepository urlRepository;

    public Optional<Long> currentUserId() {
        return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Authentication::getPrincipal)
                .filter(UserPrincipal.class::isInstance)
                .map(UserPrincipal.class::cast)
                .map(UserPrincipal::getId);
    }

    public boolean isAdmin() {
        return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .stream()
                .flatMap(authentication -> authentication.getAuthorities().stream())
                .map(GrantedAuthority::getAuthority)
                .anyMatch(ADMIN_ROLES::contains);
    }

    public Long requireUserId() {
        return currentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    public boolean canRead(Long ownerId) {
        return isAdmin() || requireUserId().equals(ownerId);
    }

    public boolean canReadUrl(Long urlId) {
        return isAdmin() || urlRepository.findById(urlId)
                .map(UrlModel::getUserId)
                .filter(requireUserId()::equals)
                .isPresent();
    }

    /**
     * @return ids of the urls that the user can see, null when there is no restriction
     */
    public List<Long> readableUrlIds() {
        return isAdmin() ? null : urlRepository.findIdsByUserId(requireUserId());
    }
}
