package com.write.api.infrastructure.config.api.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.infrastructure.http.ClientIpResolver;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.List;

/**
 * It is an interceptor because the annotations are in the Docs interfaces, which are not seen by an aspect.
 * The count is in Redis, so it is shared by every instance.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final RedisScript<Long> INCREMENT_WITH_TTL = RedisScript.of(
            """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            return current
            """,
            Long.class
    );

    RateLimiterRegistry registry;
    StringRedisTemplate redisTemplate;
    ClientIpResolver clientIpResolver;
    ObjectMapper objectMapper;

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler
    ) throws IOException {
        if (!(handler instanceof HandlerMethod method)) return true;

        RateLimited rateLimited = method.getMethodAnnotation(RateLimited.class);

        if (rateLimited == null || acquirePermission(rateLimited.value(), request)) return true;

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(
                response.getOutputStream(),
                ResponseHttp.error("Too many requests", request.getHeader("X-Idempotency-Key"))
        );

        return false;
    }

    private boolean acquirePermission(String name, HttpServletRequest request) {
        RateLimiter limiter = registry.rateLimiter(name);
        var config = limiter.getRateLimiterConfig();
        String key = "rate-limit:write-api:" + name + ":" + identifyClient(request);

        try {
            Long current = redisTemplate.execute(
                    INCREMENT_WITH_TTL,
                    List.of(key),
                    String.valueOf(config.getLimitRefreshPeriod().toMillis())
            );

            return current == null || current <= config.getLimitForPeriod();
        } catch (RuntimeException e) {
            log.warn("Redis unavailable, using the local rate limit: {}", e.getMessage());

            return limiter.acquirePermission();
        }
    }

    private String identifyClient(HttpServletRequest request) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return "user:" + principal.getId();
        }

        return "ip:" + clientIpResolver.resolve(request);
    }
}
