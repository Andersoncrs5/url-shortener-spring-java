package com.write.api.application.service.url;

import com.write.api.application.dto.url.UrlMetadataDTO;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.model.UrlModel;
import com.write.api.ports.in.url.FetchUrlMetadataUseCase;
import com.write.api.ports.out.metadata.UrlMetadataClient;
import com.write.api.ports.out.repository.IUrlRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

/**
 * Without @ResultTransaction: a connection can not be held while an external site answers.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FetchUrlMetadataService implements FetchUrlMetadataUseCase {

    IUrlRepository repository;
    UrlMetadataClient client;

    @Override
    @TrackExecutionTime("url.metadata.fetch")
    public Result<Void> execute(Long id) {
        UrlModel url = repository.findById(id).orElse(null);

        if (url == null) {
            return Result.failure(404, "Url not found");
        }

        // What the user informed is never replaced
        if (!isBlank(url.getTitle()) && !isBlank(url.getFaviconUrl())) return Result.success();

        UrlMetadataDTO metadata = client.fetch(url.getOriginalUrl()).orElse(null);

        if (metadata == null) {
            return Result.failure(422, "Metadata not available");
        }

        if (metadata.title() != null || metadata.faviconUrl() != null) {
            repository.fillMissingMetadata(id, metadata.title(), metadata.faviconUrl());
        }

        return Result.success();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
