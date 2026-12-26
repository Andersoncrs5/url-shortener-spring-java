package com.read.api.infrastructure.job;

import com.read.api.application.usecase.interfaces.deadLetterEvent.RetryDeadLetterEventUseCase;
import com.read.api.domain.repository.DeadLetterEventRepository;
import com.read.api.utils.result.Result;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeadLetterRetryJob {

    private static final int BATCH = 100;

    private final DeadLetterEventRepository repository;
    private final RetryDeadLetterEventUseCase retry;

    @Scheduled(fixedDelayString = "${app.dead-letter.retry-delay:PT30S}")
    @SchedulerLock(name = "dead-letter-retry", lockAtMostFor = "PT5M", lockAtLeastFor = "PT5S")
    public void execute() {
        repository.findPendingRetryEvents(LocalDateTime.now(), PageRequest.of(0, BATCH)).forEach(event -> {
            Result<Void> result = retry.execute(event.getId());
            if (result.isFailure()) log.warn("Dead letter {} not applied: {}", event.getId(), result.getMessage());
        });
    }
}
