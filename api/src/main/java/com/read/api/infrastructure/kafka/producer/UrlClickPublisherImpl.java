package com.read.api.infrastructure.kafka.producer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.read.api.domain.enums.TopicEnum;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.service.UrlClickPublisher;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlClickPublisherImpl implements UrlClickPublisher {

    KafkaTemplate<String, Object> kafkaTemplate;
    ObjectMapper mapper;

    @Override
    public void publish(UrlClickedEvent event) {
        // KafkaTemplate.send can block waiting for the broker metadata
        Thread.startVirtualThread(() -> send(event));
    }

    private void send(UrlClickedEvent event) {
        try {
            kafkaTemplate.send(
                    TopicEnum.URL_CLICKED.value(),
                    String.valueOf(event.urlId()),
                    mapper.writeValueAsString(event)
            ).whenComplete((result, error) -> {
                if (error != null) log.error("Click of url {} was not published", event.urlId(), error);
            });
        } catch (Exception e) {
            log.error("Click of url {} was not published", event.urlId(), e);
        }
    }
}
