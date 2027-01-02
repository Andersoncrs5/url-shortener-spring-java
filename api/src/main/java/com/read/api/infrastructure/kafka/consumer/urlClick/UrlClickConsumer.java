package com.read.api.infrastructure.kafka.consumer.urlClick;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.read.api.application.usecase.interfaces.urlAnalytics.RegisterUrlClickUseCase;
import com.read.api.domain.enums.TopicEnum;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.infrastructure.kafka.dlq.DeadLetterPublisher;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlClickConsumer {

    RegisterUrlClickUseCase registerClick;
    DeadLetterPublisher deadLetterPublisher;
    ObjectMapper objectMapper;

    @KafkaListener(
            topics = "url.clicked",
            groupId = "url-shortener-clicks"
    )
    @CircuitBreaker(name = "kafka")
    public void consume(String payload) {
        try {
            registerClick.execute(objectMapper.readValue(payload, UrlClickedEvent.class));
        } catch (Exception e) {
            log.error("Error processing click event", e);
            deadLetterPublisher.publish(TopicEnum.URL_CLICKED_DLQ, payload, e);
        }
    }
}
