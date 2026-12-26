package com.notify.notify.infrastructure.email;

import com.notify.notify.application.email.NotificationMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MicrometerNotificationMetrics implements NotificationMetrics {

    private final MeterRegistry registry;

    @Override
    public void sent(String template) {
        count(template, "sent");
    }

    @Override
    public void failed(String template) {
        count(template, "failed");
    }

    private void count(String template, String outcome) {
        registry.counter("notifications.emails", "template", template, "outcome", outcome).increment();
    }
}
