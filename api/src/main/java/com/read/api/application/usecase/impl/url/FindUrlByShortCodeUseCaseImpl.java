package com.read.api.application.usecase.impl.url;

import com.read.api.api.dto.url.AccessContextDTO;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.FindUrlByShortCodeUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.FindAllUrlAccessRuleByUrlIdUseCase;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlAccessTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UrlRedirectRuleModel;
import com.read.api.domain.model.UrlResolutionModel;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.domain.service.UrlClickPublisher;
import com.read.api.domain.service.UrlResolutionCacheService;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FindUrlByShortCodeUseCaseImpl implements FindUrlByShortCodeUseCase {

    UrlRepository repository;
    FindAllUrlAccessRuleByUrlIdUseCase findAllUrl;
    UrlRedirectRuleRepository urlRedirectRuleRepository;
    RedisCrudService redis;
    UrlResolutionCacheService cache;
    UrlClickPublisher clickPublisher;
    PasswordEncoder passwordEncoder;

    @Override
    @Retry(name = "read")
    @ObservedMetric("url.find.code")
    public Result<UrlModel> execute(String code, AccessContextDTO dto) {
        UrlResolutionModel resolution = resolve(code).orElse(null);

        if (resolution == null) {
            return Result.failure("Url not found", 404);
        }

        UrlModel url = resolution.url();
        LocalDateTime now = LocalDateTime.now();

        if (url.getStatus() != UrlStatusEnum.ACTIVE) {
            return Result.failure("Url is " + url.getStatus(), 400);
        }

        List<UrlAccessRuleModel> rules = resolution.accessRules()
                .stream()
                .filter(UrlAccessRuleModel::isActive)
                .filter(rule -> isApplicable(rule, now))
                .toList();

        Denial denial = checkUrl(url, dto, now)
                .or(() -> checkAllowLists(rules, dto))
                .or(() -> checkRules(url, rules, dto, now))
                .orElse(null);

        boolean redirectCounted = false;

        // Last check, it only consumes a click when every other rule allowed the access
        if (denial == null) {
            Long maxClicks = rules.stream()
                    .filter(rule -> rule.getType() == UrlAccessRuleTypeEnum.MAX_CLICKS)
                    .map(rule -> Long.parseLong(rule.getRuleValue()))
                    .min(Comparator.naturalOrder())
                    .orElse(null);

            if (maxClicks != null) {
                redirectCounted = repository.registerLimitedRedirect(url.getId(), maxClicks);

                if (!redirectCounted) {
                    denial = new Denial(UrlAccessRuleTypeEnum.MAX_CLICKS, "Maximum clicks reached", 403);
                }
            }
        }

        publishClick(url, dto, denial, redirectCounted);

        if (denial != null) {
            return Result.failure(denial.message(), denial.statusCode());
        }

        return Result.success(chooseDestination(url, resolution.redirectRules(), dto, now), 302);
    }

    private Optional<UrlResolutionModel> resolve(String code) {
        Optional<UrlResolutionModel> cached = cache.find(code);

        if (cached.isPresent()) return cached;

        Optional<UrlResolutionModel> loaded = repository.findByShortCode(code)
                .map(url -> new UrlResolutionModel(
                        url,
                        findAllUrl.execute(url.getId()),
                        urlRedirectRuleRepository.findActiveRulesByUrlId(url.getId())
                ));

        loaded.ifPresent(resolution -> cache.save(code, resolution));

        return loaded;
    }

    /**
     * For every type but EXPIRES_AT, "expiresAt" is the date when the rule stops to be valid.
     */
    private boolean isApplicable(UrlAccessRuleModel rule, LocalDateTime now) {
        return rule.getType() == UrlAccessRuleTypeEnum.EXPIRES_AT
                || rule.getExpiresAt() == null
                || rule.getExpiresAt().isAfter(now);
    }

    private Optional<Denial> checkUrl(UrlModel url, AccessContextDTO dto, LocalDateTime now) {
        if (url.getExpiresAt() != null && !url.getExpiresAt().isAfter(now)) {
            return deny(UrlAccessRuleTypeEnum.EXPIRES_AT, "Link expired", 403);
        }

        if (url.getAccessType() == UrlAccessTypeEnum.PRIVATE && !canOpenPrivate(url, dto)) {
            return dto.userId().isEmpty()
                    ? deny(UrlAccessRuleTypeEnum.REQUIRE_AUTH, "Authentication required", 401)
                    : deny(UrlAccessRuleTypeEnum.REQUIRE_AUTH, "This link is private", 403);
        }

        boolean hasPassword = url.getPasswordHash() != null && !url.getPasswordHash().isBlank();

        if (url.getAccessType() == UrlAccessTypeEnum.PASSWORD_PROTECTED && hasPassword) {
            return checkPassword(url.getPasswordHash(), dto);
        }

        return Optional.empty();
    }

    private boolean canOpenPrivate(UrlModel url, AccessContextDTO dto) {
        return dto.admin().orElse(false)
                || dto.userId().filter(id -> id.equals(url.getUserId())).isPresent();
    }

    /**
     * More than one allow rule means "any of them".
     */
    private Optional<Denial> checkAllowLists(List<UrlAccessRuleModel> rules, AccessContextDTO dto) {
        List<String> countries = valuesOf(rules, UrlAccessRuleTypeEnum.COUNTRY_ALLOW);

        if (!countries.isEmpty()) {
            if (dto.countryCode().isEmpty()) {
                return deny(UrlAccessRuleTypeEnum.COUNTRY_ALLOW, "Country Code is required", 400);
            }

            if (countries.stream().noneMatch(dto.countryCode().get()::equalsIgnoreCase)) {
                return deny(UrlAccessRuleTypeEnum.COUNTRY_ALLOW, "Country not allowed", 403);
            }
        }

        List<String> ips = valuesOf(rules, UrlAccessRuleTypeEnum.IP_ALLOW);

        if (!ips.isEmpty()) {
            if (dto.ip().isEmpty()) {
                return deny(UrlAccessRuleTypeEnum.IP_ALLOW, "Ip is required", 400);
            }

            if (ips.stream().noneMatch(dto.ip().get()::equalsIgnoreCase)) {
                return deny(UrlAccessRuleTypeEnum.IP_ALLOW, "IP not allowed", 403);
            }
        }

        return Optional.empty();
    }

    private List<String> valuesOf(List<UrlAccessRuleModel> rules, UrlAccessRuleTypeEnum type) {
        return rules.stream()
                .filter(rule -> rule.getType() == type)
                .map(UrlAccessRuleModel::getRuleValue)
                .toList();
    }

    private Optional<Denial> checkRules(
            UrlModel url,
            List<UrlAccessRuleModel> rules,
            AccessContextDTO dto,
            LocalDateTime now
    ) {
        for (UrlAccessRuleModel rule : rules) {
            Optional<Denial> denial = checkRule(url, rule, dto, now);

            if (denial.isPresent()) return denial;
        }

        return Optional.empty();
    }

    private Optional<Denial> checkRule(
            UrlModel url,
            UrlAccessRuleModel rule,
            AccessContextDTO dto,
            LocalDateTime now
    ) {
        UrlAccessRuleTypeEnum type = rule.getType();
        String value = rule.getRuleValue();

        return switch (type) {
            case EXPIRES_AT -> {
                LocalDateTime expiresAt = rule.getExpiresAt() != null
                        ? rule.getExpiresAt()
                        : LocalDateTime.parse(value);

                yield denyIf(!expiresAt.isAfter(now), type, "Link expired", 403);
            }

            case PASSWORD -> checkPassword(value, dto);

            case COUNTRY_BLOCK -> dto.countryCode().isEmpty()
                    ? deny(type, "Country Code is required", 400)
                    : denyIf(dto.countryCode().get().equalsIgnoreCase(value), type, "This country is blocked", 403);

            case IP_BLOCK -> dto.ip().isEmpty()
                    ? deny(type, "Ip is required", 400)
                    : denyIf(dto.ip().get().equalsIgnoreCase(value), type, "This IP is blocked", 403);

            case REQUIRE_AUTH ->
                    denyIf(!dto.authenticated().orElse(false), type, "Authentication required", 401);

            case USER_AGENT_BLOCK -> dto.browser().isEmpty()
                    ? deny(type, "Browser is required", 400)
                    : denyIf(dto.browser().get().name().equalsIgnoreCase(value), type, "Browser blocked", 403);

            case RATE_LIMIT -> {
                if (dto.ip().isEmpty()) yield deny(type, "Ip is required", 400);

                long current = redis.increment(
                        "rate-limit:" + url.getId() + ":" + dto.ip().get(),
                        Duration.ofMinutes(1)
                );

                yield denyIf(current > Long.parseLong(value), type, "Too many requests", 429);
            }

            // COUNTRY_ALLOW and IP_ALLOW are checked as a group and MAX_CLICKS is always the last one
            default -> Optional.empty();
        };
    }

    private Optional<Denial> checkPassword(String expected, AccessContextDTO dto) {
        String password = dto.password().orElse(null);

        if (password == null || password.isBlank()) {
            return deny(UrlAccessRuleTypeEnum.PASSWORD, "Password required", 401);
        }

        // Rules created before the hash was adopted still have the plain value
        boolean matches = expected.startsWith("$2")
                ? passwordEncoder.matches(password, expected)
                : MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        password.getBytes(StandardCharsets.UTF_8)
                );

        return denyIf(!matches, UrlAccessRuleTypeEnum.PASSWORD, "Invalid password", 401);
    }

    private UrlModel chooseDestination(
            UrlModel url,
            List<UrlRedirectRuleModel> redirectRules,
            AccessContextDTO dto,
            LocalDateTime now
    ) {
        return redirectRules.stream()
                .filter(UrlRedirectRuleModel::isActive)
                .filter(rule -> rule.getStartAt() == null || !now.isBefore(rule.getStartAt()))
                .filter(rule -> rule.getEndAt() == null || !now.isAfter(rule.getEndAt()))
                .filter(rule -> matches(rule, dto))
                .max(Comparator.comparingInt(rule -> rule.getPriority() == null ? 0 : rule.getPriority()))
                .map(rule -> {
                    UrlModel redirectUrl = new UrlModel();

                    redirectUrl.setId(url.getId());
                    redirectUrl.setShortCode(url.getShortCode());
                    redirectUrl.setOriginalUrl(rule.getRedirectUrl());

                    return redirectUrl;
                })
                .orElse(url);
    }

    private boolean matches(UrlRedirectRuleModel rule, AccessContextDTO dto) {
        return matchesText(rule.getCountryCode(), dto.countryCode())
                && matchesText(rule.getRegion(), dto.region())
                && matchesEnum(rule.getContinent(), dto.continent())
                && matchesEnum(rule.getOs(), dto.os())
                && matchesEnum(rule.getBrowser(), dto.browser());
    }

    private boolean matchesText(String expected, Optional<String> actual) {
        return expected == null
                || expected.isBlank()
                || actual.filter(expected::equalsIgnoreCase).isPresent();
    }

    private <E extends Enum<E>> boolean matchesEnum(E expected, Optional<E> actual) {
        return expected == null || actual.filter(expected::equals).isPresent();
    }

    private void publishClick(UrlModel url, AccessContextDTO dto, Denial denial, boolean redirectCounted) {
        clickPublisher.publish(new UrlClickedEvent(
                UUID.randomUUID().toString(),
                url.getId(),
                Instant.now(),
                dto.countryCode().orElse(null),
                dto.continent().orElse(null),
                dto.device().orElse(null),
                dto.os().orElse(null),
                dto.browser().orElse(null),
                dto.referrer().orElse(null),
                denial == null ? null : denial.type(),
                redirectCounted
        ));
    }

    private Optional<Denial> deny(UrlAccessRuleTypeEnum type, String message, int statusCode) {
        return Optional.of(new Denial(type, message, statusCode));
    }

    private Optional<Denial> denyIf(boolean denied, UrlAccessRuleTypeEnum type, String message, int statusCode) {
        return denied ? deny(type, message, statusCode) : Optional.empty();
    }

    private record Denial(UrlAccessRuleTypeEnum type, String message, int statusCode) {
    }
}
