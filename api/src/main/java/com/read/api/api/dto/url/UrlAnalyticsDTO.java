package com.read.api.api.dto.url;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Schema(name = "UrlAnalyticsDTO", description = "Clicks of a URL grouped by hour, country, device and referrer")
public record UrlAnalyticsDTO(
        @Schema(description = "Total of redirects in the range", example = "1540")
        long totalClicks,

        @Schema(description = "Clicks per hour (UTC), only the hours with clicks")
        List<HourlyClicksDTO> clicksByHour,

        @Schema(description = "Clicks per country (ISO-3166 alpha-2)", example = "{\"BR\": 1200, \"UNKNOWN\": 20}")
        Map<String, Long> clicksByCountry,

        @Schema(description = "Clicks per device type", example = "{\"MOBILE\": 900, \"DESKTOP\": 640}")
        Map<String, Long> clicksByDevice,

        @Schema(description = "Clicks per referrer host", example = "{\"DIRECT\": 1000, \"t.co\": 540}")
        Map<String, Long> clicksByReferrer
) {
    public record HourlyClicksDTO(
            @JsonFormat(shape = JsonFormat.Shape.STRING)
            Instant hour,
            long clicks
    ) {
    }
}
