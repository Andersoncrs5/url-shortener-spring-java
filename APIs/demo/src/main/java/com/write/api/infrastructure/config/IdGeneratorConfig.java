package com.write.api.infrastructure.config;

import com.write.api.core.domain.service.SnowflakeIdGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IdGeneratorConfig {

    @Bean
    public SnowflakeIdGenerator snowflakeIdGenerator(
            @Value("${app.snowflake.worker-id:-1}") long workerId,
            @Value("${HOSTNAME:#{null}}") String hostname
    ) {
        return new SnowflakeIdGenerator(WorkerIdResolver.resolve(workerId, hostname));
    }
}
