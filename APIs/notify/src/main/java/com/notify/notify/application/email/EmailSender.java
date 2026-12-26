package com.notify.notify.application.email;

/** Porta: entrega um e-mail em HTML. */
public interface EmailSender {

    void send(String to, String subject, String html);
}
