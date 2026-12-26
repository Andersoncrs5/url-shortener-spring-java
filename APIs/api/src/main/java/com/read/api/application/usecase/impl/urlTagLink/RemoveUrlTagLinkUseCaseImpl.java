package com.read.api.application.usecase.impl.urlTagLink;

import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlTagLink.RemoveUrlTagLinkUseCase;
import com.read.api.domain.model.UrlTagModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.repository.UrlTagRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class RemoveUrlTagLinkUseCaseImpl implements RemoveUrlTagLinkUseCase {

    private final UrlRepository urls;
    private final UrlTagRepository tags;

    @Override
    @Retry(name = "delete")
    @ObservedMetric("url.tag.link.remove")
    public Result<Void> execute(Long urlId, Long tagId) {
        String name = tags.findById(tagId).map(UrlTagModel::getName).orElse(null);
        if (name == null) return Result.failure("Tag not found", 404);

        urls.removeTag(urlId, name);
        return Result.success();
    }
}
