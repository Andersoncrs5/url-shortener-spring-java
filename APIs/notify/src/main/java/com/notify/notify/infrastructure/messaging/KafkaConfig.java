package com.notify.notify.infrastructure.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
class KafkaConfig {

    /** Servidor de e-mail ou banco fora do ar: insiste por cerca de 15s e então manda para a DLQ. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> template, MeterRegistry registry) {
        ExponentialBackOff backOff = new ExponentialBackOff(500, 2);
        backOff.setMaxAttempts(5);

        var recoverer = new DeadLetterPublishingRecoverer(template, (message, error) -> {
            registry.counter("notifications.dead.letters", "topic", message.topic()).increment();
            return new TopicPartition(deadLetterTopic(message.topic()), -1);
        });
        return new DefaultErrorHandler(recoverer, backOff);
    }

    /** As DLQs das tabelas são consumidas pelo serviço de leitura; as daqui têm nome próprio para uma não aplicar a da outra. */
    static String deadLetterTopic(String topic) {
        return topic.equals("notify") ? "notify.dlq" : "notify." + topic + ".dlq";
    }
}
