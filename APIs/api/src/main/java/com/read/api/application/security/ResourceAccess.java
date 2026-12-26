package com.read.api.application.security;

import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.repository.UrlTagRepository;
import com.read.api.domain.security.CurrentUserProvider;
import com.read.api.domain.security.Role;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/**
 * Administrador lê tudo; os demais, só o que é deles. Recurso que não existe passa, para o caso de uso responder 404.
 * Nome curto do bean porque ele é usado nas expressões de @PreAuthorize.
 */
@Service("access")
@RequiredArgsConstructor
public class ResourceAccess {

    private final CurrentUserProvider currentUser;
    private final UrlRepository urls;
    private final UrlTagRepository tags;
    private final UrlAccessRuleRepository accessRules;
    private final UrlRedirectRuleRepository redirectRules;

    public boolean isAdmin() {
        return currentUser.hasAnyRole(Role.ADMIN, Role.SUPER_ADMIN);
    }

    /** Dono a que as listagens ficam presas; nulo para administrador. */
    public Long ownerScope() {
        if (isAdmin()) return null;
        return Objects.requireNonNull(currentUser.id(), "Listing requires an authenticated user");
    }

    public boolean user(Long userId) {
        return isAdmin() || userId.equals(currentUser.id());
    }

    public boolean url(Long urlId) {
        return isAdmin() || urls.findById(urlId).map(url -> owns(url.getUserId())).orElse(true);
    }

    public boolean tag(Long tagId) {
        return isAdmin() || tags.findById(tagId).map(tag -> owns(tag.getUserId())).orElse(true);
    }

    public boolean accessRule(Long ruleId) {
        return isAdmin() || accessRules.findUrlIdById(ruleId).map(this::url).orElse(true);
    }

    public boolean redirectRule(Long ruleId) {
        return isAdmin() || redirectRules.findUrlIdById(ruleId).map(this::url).orElse(true);
    }

    private boolean owns(Long ownerId) {
        return ownerId != null && ownerId.equals(currentUser.id());
    }
}
