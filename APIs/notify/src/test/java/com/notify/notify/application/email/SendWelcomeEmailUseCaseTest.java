package com.notify.notify.application.email;

import com.notify.notify.domain.model.Notification;
import com.notify.notify.domain.model.NotificationStatus;
import com.notify.notify.domain.repository.NotificationRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SendWelcomeEmailUseCaseTest {

    private static final WelcomeEmail ANA = new WelcomeEmail(1L, "ana@example.com", "Ana");

    private final Map<String, Notification> saved = new HashMap<>();
    private boolean serverDown;
    private int delivered;

    private final SendWelcomeEmailUseCase useCase = new SendWelcomeEmailUseCase(
            new NotificationRepository() {
                @Override
                public Optional<Notification> findByEventId(String eventId) {
                    return Optional.ofNullable(saved.get(eventId));
                }

                @Override
                public void save(Notification notification) {
                    saved.put(notification.getEventId(), notification);
                }
            },
            (template, values) -> template + values,
            (to, subject, html) -> {
                if (serverDown) throw new IllegalStateException("smtp down");
                delivered++;
            },
            new NotificationMetrics() {
                @Override
                public void sent(String template) {
                }

                @Override
                public void failed(String template) {
                }
            });

    @Test
    void shouldRecordFailureAndDeliverOnTheNextAttempt() {
        serverDown = true;
        assertThatThrownBy(() -> useCase.execute("e1", ANA)).hasMessage("smtp down");
        assertThat(saved.get("e1")).returns(NotificationStatus.FAILED, Notification::getStatus).returns("smtp down", Notification::getError);

        serverDown = false;
        useCase.execute("e1", ANA);
        assertThat(saved.get("e1")).returns(NotificationStatus.SENT, Notification::getStatus).returns(2, Notification::getAttempts).returns(null, Notification::getError);

        useCase.execute("e1", ANA);
        assertThat(delivered).isEqualTo(1);
    }
}
