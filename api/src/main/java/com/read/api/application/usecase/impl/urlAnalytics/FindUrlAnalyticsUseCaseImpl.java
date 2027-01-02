package com.read.api.application.usecase.impl.urlAnalytics;

import java.time.temporal.ChronoUnit;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.urlAnalytics.FindUrlAnalyticsUseCase;
import com.read.api.domain.model.UrlAnalyticsModel;
import com.read.api.domain.repository.UrlClickStatRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.time.Duration;
import java.time.Instant;

@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FindUrlAnalyticsUseCaseImpl implements FindUrlAnalyticsUseCase {

    private static final Duration DEFAULT_RANGE = Duration.ofDays(7);
    private static final Duration MAX_RANGE = Duration.ofDays(90);

    UrlClickStatRepository repository;

    @Override
    @Retry(name = "read")
    @ObservedMetric("url.analytics.find")
    public Result<UrlAnalyticsModel> execute(Long urlId, Instant from, Instant to) {
        Instant end = to == null ? Instant.now() : to;
        Instant start = from == null ? end.minus(DEFAULT_RANGE) : from;

        if (!start.isBefore(end)) {
            return Result.failure("'from' must be before 'to'", 400);
        }

        if (Duration.between(start, end).compareTo(MAX_RANGE) > 0) {
            return Result.failure("The range can not be greater than " + MAX_RANGE.toDays() + " days", 400);
        }

        return Result.success(repository.summarize(urlId, start.truncatedTo(ChronoUnit.HOURS), end));
    }
}
