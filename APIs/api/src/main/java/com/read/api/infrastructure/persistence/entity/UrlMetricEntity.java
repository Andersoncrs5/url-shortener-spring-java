package com.read.api.infrastructure.persistence.entity;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** Só existe do lado de leitura: a replicação não toca nestes campos. */
@Getter
@Setter
public class UrlMetricEntity {
    private long totalViews;
    private long totalBlocked;
    private long totalErrors;
    private Long redirects = 0L;
    private Long redirectRuleCount = 0L;
    private Long accessRuleCount = 0L;
    private Map<BrowserEnum, Long> browsers = new java.util.HashMap<>();
    private Map<OperatingSystemEnum, Long> operatingSystems = new java.util.HashMap<>();
    private Map<ContinentEnum, Long> continents = new java.util.HashMap<>();
    private Map<UrlAccessRuleTypeEnum, Long> blockedByRule = new java.util.HashMap<>();
}
