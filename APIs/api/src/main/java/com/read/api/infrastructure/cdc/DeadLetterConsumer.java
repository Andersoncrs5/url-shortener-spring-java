package com.read.api.infrastructure.cdc;

import com.read.api.application.usecase.interfaces.deadLetterEvent.InsertDeadLetterEventUseCase;
import com.read.api.domain.model.DeadLetterEventModel;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.support.KafkaHeaders;

import java.nio.charset.StandardCharsets;

/** Guarda no banco o que caiu nas DLQs, para nova tentativa e consulta pelo administrador. */
@Component
@RequiredArgsConstructor
public class DeadLetterConsumer {

    private static final int MAX_RETRIES = 20;

    private final InsertDeadLetterEventUseCase insert;
    private final MeterRegistry registry;

    @KafkaListener(
            id = "cdc-dlq",
            topics = {"users.dlq", "roles.dlq", "user_roles.dlq", "urls.dlq", "url_tags.dlq", "url_tag_links.dlq",
                    "url_access_rule.dlq", "url_redirect_rules.dlq"},
            groupId = "${spring.application.name}-dlq",
            idIsGroup = false,
            containerFactory = CdcKafkaConfig.DLQ
    )
    public void consume(ConsumerRecord<String, String> message) {
        String table = message.topic().substring(0, message.topic().length() - CdcKafkaConfig.DLQ_SUFFIX.length());

        DeadLetterEventModel event = DeadLetterEventModel.create(
                message.offset() * 1_000 + message.partition(),
                table,
                message.topic(),
                table,
                message.value(),
                MAX_RETRIES
        );
        event.setErrorMessage(header(message, KafkaHeaders.DLT_EXCEPTION_MESSAGE));
        insert.execute(event);
        registry.counter("cdc.dead.letters", "table", table).increment();
    }

    private static String header(ConsumerRecord<?, ?> message, String name) {
        Header header = message.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
