package com.write.api.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.redis.testcontainers.RedisContainer;
import com.write.api.infrastructure.config.api.ratelimit.RateLimitInterceptor;
import com.write.api.infrastructure.config.api.ratelimit.RateLimited;
import com.write.api.infrastructure.config.properties.HttpProperties;
import com.write.api.infrastructure.http.ClientIpResolver;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitInterceptorTest {

    interface Docs {
        @RateLimited("login")
        void login();
    }

    static class Controller implements Docs {
        @Override
        public void login() {}
    }

    private final RateLimiterRegistry registry = RateLimiterRegistry.of(
            RateLimiterConfig.custom()
                    .limitForPeriod(2)
                    .limitRefreshPeriod(Duration.ofMinutes(1))
                    .timeoutDuration(Duration.ZERO)
                    .build()
    );

    @Test
    void shouldLimitEachIpInEveryInstance() throws Exception {
        try (RedisContainer redis = new RedisContainer(DockerImageName.parse("redis:latest"))) {
            redis.start();

            LettuceConnectionFactory factory = new LettuceConnectionFactory(redis.getRedisHost(), redis.getRedisPort());
            factory.afterPropertiesSet();

            try {
                RateLimitInterceptor first = interceptor(factory);
                RateLimitInterceptor second = interceptor(factory);

                assertThat(request(first, "8.8.8.8", null)).isEqualTo(200);
                assertThat(request(second, "8.8.8.8", null)).isEqualTo(200);
                assertThat(request(first, "8.8.8.8", null)).isEqualTo(429);

                // The client can not escape from the limit by changing the header
                assertThat(request(second, "8.8.8.8", "1.2.3.4")).isEqualTo(429);

                assertThat(request(first, "9.9.9.9", null)).isEqualTo(200);
            } finally {
                factory.destroy();
            }
        }
    }

    @Test
    void shouldUseTheLocalLimitWhenRedisIsDown() throws Exception {
        LettuceConnectionFactory factory = new LettuceConnectionFactory("127.0.0.1", 1);
        factory.afterPropertiesSet();

        try {
            RateLimitInterceptor interceptor = interceptor(factory);

            assertThat(request(interceptor, "8.8.8.8", null)).isEqualTo(200);
            assertThat(request(interceptor, "8.8.8.8", null)).isEqualTo(200);
            assertThat(request(interceptor, "8.8.8.8", null)).isEqualTo(429);
        } finally {
            factory.destroy();
        }
    }

    private RateLimitInterceptor interceptor(LettuceConnectionFactory factory) {
        HttpProperties properties = new HttpProperties();
        properties.setTrustedProxies(List.of());

        return new RateLimitInterceptor(
                registry,
                new StringRedisTemplate(factory),
                new ClientIpResolver(properties),
                new ObjectMapper().registerModule(new JavaTimeModule())
        );
    }

    private int request(RateLimitInterceptor interceptor, String ip, String forwardedFor) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        if (forwardedFor != null) request.addHeader("X-Forwarded-For", forwardedFor);

        MockHttpServletResponse response = new MockHttpServletResponse();
        interceptor.preHandle(request, response, new HandlerMethod(new Controller(), "login"));

        return response.getStatus();
    }
}
