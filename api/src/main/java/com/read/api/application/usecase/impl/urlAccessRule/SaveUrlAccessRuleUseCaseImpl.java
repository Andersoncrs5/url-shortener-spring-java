package com.read.api.application.usecase.impl.urlAccessRule;

import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.service.UrlResolutionCacheService;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.SaveUrlAccessRuleUseCase;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SaveUrlAccessRuleUseCaseImpl implements SaveUrlAccessRuleUseCase {
    UrlAccessRuleRepository repository;
    UrlRepository urlRepository;
    UrlResolutionCacheService cache;

    @Override
    @ResultTransaction
    @Retry(name = "save")
    @ObservedMetric("url.access.rule.save")
    public Result<UrlAccessRuleModel> execute(UrlAccessRuleModel model) {
        UrlAccessRuleModel save = repository.save(model);

        urlRepository.findById(model.getUrlId())
                .ifPresent(url -> cache.evict(url.getShortCode()));

        return Result.success(save, 200);
    }

}
