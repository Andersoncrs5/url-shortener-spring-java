package com.notify.notify.configs.snowflake;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SnowflakeConfig {

    @Bean
    public SnowflakeIdGenerator snowflakeIdGenerator(
            @Value("${app.snowflake.worker-id:3}") long workerId
    ) {
        return new SnowflakeIdGenerator(workerId);
    }

}
