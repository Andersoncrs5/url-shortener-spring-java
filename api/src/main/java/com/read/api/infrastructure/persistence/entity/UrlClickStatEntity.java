package com.read.api.infrastructure.persistence.entity;

import com.read.api.domain.enums.DeviceTypeEnum;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Document(collection = "urlClickStats")
@CompoundIndex(
        name = "uk_url_click_stats",
        def = "{ 'urlId': 1, 'hour': 1, 'countryCode': 1, 'device': 1, 'referrer': 1 }",
        unique = true
)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UrlClickStatEntity {
    @Id
    String id;
    Long urlId;
    Instant hour;
    String countryCode;
    DeviceTypeEnum device;
    String referrer;
    long clicks;
}
