package com.read.api.infrastructure.cache;

import lombok.extern.slf4j.Slf4j;
import com.read.api.domain.model.UrlResolutionModel;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.domain.service.UrlResolutionCacheService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlResolutionCacheServiceImpl implements UrlResolutionCacheService {

    // Short on purpose: it is the worst case for a reader that loaded the url right before an eviction
    private static final Duration TTL = Duration.ofMinutes(1);

    RedisCrudService redis;

    @Override
    public Optional<UrlResolutionModel> find(String shortCode) {
        try {
            return redis.find(buildKey(shortCode), UrlResolutionModel.class);
        } catch (RuntimeException e) {
            log.warn("Cache unavailable, reading url from database: {}", e.getMessage());

            return Optional.empty();
        }
    }

    @Override
    public void save(String shortCode, UrlResolutionModel resolution) {
        try {
            redis.save(buildKey(shortCode), resolution, TTL);
        } catch (RuntimeException e) {
            log.warn("It was not possible to cache the url: {}", e.getMessage());
        }
    }

    @Override
    public void evict(String shortCode) {
        if (shortCode == null || shortCode.isBlank()) return;

        String key = buildKey(shortCode);
        redis.delete(key);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    redis.delete(key);
                }
            });
        }
    }

    private String buildKey(String shortCode) {
        return "url:resolution:" + shortCode;
    }
}
