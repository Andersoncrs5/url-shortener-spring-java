package com.write.api.infrastructure.config.properties;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.short-url")
public class ShortUrlProperties {
    /**
     * Public address of the redirect of the read API. The short code is added at the end.
     */
    @NotBlank
    private String baseUrl;
}
