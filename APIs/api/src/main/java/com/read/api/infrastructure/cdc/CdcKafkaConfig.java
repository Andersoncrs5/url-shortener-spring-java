package com.read.api.infrastructure.cdc;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.kafka.autoconfigure.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class CdcKafkaConfig {

    public static final String CDC = "cdcContainerFactory";
    public static final String DLQ = "dlqContainerFactory";
    public static final String DLQ_SUFFIX = ".dlq";

    /** Espera crescente cobre a ordem entre tópicos (o vínculo pode chegar antes do papel); depois vai para a DLQ. */
    @Bean(CDC)
    ConcurrentKafkaListenerContainerFactory<Object, Object> cdcContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumers,
            KafkaTemplate<?, ?> template
    ) {
        ExponentialBackOff backOff = new ExponentialBackOff(200, 2);
        backOff.setMaxAttempts(5);
        var recoverer = new DeadLetterPublishingRecoverer(template,
                (message, error) -> new TopicPartition(message.topic() + DLQ_SUFFIX, -1));
        return factory(configurer, consumers, new DefaultErrorHandler(recoverer, backOff));
    }

    /** Não há para onde mandar o que falha aqui: insiste até conseguir gravar. */
    @Bean(DLQ)
    ConcurrentKafkaListenerContainerFactory<Object, Object> dlqContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumers
    ) {
        ExponentialBackOff backOff = new ExponentialBackOff(1_000, 2);
        backOff.setMaxInterval(30_000);
        return factory(configurer, consumers, new DefaultErrorHandler(backOff));
    }

    private static ConcurrentKafkaListenerContainerFactory<Object, Object> factory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumers,
            DefaultErrorHandler errors
    ) {
        var factory = new ConcurrentKafkaListenerContainerFactory<Object, Object>();
        configurer.configure(factory, consumers);
        factory.setCommonErrorHandler(errors);
        return factory;
    }
}
