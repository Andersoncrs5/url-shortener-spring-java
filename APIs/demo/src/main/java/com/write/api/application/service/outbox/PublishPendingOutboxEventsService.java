package com.write.api.application.service.outbox;

import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.model.OutboxEventModel;
import com.write.api.ports.in.outbox.PublishPendingOutboxEventsUseCase;
import com.write.api.ports.out.messaging.OutboxEventPublisher;
import com.write.api.ports.out.repository.IOutboxEventRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PublishPendingOutboxEventsService implements PublishPendingOutboxEventsUseCase {

    static int BATCH_SIZE = 100;

    IOutboxEventRepository repository;
    OutboxEventPublisher publisher;

    @Override
    @ResultTransaction
    @TrackExecutionTime("outbox.publish.pending")
    public void execute() {
        List<OutboxEventModel> events = repository.findReadyToPublish(LocalDateTime.now(), BATCH_SIZE);
        List<OutboxEventModel> toSave = new java.util.ArrayList<>();

        for (OutboxEventModel event : events) {
            try {
                publisher.publish(event);

                event.markPublished(LocalDateTime.now());
                toSave.add(event);

                log.info(
                        "Outbox event {} published",
                        event.getId()
                );

            } catch (Exception ex) {
                event.registerFailure(ex.getMessage(), LocalDateTime.now());
                toSave.add(event);

                log.error("Failed to publish outbox event {}, message {}", event.getId(), ex.getMessage(), ex);
            }
        }

        if (!toSave.isEmpty()) {
            repository.saveAll(toSave);
        }
    }
}