package com.read.api.application.usecase.impl.urlAccessRule;

import com.read.api.domain.service.UrlResolutionCacheService;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.InsertUrlAccessRuleUseCase;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.domain.repository.UrlRepository;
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
public class InsertUrlAccessRuleUseCaseImpl implements InsertUrlAccessRuleUseCase {
    UrlAccessRuleRepository repository;
    UrlRepository urlRepository;
    UrlResolutionCacheService cache;

    @Override
    @ResultTransaction
    @Retry(name = "insert")
    @ObservedMetric("url.access.rule.insert")
    public Result<UrlAccessRuleModel> execute(UrlAccessRuleModel model) {
        UrlModel url = urlRepository.findById(model.getUrlId()).orElse(null);

        if (url == null) {
            return Result.failure("Url not found", 404);
        }

        boolean alreadyExists = repository.existsById(model.getId());

        UrlAccessRuleModel inserted = alreadyExists
                ? repository.save(model)
                : repository.insert(model);

        if (!alreadyExists) urlRepository.incrementAccessRuleCount(url.getId(), 1);

        cache.evict(url.getShortCode());

        return Result.success(inserted, 201);
    }

}
