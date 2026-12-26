package com.notify.notify.domain.repository;

import com.notify.notify.domain.model.Notification;
import java.util.Optional;

public interface NotificationRepository {

    Optional<Notification> findByEventId(String eventId);

    void save(Notification notification);
}
