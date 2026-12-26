package com.read.api.application.usecase.impl.url;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.DeleteUrlByIdUseCase;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class DeleteUrlByIdUseCaseImpl implements DeleteUrlByIdUseCase {

    private final UrlRepository repository;
    private final RedirectCache cache;

    @Override
    @Retry(name = "delete")
    @ObservedMetric("url.delete.id")
    public Result<Void> execute(Long id) {
        String shortCode = repository.findShortCodeById(id).orElse(null);
        if (repository.deleteById(id) == 0) return Result.failure(404, "Url not found");

        cache.evict(shortCode);
        return Result.success();
    }
}
