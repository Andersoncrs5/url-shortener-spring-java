package com.notify.notify.infrastructure.messaging;

/** Envelope publicado pelo outbox do serviço de escrita. {@code payload} é um JSON em texto. */
record OutboxMessage(String eventId, String eventType, String payload) {
}
