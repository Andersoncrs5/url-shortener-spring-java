package com.read.api.domain.event;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;

import java.time.Instant;

/**
 * @param blockedBy       rule that refused the access, null when the redirect happened
 * @param redirectCounted true when the redirect counter was already updated in the request (MAX_CLICKS)
 */
public record UrlClickedEvent(
        String eventId,
        Long urlId,
        Instant clickedAt,
        String countryCode,
        ContinentEnum continent,
        DeviceTypeEnum device,
        OperatingSystemEnum os,
        BrowserEnum browser,
        String referrer,
        UrlAccessRuleTypeEnum blockedBy,
        boolean redirectCounted
) {
}
