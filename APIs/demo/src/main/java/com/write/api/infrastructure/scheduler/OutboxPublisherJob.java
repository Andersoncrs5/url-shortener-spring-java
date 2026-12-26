package com.write.api.infrastructure.scheduler;


import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.ports.in.outbox.PublishPendingOutboxEventsUseCase;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxPublisherJob {

    PublishPendingOutboxEventsUseCase useCase;

    @Scheduled(fixedDelayString = "${app.outbox.publish-delay:PT5S}")
    @Bulkhead(name = "outbox")
    @TrackExecutionTime("job.outbox.publisher")
    @SchedulerLock(name = "OutboxPublisherJob", lockAtMostFor = "PT4M", lockAtLeastFor = "PT1S")
    public void publishPendingEvents() {
        useCase.execute();
    }
}
