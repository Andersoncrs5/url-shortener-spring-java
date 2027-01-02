package com.read.api.application.usecase.impl.urlAccessRule;

import com.read.api.domain.service.UrlResolutionCacheService;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.DeleteUrlAccessRuleByIdUseCase;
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
public class DeleteUrlAccessRuleByIdUseCaseImpl implements DeleteUrlAccessRuleByIdUseCase {
    UrlAccessRuleRepository repository;
    UrlRepository urlRepository;
    UrlResolutionCacheService cache;

    @Override
    @ResultTransaction
    @Retry(name = "delete")
    @ObservedMetric("url.access.rule.delete.id")
    public Result<Void> execute(Long id) {

        Long urlId = repository.findUrlIdById(id).orElse(null);

        if (urlId == null) {
            return Result.failure(
                    404,
                    "Url Access Rule not found"
            );
        }

        int deleted = repository.deleteById(id);

        if (deleted == 0) {
            return Result.failure(
                    404,
                    "Url Access Rule not found"
            );
        }

        UrlModel url = urlRepository.findById(urlId).orElse(null);

        if (url != null) {
            urlRepository.incrementAccessRuleCount(urlId, -1);
            cache.evict(url.getShortCode());
        }

        return Result.success();
    }
}
