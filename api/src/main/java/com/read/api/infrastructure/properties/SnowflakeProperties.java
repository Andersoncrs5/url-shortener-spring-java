package com.read.api.infrastructure.properties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@Configuration
@ConfigurationProperties(prefix = "app.snowflake")
public class SnowflakeProperties {
    /**
     * Must be different in every running instance, including the ones of the write API.
     */
    @Min(0)
    @Max(31)
    private long workerId = 1;
}
