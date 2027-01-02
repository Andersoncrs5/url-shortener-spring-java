package com.write.api.adapters.in.messaging.url;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.write.api.application.shared.Result;
import com.write.api.ports.in.url.FetchUrlMetadataUseCase;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Title and favicon are optional, so a page that can not be read is not tried again.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlCreatedConsumer {

    FetchUrlMetadataUseCase fetchUrlMetadata;
    ObjectMapper objectMapper;

    @KafkaListener(
            topics = "url.created",
            groupId = "url-shortener-metadata",
            concurrency = "4",
            // Each page can take some seconds, and the whole poll must fit in max.poll.interval.ms
            properties = "max.poll.records=10"
    )
    public void consume(String message) {
        long id;

        try {
            id = objectMapper.readTree(message).path("aggregateId").asLong();
        } catch (JsonProcessingException e) {
            log.error("Invalid url.created event: {}", e.getOriginalMessage());
            return;
        }

        Result<Void> result = fetchUrlMetadata.execute(id);

        if (result.isFailure()) {
            log.info("Metadata of the url {} not saved: {}", id, result.getMessage());
        }
    }
}
