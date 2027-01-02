package com.read.api.infrastructure.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.http")
public class HttpProperties {
    /**
     * IPs or CIDRs of the proxies allowed to inform the client IP in X-Forwarded-For.
     */
    private List<String> trustedProxies = new ArrayList<>();
}
