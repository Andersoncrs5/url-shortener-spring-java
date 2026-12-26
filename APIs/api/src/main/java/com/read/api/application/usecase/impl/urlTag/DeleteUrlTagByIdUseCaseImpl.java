package com.read.api.application.usecase.impl.urlTag;

import com.read.api.domain.model.UrlTagModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlTag.DeleteUrlTagByIdUseCase;
import com.read.api.domain.repository.UrlTagRepository;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class DeleteUrlTagByIdUseCaseImpl implements DeleteUrlTagByIdUseCase {

    private final UrlTagRepository repository;
    private final UrlRepository urls;

    @Override
    @ResultTransaction
    @Retry(name = "delete")
    @ObservedMetric("url.tag.delete.id")
    public Result<Void> execute(Long id) {
        UrlTagModel tag = repository.findById(id).orElse(null);
        if (tag == null) return Result.failure(404, "Url tag not found");

        urls.dropTag(tag.getUserId(), tag.getName());
        repository.deleteById(id);
        return Result.success();
    }
}
