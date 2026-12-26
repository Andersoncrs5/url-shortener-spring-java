package com.write.api.application.service.outbox;

import java.time.LocalDateTime;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.write.api.application.dto.messaging.OutboxEventMessage;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.application.shared.annotations.UseService;
import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.core.domain.model.OutboxEventModel;
import com.write.api.ports.in.outbox.HandlerDlqUseCase;
import com.write.api.ports.out.repository.IOutboxEventRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

@Slf4j
@UseService
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HandlerDlqService implements HandlerDlqUseCase {

    IOutboxEventRepository repository;
    ObjectMapper objectMapper;

    @ResultTransaction(rollbackOnFailure = false)
    @TrackExecutionTime("outbox.handler.dql")
    public <T> Result<Void> execute(
            String payload,
            TypeReference<OutboxEventMessage<T>> typeRef
    ) {
        OutboxEventMessage<T> event;

        try {
            event = objectMapper.readValue(payload, typeRef);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize DLQ payload: {}", payload, e);
            throw new InternalServerErrorException(e.getMessage());
        }

        Optional<OutboxEventModel> optional = repository.findById(Long.valueOf(event.eventId()));

        if (optional.isEmpty()) {
            return Result.failure(404, "Event not found in outbox");
        }

        OutboxEventModel outboxEvent = optional.get();

        if (outboxEvent.getStatus() == OutboxStatusEnum.RETRYING) {
            log.info("Event {} already scheduled for retry", event.eventId());
            return Result.success();
        }

        // Só reagenda: quem publica é o job, respeitando a espera. Publicar daqui viraria laço.
        outboxEvent.registerFailure("Returned from dead letter queue", LocalDateTime.now());
        repository.save(outboxEvent);

        return outboxEvent.getStatus() == OutboxStatusEnum.FAILED
                ? Result.failure(400, "Max retries exceeded")
                : Result.success();
    }
}
