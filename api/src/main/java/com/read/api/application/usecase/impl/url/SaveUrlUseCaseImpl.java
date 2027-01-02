package com.read.api.application.usecase.impl.url;

import org.springframework.cache.annotation.CacheEvict;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.SaveUrlUseCase;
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
public class SaveUrlUseCaseImpl implements SaveUrlUseCase {
    UrlRepository repository;
    UrlResolutionCacheService cache;

    @Override
    @ResultTransaction
    @Retry(name = "save")
    @CacheEvict(value = "url", key = "#url.id")
    @ObservedMetric("url.save")
    public Result<UrlModel> execute(UrlModel url) {
        UrlModel current = repository.findById(url.getId()).orElse(null);

        if (isStale(url, current)) {
            return Result.success(current);
        }

        UrlModel saved = repository.save(url);

        cache.evict(saved.getShortCode());

        if (current != null) cache.evict(current.getShortCode());

        return Result.success(saved);
    }

    /**
     * An event retried from the DLQ can arrive after a newer one.
     */
    private boolean isStale(UrlModel incoming, UrlModel current) {
        return current != null
                && current.getUpdatedAt() != null
                && incoming.getUpdatedAt() != null
                && current.getUpdatedAt().isAfter(incoming.getUpdatedAt());
    }
}
