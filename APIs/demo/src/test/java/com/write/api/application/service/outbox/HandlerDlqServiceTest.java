package com.write.api.application.service.outbox;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.write.api.application.dto.messaging.OutboxEventMessage;
import com.write.api.application.dto.outbox.events.url.UrlCreatedEvent;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.core.domain.model.OutboxEventModel;
import com.write.api.ports.out.repository.IOutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HandlerDlqServiceTest {

    private static final String PAYLOAD = """
            {"eventId":"1","aggregateType":"URL","aggregateId":10,"eventType":"URL_CREATED","topic":"url.created","version":1}
            """;

    @Mock IOutboxEventRepository repository;
    @Spy ObjectMapper objectMapper;
    @InjectMocks HandlerDlqService service;

    private OutboxEventModel event;

    @BeforeEach
    void setup() {
        event = new OutboxEventModel();
        event.setId(1L);
        event.setRetryCount(0);
        event.setStatus(OutboxStatusEnum.PROCESSED);
    }

    private Result<Void> handle(String payload) {
        return service.execute(payload, new TypeReference<OutboxEventMessage<UrlCreatedEvent>>() {});
    }

    @Test
    void shouldScheduleRetry() {
        when(repository.findById(1L)).thenReturn(Optional.of(event));

        assertThat(handle(PAYLOAD).isSuccess()).isTrue();

        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.RETRYING);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getNextRetryAt()).isAfter(LocalDateTime.now());
        verify(repository).save(event);
    }

    @Test
    void shouldRetryAgainWhenEventComesBackAfterRepublish() {
        when(repository.findById(1L)).thenReturn(Optional.of(event));
        handle(PAYLOAD);
        event.markPublished(LocalDateTime.now());

        handle(PAYLOAD);

        assertThat(event.getRetryCount()).isEqualTo(2);
        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.RETRYING);
    }

    @Test
    void shouldIgnoreDuplicateDelivery() {
        event.setStatus(OutboxStatusEnum.RETRYING);
        when(repository.findById(1L)).thenReturn(Optional.of(event));

        assertThat(handle(PAYLOAD).isSuccess()).isTrue();

        assertThat(event.getRetryCount()).isZero();
        verify(repository, never()).save(any());
    }

    @Test
    void shouldFailWhenAttemptsRunOut() {
        event.setRetryCount(OutboxEventModel.MAX_ATTEMPTS);
        when(repository.findById(1L)).thenReturn(Optional.of(event));

        Result<Void> result = handle(PAYLOAD);

        assertThat(result.getStatusCode()).isEqualTo(400);
        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.FAILED);
        verify(repository).save(event);
    }

    @Test
    void shouldReturn404WhenEventIsUnknown() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertThat(handle(PAYLOAD).getStatusCode()).isEqualTo(404);
        verify(repository, never()).save(any());
    }

    @Test
    void shouldRejectInvalidPayload() {
        assertThatThrownBy(() -> handle("{broken")).isInstanceOf(InternalServerErrorException.class);
        verifyNoInteractions(repository);
    }
}
