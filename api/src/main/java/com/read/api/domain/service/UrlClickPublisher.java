package com.read.api.domain.service;

import com.read.api.domain.event.UrlClickedEvent;

public interface UrlClickPublisher {
    /**
     * Never blocks nor fails the redirect.
     */
    void publish(UrlClickedEvent event);
}
