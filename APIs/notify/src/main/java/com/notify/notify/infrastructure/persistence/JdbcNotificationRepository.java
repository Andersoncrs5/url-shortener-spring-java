package com.notify.notify.infrastructure.persistence;

import com.notify.notify.domain.model.Notification;
import com.notify.notify.domain.model.NotificationChannel;
import com.notify.notify.domain.model.NotificationStatus;
import com.notify.notify.domain.repository.NotificationRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JdbcNotificationRepository implements NotificationRepository {

    private final JdbcTemplate jdbc;

    @Override
    public Optional<Notification> findByEventId(String eventId) {
        return jdbc.query("SELECT * FROM notifications WHERE event_id = ?", (row, i) -> new Notification(
                row.getString("event_id"), row.getString("recipient"), NotificationChannel.valueOf(row.getString("channel")),
                row.getString("template"), row.getString("subject"), NotificationStatus.valueOf(row.getString("status")),
                row.getInt("attempts"), row.getString("error")), eventId).stream().findFirst();
    }

    @Override
    public void save(Notification notification) {
        jdbc.update("""
                INSERT INTO notifications (event_id, recipient, channel, template, subject, status, attempts, error)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE status = VALUES(status), attempts = VALUES(attempts), error = VALUES(error)
                """, notification.getEventId(), notification.getRecipient(), notification.getChannel().name(),
                notification.getTemplate(), notification.getSubject(), notification.getStatus().name(),
                notification.getAttempts(), notification.getError());
    }
}
