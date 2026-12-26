package com.read.api.domain.redirect;

import com.read.api.domain.enums.MatchTypeEnum;
import com.read.api.domain.model.UrlRedirectRuleModel;
import java.time.LocalDateTime;
import java.util.Comparator;

/** Escolhe o destino: a regra que casa com o visitante e tem a maior prioridade, ou a URL original. */
public class RedirectRuleSelector {

    public String select(RedirectSnapshot snapshot, Visitor visitor, LocalDateTime now) {
        return snapshot.redirectRules().stream()
                .filter(rule -> rule.isActive() && rule.isWithinPeriod(now) && matches(rule, visitor))
                .max(Comparator.comparingInt(rule -> rule.getPriority() == null ? 0 : rule.getPriority()))
                .map(UrlRedirectRuleModel::getRedirectUrl)
                .orElseGet(() -> snapshot.url().getOriginalUrl());
    }

    private boolean matches(UrlRedirectRuleModel rule, Visitor visitor) {
        boolean allMatch = matches(rule.getCountryCode(), visitor.countryCode())
                && matches(rule.getRegion(), visitor.region())
                && matches(rule.getContinent(), visitor.continent())
                && matches(rule.getOs(), visitor.os())
                && matches(rule.getBrowser(), visitor.browser());
        return (rule.getMatchType() == MatchTypeEnum.NOT) != allMatch;
    }

    private static boolean matches(String expected, String actual) {
        return expected == null || expected.isBlank() || expected.equalsIgnoreCase(actual);
    }

    private static boolean matches(Enum<?> expected, Enum<?> actual) {
        return expected == null || expected == actual;
    }
}
