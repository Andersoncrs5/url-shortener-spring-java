package com.read.api.domain.model;

import java.util.List;

/**
 * Everything that is needed to decide a redirect. The rules are always evaluated, only the lookup is cached.
 */
public record UrlResolutionModel(
        UrlModel url,
        List<UrlAccessRuleModel> accessRules,
        List<UrlRedirectRuleModel> redirectRules
) {
}
