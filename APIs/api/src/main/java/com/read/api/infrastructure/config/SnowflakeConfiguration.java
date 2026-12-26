package com.read.api.infrastructure.config;


import com.read.api.domain.utils.SnowflakeIdGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SnowflakeConfiguration {

    @Bean
    public SnowflakeIdGenerator snowflakeIdGenerator(
            @org.springframework.beans.factory.annotation.Value("${app.snowflake.worker-id:-1}") long workerId,
            @org.springframework.beans.factory.annotation.Value("${HOSTNAME:#{null}}") String hostname
    ) {
        return new SnowflakeIdGenerator(WorkerIdResolver.resolve(workerId, hostname));
    }
}