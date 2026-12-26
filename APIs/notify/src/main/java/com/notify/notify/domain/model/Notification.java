package com.notify.notify.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Aviso a um destinatário. O id do evento que o originou impede que o mesmo aviso saia duas vezes. */
@Getter
@AllArgsConstructor
public class Notification {

    private static final int MAX_ERROR = 500;

    private final String eventId;
    private final String recipient;
    private final NotificationChannel channel;
    private final String template;
    private final String subject;
    private NotificationStatus status;
    private int attempts;
    private String error;

    public static Notification email(String eventId, String recipient, String template, String subject) {
        return new Notification(eventId, recipient, NotificationChannel.EMAIL, template, subject, NotificationStatus.PENDING, 0, null);
    }

    public boolean wasSent() {
        return status == NotificationStatus.SENT;
    }

    public void sent() {
        attempts++;
        status = NotificationStatus.SENT;
        error = null;
    }

    public void failed(String reason) {
        attempts++;
        status = NotificationStatus.FAILED;
        error = reason == null || reason.length() <= MAX_ERROR ? reason : reason.substring(0, MAX_ERROR);
    }
}
