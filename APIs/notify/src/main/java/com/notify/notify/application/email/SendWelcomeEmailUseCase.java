package com.notify.notify.application.email;

import com.notify.notify.domain.model.Notification;
import com.notify.notify.domain.repository.NotificationRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SendWelcomeEmailUseCase {

    private static final String TEMPLATE = "welcome-email";
    private static final String SUBJECT = "Welcome to URL Shortener";

    private final NotificationRepository notifications;
    private final EmailTemplates templates;
    private final EmailSender sender;
    private final NotificationMetrics metrics;

    /** Fora de transação: a falha do envio precisa ficar registrada. Erro sobe para quem chamou tentar de novo. */
    public void execute(String eventId, WelcomeEmail email) {
        Notification notification = notifications.findByEventId(eventId)
                .orElseGet(() -> Notification.email(eventId, email.email(), TEMPLATE, SUBJECT));
        if (notification.wasSent()) {
            log.info("Event {} was already notified", eventId);
            return;
        }

        try {
            sender.send(email.email(), SUBJECT, templates.render(TEMPLATE,
                    Map.of("name", email.name(), "email", email.email(), "userId", email.userId())));
        } catch (RuntimeException e) {
            notification.failed(e.getMessage());
            notifications.save(notification);
            metrics.failed(TEMPLATE);
            throw e;
        }
        notification.sent();
        notifications.save(notification);
        metrics.sent(TEMPLATE);
    }
}
