package com.write.api.infrastructure.config.api.idempotent;

import org.springframework.http.ResponseEntity;
import com.write.api.core.domain.service.TokenHasher;
import com.write.api.ports.out.security.CurrentUserProvider;
import com.write.api.core.domain.exception.BusinessRuleException;
import com.write.api.core.domain.exception.ConflictRuleException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyAspect {

    private final StringRedisTemplate redisTemplate;
    private final HttpServletRequest request;
    private final CurrentUserProvider currentUser;

    @Around("@annotation(idempotent)")
    public Object execute(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        String headerKey = request.getHeader("X-Idempotency-Key");
        if (headerKey == null || headerKey.isBlank()) {
            throw new BusinessRuleException("Header X-Idempotency-Key is required.", HttpStatus.BAD_REQUEST);
        }

        // O método entra na chave: a mesma chave em operações diferentes não é repetição.
        String fullKey = String.format("idempotency:%s:%s:%s",
                caller(), joinPoint.getSignature().toShortString(), headerKey);

        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                fullKey,
                "PROCESSING",
                Duration.ofSeconds(idempotent.expire())
        );

        if (Boolean.FALSE.equals(acquired)) {
            String status = redisTemplate.opsForValue().get(fullKey);
            if ("PROCESSING".equals(status)) {
                throw new ConflictRuleException("Request is already being processed.");
            }
            throw new ConflictRuleException("Duplicate request detected for this user.");
        }

        try {
            Object result = joinPoint.proceed();

            if (result instanceof ResponseEntity<?> response && response.getStatusCode().isError()) {
                redisTemplate.delete(fullKey);
                return result;
            }

            redisTemplate.opsForValue().set(fullKey, "COMPLETED", Duration.ofSeconds(idempotent.expire()));

            return result;
        } catch (Throwable e) {
            if (idempotent.deleteKeyOnException()) {
                redisTemplate.delete(fullKey);
            }
            throw e;
        }
    }

    /** Usuário logado; senão a API key (só o hash); senão anônimo. */
    private String caller() {
        Long userId = currentUser.id();
        if (userId != null) return userId.toString();

        String apiKey = request.getHeader("X-API-KEY");
        return apiKey != null ? "key-" + TokenHasher.sha256(apiKey) : "anonymous";
    }
}
