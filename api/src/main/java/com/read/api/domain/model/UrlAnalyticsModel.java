package com.read.api.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record UrlAnalyticsModel(
        long totalClicks,
        List<HourlyClicks> clicksByHour,
        Map<String, Long> clicksByCountry,
        Map<String, Long> clicksByDevice,
        Map<String, Long> clicksByReferrer
) {
    public record HourlyClicks(Instant hour, long clicks) {
    }
}
