package com.read.api.infrastructure.persistence.entity.metrics;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UrlMetricEntity {
    long totalViews;
    long totalBlocked;
    long totalErrors;
    Long redirects = 0L;
    Long redirectRuleCount = 0L;
    Long accessRuleCount = 0L;
    Long tagCount = 0L;
    Map<BrowserEnum, Long> browsers = new HashMap<>();
    Map<OperatingSystemEnum, Long> operatingSystems = new HashMap<>();
    Map<ContinentEnum, Long> continents = new HashMap<>();
    Map<UrlAccessRuleTypeEnum, Long> blockedByRule = new HashMap<>();
}
