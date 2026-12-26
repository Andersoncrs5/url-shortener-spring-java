package com.read.api.application.usecase.impl.url;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.url.SaveUrlUseCase;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;


@UseCase
@RequiredArgsConstructor
public class SaveUrlUseCaseImpl implements SaveUrlUseCase {

    private final UrlRepository repository;
    private final RedirectCache cache;

    @Override
    @Retry(name = "save")
    @ObservedMetric("url.save")
    public Result<UrlModel> execute(UrlModel url) {
        String previousCode = repository.findShortCodeById(url.getId()).orElse(null);
        repository.replicate(url);

        cache.evict(previousCode);
        if (!url.getShortCode().equals(previousCode)) cache.evict(url.getShortCode());
        return Result.success(url);
    }
}
