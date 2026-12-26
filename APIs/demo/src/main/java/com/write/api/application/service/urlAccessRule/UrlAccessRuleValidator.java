package com.write.api.application.service.urlAccessRule;

import com.google.common.net.InetAddresses;
import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;

import java.time.LocalDateTime;
import java.util.Optional;

/** Confere se o valor serve para o tipo da regra. Vale na criação e na edição. */
final class UrlAccessRuleValidator {

    /** O BCrypt não aceita mais do que isso. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private UrlAccessRuleValidator() {}

    /** @return o problema encontrado, ou vazio */
    static Optional<String> validate(UrlAccessRuleTypeEnum type, String value, LocalDateTime expiresAt) {
        if (type != UrlAccessRuleTypeEnum.EXPIRES_AT && (value == null || value.isBlank())) {
            return Optional.of(type == UrlAccessRuleTypeEnum.USER_AGENT_BLOCK ? "User agent cannot be empty" : "Rule value is required");
        }
        return switch (type) {
            case MAX_CLICKS, RATE_LIMIT -> positiveNumber(type, value);
            case EXPIRES_AT -> futureDate(expiresAt);
            case COUNTRY_ALLOW, COUNTRY_BLOCK -> check(value.matches("^[A-Z]{2}$"),
                    "Country code must be a valid ISO-3166 alpha-2 code (e.g. BR, US, FR)");
            case IP_ALLOW, IP_BLOCK -> check(InetAddresses.isInetAddress(value), "Invalid IP address");
            case PASSWORD -> check(value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES,
                    "Password must not exceed 72 bytes");
            case USER_AGENT_BLOCK, REQUIRE_AUTH -> Optional.empty();
        };
    }

    private static Optional<String> positiveNumber(UrlAccessRuleTypeEnum type, String value) {
        try {
            return check(Long.parseLong(value) > 0, type + " must be greater than zero");
        } catch (NumberFormatException e) {
            return Optional.of(type + " must be a valid number");
        }
    }

    private static Optional<String> futureDate(LocalDateTime expiresAt) {
        if (expiresAt == null) return Optional.of("EXPIRES_AT requires an expiration date");
        return check(!expiresAt.isBefore(LocalDateTime.now()), "EXPIRES_AT must be a future date");
    }

    private static Optional<String> check(boolean valid, String problem) {
        return valid ? Optional.empty() : Optional.of(problem);
    }
}
