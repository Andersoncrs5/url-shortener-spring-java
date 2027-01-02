package com.read.api.utils.annotation.ratelimit;

import com.read.api.domain.service.RedisCrudService;
import com.read.api.infrastructure.config.security.AccessGuard;
import com.read.api.utils.http.ClientIpResolver;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

/**
 * The limit is per user (or per IP when anonymous) and shared by every instance.
 * The configuration is still the one of resilience4j.ratelimiter.instances.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final RateLimiterRegistry registry;
    private final RedisCrudService redis;
    private final ClientIpResolver clientIpResolver;
    private final AccessGuard accessGuard;

    @Around("@annotation(rateLimited)")
    public Object execute(
            ProceedingJoinPoint joinPoint,
            RateLimited rateLimited
    ) throws Throwable {

        RateLimiter limiter =
                registry.rateLimiter(rateLimited.value());

        if (!acquirePermission(limiter)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded"
            );
        }

        return joinPoint.proceed();
    }

    private boolean acquirePermission(RateLimiter limiter) {
        var config = limiter.getRateLimiterConfig();
        String key = "rate-limit:read-api:" + limiter.getName() + ":" + identifyClient();

        try {
            return redis.increment(key, config.getLimitRefreshPeriod()) <= config.getLimitForPeriod();
        } catch (RuntimeException e) {
            log.warn("Redis unavailable, using the local rate limit: {}", e.getMessage());

            return limiter.acquirePermission();
        }
    }

    private String identifyClient() {
        return accessGuard.currentUserId()
                .map(id -> "user:" + id)
                .orElseGet(() -> {
                    var attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();

                    return "ip:" + clientIpResolver.resolve(attributes.getRequest());
                });
    }
}
