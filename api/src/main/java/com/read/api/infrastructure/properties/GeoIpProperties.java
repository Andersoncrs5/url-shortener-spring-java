package com.read.api.infrastructure.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.geoip")
public class GeoIpProperties {
    /**
     * Path of the GeoLite2-City.mmdb file. Without it the country stays unknown.
     */
    private String databasePath;
}
