package com.read.api.application.usecase.impl.urlAccessRule;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.SaveUrlAccessRuleUseCase;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class SaveUrlAccessRuleUseCaseImpl implements SaveUrlAccessRuleUseCase {

    private final UrlAccessRuleRepository repository;
    private final UrlRepository urls;
    private final RedirectCache cache;

    @Override
    @Retry(name = "save")
    @ObservedMetric("url.access.rule.save")
    public Result<UrlAccessRuleModel> execute(UrlAccessRuleModel rule) {
        repository.replicate(rule);

        urls.updateAccessRuleCount(rule.getUrlId(), repository.countByUrlId(rule.getUrlId()));
        urls.findShortCodeById(rule.getUrlId()).ifPresent(cache::evict);
        return Result.success(rule);
    }
}
