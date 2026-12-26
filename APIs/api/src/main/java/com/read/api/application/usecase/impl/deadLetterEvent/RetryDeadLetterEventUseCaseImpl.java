package com.read.api.application.usecase.impl.deadLetterEvent;

import com.read.api.application.replication.ReplicateChangeUseCase;
import com.read.api.domain.enums.DeadLetterStatus;
import com.read.api.domain.model.DeadLetterEventModel;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.deadLetterEvent.RetryDeadLetterEventUseCase;
import com.read.api.domain.repository.DeadLetterEventRepository;
import com.read.api.utils.result.Result;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.jetbrains.annotations.NotNull;

@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RetryDeadLetterEventUseCaseImpl implements RetryDeadLetterEventUseCase {
    DeadLetterEventRepository repository;
    ReplicateChangeUseCase replicate;

    @Override
    @ObservedMetric("dead.letter.event.retry")
    public @NotNull Result<Void> execute(Long id) {
        DeadLetterEventModel event = repository.findById(id).orElse(null);
        if (event == null) return Result.failure("Dead Letter Event not found", 404);
        if (event.getStatus() == DeadLetterStatus.PROCESSED) return Result.failure("Dead Letter Event already processed", 409);

        try {
            replicate.execute(event.getPayload());
        } catch (RuntimeException e) {
            event.incrementRetry();
            event.setErrorMessage(e.getMessage());
            repository.save(event);
            return Result.failure(e.getMessage(), 422);
        }

        event.markAsResolved();
        repository.save(event);
        return Result.success();
    }
}
