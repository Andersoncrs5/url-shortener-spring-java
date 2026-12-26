package com.write.api.infrastructure.config.metrics;

import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.ports.out.repository.IOutboxEventRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Fila do outbox por estado: outbox_events{status="..."}. */
@Component
@RequiredArgsConstructor
public class OutboxMetrics implements MeterBinder {

    private final IOutboxEventRepository repository;

    @Override
    public void bindTo(MeterRegistry registry) {
        for (OutboxStatusEnum status : new OutboxStatusEnum[]{
                OutboxStatusEnum.PENDING, OutboxStatusEnum.RETRYING, OutboxStatusEnum.FAILED,
                OutboxStatusEnum.FAILED_NOTIFICATION_SENT}) {
            Gauge.builder("outbox.events", () -> repository.countByStatus(status))
                    .description("Outbox events by status")
                    .tag("status", status.name())
                    .register(registry);
        }
    }
}
