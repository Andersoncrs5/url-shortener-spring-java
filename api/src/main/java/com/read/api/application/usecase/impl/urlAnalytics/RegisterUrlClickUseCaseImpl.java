package com.read.api.application.usecase.impl.urlAnalytics;

import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAnalytics.RegisterUrlClickUseCase;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.repository.UrlClickStatRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.time.Duration;

@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RegisterUrlClickUseCaseImpl implements RegisterUrlClickUseCase {

    UrlRepository urlRepository;
    UrlClickStatRepository statRepository;
    RedisCrudService redis;

    @Override
    @ObservedMetric("url.click.register")
    public Result<Void> execute(UrlClickedEvent event) {
        String key = "url:clicked:" + event.eventId();

        // Kafka delivers at least once, a click can not be counted twice
        if (!redis.saveIfAbsent(key, "processed", Duration.ofDays(1))) {
            return Result.success();
        }

        try {
            urlRepository.registerClick(event);

            if (event.blockedBy() == null) {
                statRepository.register(event);
            }
        } catch (RuntimeException e) {
            redis.delete(key);

            throw e;
        }

        return Result.success();
    }
}
