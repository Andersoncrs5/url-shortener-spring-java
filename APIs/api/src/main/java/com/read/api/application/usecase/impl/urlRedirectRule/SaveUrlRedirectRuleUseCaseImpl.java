package com.read.api.application.usecase.impl.urlRedirectRule;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlRedirectRule.SaveUrlRedirectRuleUseCase;
import com.read.api.domain.model.UrlRedirectRuleModel;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class SaveUrlRedirectRuleUseCaseImpl implements SaveUrlRedirectRuleUseCase {

    private final UrlRedirectRuleRepository repository;
    private final UrlRepository urls;
    private final RedirectCache cache;

    @Override
    @Retry(name = "save")
    @ObservedMetric("url.redirect.rule.save")
    public Result<UrlRedirectRuleModel> execute(UrlRedirectRuleModel rule) {
        repository.replicate(rule);

        urls.updateRedirectRuleCount(rule.getUrlId(), repository.countByUrlId(rule.getUrlId()));
        urls.findShortCodeById(rule.getUrlId()).ifPresent(cache::evict);
        return Result.success(rule);
    }
}
