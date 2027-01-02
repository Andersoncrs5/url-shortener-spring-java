package com.read.api.infrastructure.kafka.base;

import com.read.api.domain.exceptions.CdcProcessingException;
import java.time.Duration;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.read.api.application.usecase.interfaces.deadLetterEvent.InsertDeadLetterEventUseCase;
import com.read.api.domain.enums.DeadLetterStatus;
import com.read.api.domain.enums.TopicEnum;
import com.read.api.domain.model.DeadLetterEventModel;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.infrastructure.kafka.dlq.DeadLetterEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractDlqConsumer {

    private static final TypeReference<DeadLetterEvent<String>> TYPE =
            new TypeReference<>() {};

    private final RedisCrudService cache;
    private final InsertDeadLetterEventUseCase insert;
    private final ObjectMapper mapper;

    protected void saveDeadLetter(
            ConsumerRecord<String, String> record,
            TopicEnum sourceTopic,
            TopicEnum dlqTopic,
            String eventType
    ) {

        String eventId = record.key();
        String cacheKey = buildCacheKey(dlqTopic, eventId);

        boolean firstExecution = cache.saveIfAbsent(
                cacheKey,
                DeadLetterStatus.PENDING,
                Duration.ofDays(2)
        );

        if (!firstExecution) {
            log.debug("DLQ event {} already processed", eventId);
            return;
        }

        try {
            DeadLetterEvent<String> event = mapper.readValue(record.value(), TYPE);

            DeadLetterEventModel model =
                    DeadLetterEventModel.create(
                            Long.valueOf(eventId),
                            sourceTopic.value(),
                            dlqTopic.value(),
                            eventType,
                            event.payload(),
                            20
                    );

            model.setId(model.getEventId());
            model.setErrorMessage(event.error());

            var result = insert.execute(model);

            if (result.isFailure()) {
                throw new CdcProcessingException(
                        "Failed to persist DLQ event " + eventId + ": " + result.getMessage()
                );
            }
        } catch (JsonProcessingException e) {
            cache.delete(cacheKey);
            log.error("Invalid DLQ event {}", eventId, e);

            throw new CdcProcessingException("Invalid DLQ event " + eventId);
        } catch (RuntimeException e) {
            cache.delete(cacheKey);

            throw e;
        }

        log.info(
                "DLQ event {} persisted successfully",
                eventId
        );
    }

    protected String buildCacheKey(
            TopicEnum topic,
            String eventId
    ) {
        return "dlq:" + topic.value() + ":" + eventId;
    }
}
