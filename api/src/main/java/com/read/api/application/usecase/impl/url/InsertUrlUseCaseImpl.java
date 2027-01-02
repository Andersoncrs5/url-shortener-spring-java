package com.read.api.application.usecase.impl.url;

import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.InsertUrlUseCase;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.service.UrlResolutionCacheService;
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
public class InsertUrlUseCaseImpl implements InsertUrlUseCase {
    UrlRepository repository;
    UrlResolutionCacheService cache;

    @Override
    @ResultTransaction
    @Retry(name = "insert")
    @ObservedMetric("url.insert")
    public Result<UrlModel> execute(UrlModel url) {
        // The same CDC event can be delivered more than once
        UrlModel inserted = repository.existsById(url.getId())
                ? repository.save(url)
                : repository.insert(url);

        cache.evict(inserted.getShortCode());

        return Result.success(inserted);
    }

}
