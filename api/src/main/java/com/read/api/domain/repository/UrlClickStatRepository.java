package com.read.api.domain.repository;

import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.model.UrlAnalyticsModel;

import java.time.Instant;

public interface UrlClickStatRepository {
    void register(UrlClickedEvent event);

    UrlAnalyticsModel summarize(Long urlId, Instant from, Instant to);
}
