package com.read.api.infrastructure.cdc;

import com.read.api.application.replication.ChangeEvent;
import com.read.api.application.replication.ReplicateChangeUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Aplica as mudanças do banco de escrita. O que falhar vai para {@code <tópico>.dlq}. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChangeConsumer {

    private final ReplicateChangeUseCase replicate;
    private final MeterRegistry registry;

    @KafkaListener(
            id = "cdc",
            topics = {"users", "roles", "user_roles", "urls", "url_tags", "url_tag_links", "url_access_rule", "url_redirect_rules"},
            groupId = "${spring.application.name}",
            idIsGroup = false,
            concurrency = "${app.cdc.concurrency:4}",
            containerFactory = CdcKafkaConfig.CDC
    )
    public void consume(ConsumerRecord<String, String> message) {
        replicate.execute(message.value()).ifPresent(this::recordLag);
    }

    private void recordLag(ChangeEvent event) {
        log.debug("Applied {} on {}", event.type(), event.table());
        registry.timer("cdc.lag", "table", event.table())
                .record(Duration.ofMillis(Math.max(0, System.currentTimeMillis() - event.committedAt())));
    }
}
