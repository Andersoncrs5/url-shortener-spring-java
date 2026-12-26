package com.read.api.domain.redirect;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import java.util.OptionalLong;

import static com.read.api.domain.enums.UrlAccessRuleTypeEnum.*;

/** Decide se o visitante pode seguir. O limite de cliques fica de fora: só a gravação atômica do clique o garante. */
@RequiredArgsConstructor
public class UrlAccessPolicy {

    private final PasswordMatcher passwords;
    private final VisitCounter visits;

    public Optional<AccessDenial> evaluate(RedirectSnapshot snapshot, Visitor visitor, LocalDateTime now) {
        UrlModel url = snapshot.url();

        if (url.getStatus() != UrlStatusEnum.ACTIVE) return denied(null, "Url is not active", 410);
        if (isPast(url.getExpiresAt(), now)) return denied(EXPIRES_AT, "Link expired", 410);

        Optional<AccessDenial> byType = byAccessType(url, visitor);
        if (byType.isPresent()) return byType;

        List<UrlAccessRuleModel> rules = snapshot.accessRules().stream().filter(rule -> rule.isInForce(now)).toList();
        for (UrlAccessRuleModel rule : rules) {
            Optional<AccessDenial> denial = byRule(rule, rules, visitor, now);
            if (denial.isPresent()) return denial;
        }
        return byRate(url, rules, visitor);
    }

    private Optional<AccessDenial> byAccessType(UrlModel url, Visitor visitor) {
        return switch (url.getAccessType()) {
            case PRIVATE -> {
                if (!visitor.authenticated()) yield denied(REQUIRE_AUTH, "Authentication required", 401);
                yield visitor.admin() || visitor.userId().equals(url.getUserId())
                        ? Optional.empty()
                        : denied(REQUIRE_AUTH, "Private link", 403);
            }
            case PASSWORD_PROTECTED -> byPassword(url.getPasswordHash(), visitor);
            case PUBLIC -> url.getPasswordHash() == null ? Optional.empty() : byPassword(url.getPasswordHash(), visitor);
        };
    }

    private Optional<AccessDenial> byRule(UrlAccessRuleModel rule, List<UrlAccessRuleModel> rules, Visitor visitor, LocalDateTime now) {
        String value = rule.getRuleValue();
        return switch (rule.getType()) {
            case EXPIRES_AT -> isPast(rule.deadline(), now) ? denied(EXPIRES_AT, "Link expired", 410) : Optional.empty();
            case PASSWORD -> byPassword(value, visitor);
            case REQUIRE_AUTH -> visitor.authenticated() ? Optional.empty() : denied(REQUIRE_AUTH, "Authentication required", 401);
            case IP_BLOCK -> value.equalsIgnoreCase(visitor.ip()) ? denied(IP_BLOCK, "This IP is blocked", 403) : Optional.empty();
            case IP_ALLOW -> allowed(IP_ALLOW, rules, visitor.ip()) ? Optional.empty() : denied(IP_ALLOW, "IP not allowed", 403);
            case COUNTRY_BLOCK -> value.equalsIgnoreCase(visitor.countryCode()) ? denied(COUNTRY_BLOCK, "This country is blocked", 403) : Optional.empty();
            case COUNTRY_ALLOW -> allowed(COUNTRY_ALLOW, rules, visitor.countryCode()) ? Optional.empty() : denied(COUNTRY_ALLOW, "Country not allowed", 403);
            case USER_AGENT_BLOCK -> visitor.usesAgent(value) ? denied(USER_AGENT_BLOCK, "Browser blocked", 403) : Optional.empty();
            case RATE_LIMIT, MAX_CLICKS -> Optional.empty();
        };
    }

    /** Várias regras de permissão somam: basta uma casar. */
    private boolean allowed(UrlAccessRuleTypeEnum type, List<UrlAccessRuleModel> rules, String value) {
        return rules.stream().anyMatch(rule -> rule.getType() == type && rule.getRuleValue().equalsIgnoreCase(value));
    }

    private Optional<AccessDenial> byPassword(String hash, Visitor visitor) {
        if (visitor.password() == null || visitor.password().isBlank()) return denied(PASSWORD, "Password required", 401);
        return hash != null && passwords.matches(visitor.password(), hash) ? Optional.empty() : denied(PASSWORD, "Wrong password", 401);
    }

    /** Por último, para que visita já recusada não gaste o limite. */
    private Optional<AccessDenial> byRate(UrlModel url, List<UrlAccessRuleModel> rules, Visitor visitor) {
        OptionalLong limit = rules.stream()
                .filter(rule -> rule.getType() == RATE_LIMIT)
                .mapToLong(rule -> Long.parseLong(rule.getRuleValue()))
                .min();
        if (limit.isEmpty()) return Optional.empty();
        return visits.hit(url.getId(), visitor.ip()) > limit.getAsLong()
                ? denied(RATE_LIMIT, "Too many requests", 429)
                : Optional.empty();
    }

    private static boolean isPast(LocalDateTime deadline, LocalDateTime now) {
        return deadline != null && !now.isBefore(deadline);
    }

    private static Optional<AccessDenial> denied(UrlAccessRuleTypeEnum rule, String message, int status) {
        return Optional.of(new AccessDenial(rule, message, status));
    }
}
