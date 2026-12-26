package com.read.api.infrastructure.redirect;

import com.read.api.domain.redirect.VisitCounter;
import com.read.api.domain.service.RedisCrudService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisVisitCounter implements VisitCounter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RedisCrudService redis;

    @Override
    public long hit(Long urlId, String ip) {
        String key = "rate-limit:" + urlId + ":" + ip;
        // O prazo nasce junto com a chave e não é renovado, senão o contador nunca zera.
        redis.saveIfAbsent(key, 0, WINDOW);
        long visits = redis.increment(key);
        if (visits == 1) redis.expire(key, WINDOW);
        return visits;
    }
}
