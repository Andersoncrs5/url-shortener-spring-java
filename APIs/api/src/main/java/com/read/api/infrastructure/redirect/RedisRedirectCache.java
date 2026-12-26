package com.read.api.infrastructure.redirect;

import com.read.api.domain.redirect.RedirectCache;
import com.read.api.domain.redirect.RedirectSnapshot;
import com.read.api.domain.service.RedisCrudService;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Cache fora do ar não derruba o redirecionamento: o banco responde. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisRedirectCache implements RedirectCache {

    private static final Duration TTL = Duration.ofMinutes(1);

    private final RedisCrudService redis;

    @Override
    public Optional<RedirectSnapshot> find(String shortCode) {
        try {
            return redis.find(key(shortCode), RedirectSnapshot.class);
        } catch (RuntimeException e) {
            log.warn("Redirect cache unavailable", e);
            return Optional.empty();
        }
    }

    @Override
    public void save(RedirectSnapshot snapshot) {
        try {
            redis.save(key(snapshot.url().getShortCode()), snapshot, TTL);
        } catch (RuntimeException e) {
            log.warn("Redirect cache unavailable", e);
        }
    }

    @Override
    public void evict(String shortCode) {
        if (shortCode != null) redis.delete(key(shortCode));
    }

    private static String key(String shortCode) {
        return "redirect:" + shortCode;
    }
}
