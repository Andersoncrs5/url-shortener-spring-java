package com.read.api.application.usecase.impl.urlRedirectRule;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlRedirectRule.DeleteUrlRedirectRuleByIdUseCase;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class DeleteUrlRedirectRuleByIdUseCaseImpl implements DeleteUrlRedirectRuleByIdUseCase {

    private final UrlRedirectRuleRepository repository;
    private final UrlRepository urls;
    private final RedirectCache cache;

    @Override
    @Retry(name = "delete")
    @ObservedMetric("url.redirect.rule.delete.id")
    public Result<Void> execute(Long id) {
        Long urlId = repository.findUrlIdById(id).orElse(null);
        if (urlId == null || repository.deleteById(id) == 0) return Result.failure(404, "Url Redirect Rule not found");

        urls.updateRedirectRuleCount(urlId, repository.countByUrlId(urlId));
        urls.findShortCodeById(urlId).ifPresent(cache::evict);
        return Result.success();
    }
}
