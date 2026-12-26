package com.read.api.application.usecase.impl.url;

import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.ResolveShortCodeUseCase;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.redirect.AccessDenial;
import com.read.api.domain.redirect.RedirectCache;
import com.read.api.domain.redirect.RedirectMetrics;
import com.read.api.domain.redirect.RedirectRuleSelector;
import com.read.api.domain.redirect.RedirectSnapshot;
import com.read.api.domain.redirect.UrlAccessPolicy;
import com.read.api.domain.redirect.Visitor;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class ResolveShortCodeUseCaseImpl implements ResolveShortCodeUseCase {

    private final UrlRepository urls;
    private final UrlAccessRuleRepository accessRules;
    private final UrlRedirectRuleRepository redirectRules;
    private final RedirectCache cache;
    private final UrlAccessPolicy policy;
    private final RedirectRuleSelector selector;
    private final RedirectMetrics metrics;

    @Override
    @Retry(name = "read")
    @ObservedMetric("url.resolve")
    public Result<String> execute(String shortCode, Visitor visitor) {
        RedirectSnapshot snapshot = cache.find(shortCode).or(() -> load(shortCode)).orElse(null);
        if (snapshot == null) {
            metrics.notFound();
            return Result.failure("Url not found", 404);
        }

        LocalDateTime now = LocalDateTime.now();
        AccessDenial denial = policy.evaluate(snapshot, visitor, now).orElse(null);
        if (denial != null) return deny(snapshot, denial);

        String target = selector.select(snapshot, visitor, now);
        if (!isHttp(target)) return Result.failure("Url target is not allowed", 422);

        if (!urls.registerRedirect(snapshot.url().getId(), visitor, snapshot.maxClicks(now))) {
            return deny(snapshot, new AccessDenial(UrlAccessRuleTypeEnum.MAX_CLICKS, "Maximum clicks reached", 410));
        }
        metrics.redirected(visitor);
        return Result.success(target, 302);
    }

    private Optional<RedirectSnapshot> load(String shortCode) {
        return urls.findByShortCode(shortCode).map(url -> {
            var snapshot = new RedirectSnapshot(url, accessRules.findAllByUrlId(url.getId()), redirectRules.findAllByUrlId(url.getId()));
            cache.save(snapshot);
            return snapshot;
        });
    }

    private Result<String> deny(RedirectSnapshot snapshot, AccessDenial denial) {
        urls.registerBlock(snapshot.url().getId(), denial.rule());
        metrics.blocked(denial);
        return Result.failure(denial.message(), denial.status());
    }

    /** O serviço de escrita já valida; aqui é a última barreira contra {@code javascript:} e afins. */
    private static boolean isHttp(String target) {
        return target != null && target.matches("(?i)^https?://.+");
    }
}
