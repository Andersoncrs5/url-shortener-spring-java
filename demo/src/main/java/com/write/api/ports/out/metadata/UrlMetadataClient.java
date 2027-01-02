package com.write.api.ports.out.metadata;

import com.write.api.application.dto.url.UrlMetadataDTO;

import java.util.Optional;

public interface UrlMetadataClient {
    /**
     * @return empty when the page can not be read
     */
    Optional<UrlMetadataDTO> fetch(String url);
}
