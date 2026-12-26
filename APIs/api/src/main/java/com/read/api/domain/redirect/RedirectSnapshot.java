package com.read.api.domain.redirect;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UrlRedirectRuleModel;
import java.time.LocalDateTime;
import java.util.List;

/** Tudo o que é preciso para decidir o destino, sem o que muda a cada visita. */
public record RedirectSnapshot(UrlModel url, List<UrlAccessRuleModel> accessRules, List<UrlRedirectRuleModel> redirectRules) {

    /** Menor limite de cliques em vigor, ou nulo se não houver. */
    public Long maxClicks(LocalDateTime now) {
        return accessRules.stream()
                .filter(rule -> rule.getType() == UrlAccessRuleTypeEnum.MAX_CLICKS && rule.isInForce(now))
                .map(rule -> Long.valueOf(rule.getRuleValue()))
                .min(Long::compare)
                .orElse(null);
    }
}
