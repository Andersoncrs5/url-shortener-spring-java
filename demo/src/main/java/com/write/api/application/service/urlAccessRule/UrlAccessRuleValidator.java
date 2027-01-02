package com.write.api.application.service.urlAccessRule;

import com.google.common.net.InetAddresses;
import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

final class UrlAccessRuleValidator {

    // Limit of BCrypt
    private static final int MAX_PASSWORD_BYTES = 72;

    private UrlAccessRuleValidator() {}

    /**
     * @return the error, or empty when the rule is valid
     */
    static Optional<String> validate(
            UrlAccessRuleTypeEnum type,
            String ruleValue,
            LocalDateTime expiresAt
    ) {
        if (type == null) return Optional.empty();

        return switch (type) {
            case MAX_CLICKS, RATE_LIMIT -> validateNumber(type, ruleValue);

            case EXPIRES_AT -> {
                if (expiresAt == null) yield Optional.of("EXPIRES_AT requires an expiration date");

                yield expiresAt.isBefore(LocalDateTime.now())
                        ? Optional.of("EXPIRES_AT must be a future date")
                        : Optional.empty();
            }

            case COUNTRY_ALLOW, COUNTRY_BLOCK -> ruleValue != null && ruleValue.matches("^[A-Z]{2}$")
                    ? Optional.empty()
                    : Optional.of("Country code must be a valid ISO-3166 alpha-2 code (e.g. BR, US, FR)");

            case IP_ALLOW, IP_BLOCK -> ruleValue != null && InetAddresses.isInetAddress(ruleValue)
                    ? Optional.empty()
                    : Optional.of("Invalid IP address");

            case USER_AGENT_BLOCK -> ruleValue == null || ruleValue.isBlank()
                    ? Optional.of("User agent cannot be empty")
                    : Optional.empty();

            case PASSWORD -> {
                if (ruleValue == null || ruleValue.isBlank()) yield Optional.of("Password cannot be empty");

                yield ruleValue.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES
                        ? Optional.of("Password must not exceed 72 bytes")
                        : Optional.empty();
            }

            default -> Optional.empty();
        };
    }

    private static Optional<String> validateNumber(UrlAccessRuleTypeEnum type, String ruleValue) {
        try {
            return Long.parseLong(ruleValue) <= 0
                    ? Optional.of(type + " must be greater than zero")
                    : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.of(type + " must be a valid number");
        }
    }
}
