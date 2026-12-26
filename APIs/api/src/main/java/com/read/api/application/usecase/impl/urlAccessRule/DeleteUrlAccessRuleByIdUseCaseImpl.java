package com.read.api.application.usecase.impl.urlAccessRule;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.DeleteUrlAccessRuleByIdUseCase;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class DeleteUrlAccessRuleByIdUseCaseImpl implements DeleteUrlAccessRuleByIdUseCase {

    private final UrlAccessRuleRepository repository;
    private final UrlRepository urls;
    private final RedirectCache cache;

    @Override
    @Retry(name = "delete")
    @ObservedMetric("url.access.rule.delete.id")
    public Result<Void> execute(Long id) {
        Long urlId = repository.findUrlIdById(id).orElse(null);
        if (urlId == null || repository.deleteById(id) == 0) return Result.failure(404, "Url Access Rule not found");

        urls.updateAccessRuleCount(urlId, repository.countByUrlId(urlId));
        urls.findShortCodeById(urlId).ifPresent(cache::evict);
        return Result.success();
    }
}
