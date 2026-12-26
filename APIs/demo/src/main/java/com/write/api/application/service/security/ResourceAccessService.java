package com.write.api.application.service.security;

import com.write.api.core.domain.model.*;
import com.write.api.core.domain.security.Role;
import com.write.api.ports.in.security.ResourceAccessUseCase;
import com.write.api.ports.out.repository.*;
import com.write.api.ports.out.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Nome curto do bean porque ele é usado nas expressões de @PreAuthorize. */
@Service("access")
@RequiredArgsConstructor
public class ResourceAccessService implements ResourceAccessUseCase {

    private final CurrentUserProvider currentUser;
    private final IUrlRepository urls;
    private final IUrlTagRepository tags;
    private final IUrlTagLinkRepository tagLinks;
    private final IUrlAccessRuleRepository accessRules;
    private final IUrlRedirectRuleRepository redirectRules;

    @Override
    public boolean url(Long urlId) {
        return isAdmin() || ownedOrMissing(urls.findById(urlId).map(UrlModel::getUserId));
    }

    @Override
    public boolean tag(Long tagId) {
        return tagId == null || isAdmin() || ownedOrMissing(tags.findById(tagId).map(UrlTagModel::getUserId));
    }

    @Override
    public boolean tagLink(Long linkId) {
        return isAdmin() || tagLinks.findById(linkId).map(link -> url(link.getUrlId())).orElse(true);
    }

    @Override
    public boolean accessRule(Long ruleId) {
        return isAdmin() || accessRules.findById(ruleId).map(rule -> url(rule.getUrlId())).orElse(true);
    }

    @Override
    public boolean redirectRule(Long ruleId) {
        return isAdmin() || redirectRules.findById(ruleId).map(rule -> url(rule.getUrlId())).orElse(true);
    }

    private boolean isAdmin() {
        return currentUser.hasAnyRole(Role.ADMIN, Role.SUPER_ADMIN);
    }

    private boolean ownedOrMissing(Optional<Long> ownerId) {
        return ownerId.map(owner -> owner.equals(currentUser.id())).orElse(true);
    }
}
