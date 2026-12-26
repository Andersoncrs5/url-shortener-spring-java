package com.read.api.application.usecase.impl.urlTag;

import com.read.api.domain.repository.UrlRepository;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlTag.SaveUrlTagUseCase;
import com.read.api.domain.model.UrlTagModel;
import com.read.api.domain.repository.UrlTagRepository;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class SaveUrlTagUseCaseImpl implements SaveUrlTagUseCase {

    private final UrlTagRepository repository;
    private final UrlRepository urls;

    @Override
    @ResultTransaction
    @Retry(name = "save")
    @ObservedMetric("url.tag.save")
    public Result<UrlTagModel> execute(UrlTagModel tag) {
        String previousName = repository.findById(tag.getId()).map(UrlTagModel::getName).orElse(tag.getName());
        repository.replicate(tag);

        // As URLs guardam o nome da etiqueta.
        if (!previousName.equals(tag.getName())) urls.renameTag(tag.getUserId(), previousName, tag.getName());
        return Result.success(tag);
    }
}
