package com.read.api.application.usecase.interfaces.urlAnalytics;

import com.read.api.domain.model.UrlAnalyticsModel;
import com.read.api.utils.result.Result;

import java.time.Instant;

public interface FindUrlAnalyticsUseCase {
    Result<UrlAnalyticsModel> execute(Long urlId, Instant from, Instant to);
}
