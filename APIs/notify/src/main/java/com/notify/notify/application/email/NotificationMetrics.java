package com.notify.notify.application.email;

public interface NotificationMetrics {

    void sent(String template);

    void failed(String template);
}
