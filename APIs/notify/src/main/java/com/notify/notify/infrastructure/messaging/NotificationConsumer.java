package com.notify.notify.infrastructure.messaging;

import com.notify.notify.application.email.SendWelcomeEmailUseCase;
import com.notify.notify.application.email.WelcomeEmail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
class NotificationConsumer {

    private final JsonMapper mapper;
    private final SendWelcomeEmailUseCase welcome;

    @KafkaListener(id = "notify", idIsGroup = false, topics = "notify")
    public void consume(String payload) {
        OutboxMessage message = mapper.readValue(payload, OutboxMessage.class);
        switch (message.eventType()) {
            case "WELCOME_EMAIL" -> welcome.execute(message.eventId(), mapper.readValue(message.payload(), WelcomeEmail.class));
            case null, default -> log.warn("No notification for event type {}", message.eventType());
        }
    }
}
