package com.read.api.infrastructure.persistence.entity;

import org.springframework.data.mongodb.core.index.Indexed;
import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.enums.MatchTypeEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.infrastructure.persistence.entity.base.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Getter
@Setter
@Document(collection = "UrlRedirectRules")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UrlRedirectRuleEntity extends BaseEntity {
    @Indexed
    Long urlId;

    String countryCode;
    String region;
    ContinentEnum continent;

    OperatingSystemEnum os;
    BrowserEnum browser;

    MatchTypeEnum matchType;

    String redirectUrl;
    String ruleHash;
    Integer priority;

    boolean active;

    LocalDateTime startAt;
    LocalDateTime endAt;
}
